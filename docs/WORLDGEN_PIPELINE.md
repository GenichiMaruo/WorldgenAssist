# World Generation Pipeline Notes

## Beta.2-dev.2 Rust terrain packing (Minecraft 26.3)

On the server, the complete-terrain path converts each accepted column-major
volume into section-local palettes and packed block indices. The native JAR
calls a Rust library once per volume through Java 25 FFM. With a full-height
chunk this covers 98,304 block choices. Minecraft still unpacks and serializes
the containers, checks the target sections, and performs the world writes.
Terrain computation on the client and job placement on the server use the
existing Java implementations.

Install the JAR for your loader in place of the existing WorldgenAssist JAR.
The Windows x86_64 build carries its DLL. The server logs
`Rust terrain packing active on windows-x86_64` on first use. An unsupported
platform or unavailable library uses Java. To compare with Java on the same JAR,
set the server JVM argument `-Dworldgen_assist.rust_terrain=false` and restart.
Remote assistance still requires the existing trusted complete-terrain profile.

With a host Rust toolchain (Cargo and rustc on PATH) and the project's JDK,
build the native archives from the repository root:

```powershell
.\gradlew.bat nativeJar testNativeTerrain
.\gradlew.bat -p loaders/forge nativeJar
.\gradlew.bat -p loaders/neoforge nativeJar
```

The build targets the host OS and architecture and uses a dependency-free Rust
crate. Ordinary JARs build without Cargo. The Windows x64 build was tested on
JDK 25.0.4 with Rust 1.100.1. Native JUnit covered uniform sections and palette
width transitions at heights 16, 48 and 384, an invalid palette code, and
applying a full-height chunk against the independent block-state oracle.

The single-thread `benchmarkTerrainPacking` task measures uncached
`CompleteTerrainSectionStates.prepare`, including FFM transfers and Minecraft
container serialization. Use `-PrustTerrain=false` for Java. Sixteen generated
384-block-high volumes use the same seed. Each JVM warms up for 8 batches
and measures 9 batches of 256 chunks. In Java/Rust/Rust/Java order the JVM
medians were 182.061 / 95.041 / 92.758 / 207.650 microseconds per chunk,
or about 2.08x for this preparation step using the median of each pair.

The local NeoForge fixture ran one client at view distance 4 on seed 8675309.
All four assisted runs used the same native JAR, the overlap placement policy,
and server verification. Each matched the remote-off reference at all 441
required NOISE coordinates, with zero differences across every other shared
coordinate. The workload marker to last required NOISE digest took 8.782 s
(Rust), 11.184 s (Java), 9.349 s (Java), and 9.046 s (Rust). The corresponding
counts of completed remote results after the marker were 6, 7, 6, and 3.
Both Rust server runs loaded the bundled DLL. Queueing and the fixture's
handoff also contribute to these times. FULL generation and client receipt
were outside this measurement. Fabric and Forge passed packaging checks;
the installed-game runtime for this build was exercised on NeoForge.

## Beta.2-dev.1 complete-terrain placement

The development build adds a server-side policy to the existing trusted complete-terrain
profile. Set `WORLDGEN_ASSIST_REMOTE_TERRAIN_PLACEMENT=false` for a same-JAR control.
With placement enabled, complete terrain defaults to overlap. An explicit
`WORLDGEN_ASSIST_REMOTE_READY_SURFACE_ONLY=true` still selects the ready-only path.
Use the existing complete-terrain install profile for all other settings.

At actual TERRAIN demand, a validated cache hit is used immediately. Otherwise the
server compares starting original terrain now with waiting up to an integer number of
milliseconds for the owner's result. The model retains the latest 32 readiness or
demand-timeout observations separately for fresh assignments and ahead work. For a
pending assignment of age e, only observations R > e enter the comparison. A recorded
demand timeout counts as unavailable for the candidate budgets, a conservative
approximation for a censored latency. The cost of a sample is R-e+A on a timely
response, or t+L on a miss with budget t. A is observed application wall time and L
is observed original generation wall time at a comparable number of concurrent tracked
local jobs. They include executor delay. A single scan of sorted observations checks
the candidate completion times and the immediate local choice within the configured
wait limit. One full-budget probe and one local probe per 32 decisions on each path
keep estimates responsive. The cold start alternates these choices.

For ahead admission, the server retains first observations for a bounded spatial sample
of admitted hints, including hints already dispatched. It measures time from the hint
to actual eligible terrain demand separately for load/stage, task center and task
dependency hints. If the upper sample median return time after the estimated lead
plus application would exceed a local completion, the candidate yields its dispatch
slot. Periodic probes sample changes in client performance. This estimates a deadline
from observed demand. Exact completion times of every sibling in a generation layer
and total FULL throughput are outside the model. Owner and world invalidations discard
the corresponding history. Scheduling observations grant no application authority.

The 2026-12-02 local NeoForge comparison used one client, view distance 4, seed
8675309, the same development JAR, server verification and authoritative biome
input. All four assisted runs matched the remote-off reference at every one of
441 required terrain digests. Marker to last required NOISE digest took 8.716
and 9.683 seconds with placement, and 8.587 and 11.338 seconds with the previous
policy. Both assisted policies used overlap. The fixture polls for the first
successful remote application before forcing the rest of the region. These
times include that handoff. They do not measure FULL, receipt or networked
play on separate machines. The 19 focused JUnit cases passed on cached JUnit
5.11.4. Fabric, Forge and NeoForge assembled with the pinned local game
artifacts. The physical weak server could not be reached during this batch.

### Java to Rust estimate

On the same Windows host, JDK 25.0.4 measured 45.54 ns for a trained Java
placement decision over a full 32-sample history and 8.70 ns for an FFM call
to the platform C runtime's integer abs function. The latter is a scalar ABI
proxy. It excludes marshalling scheduler state and executing a Rust kernel.
Reusing warmed buffers, copying 96 KiB into native memory and 384 KiB out
took 9.69 microseconds. A synthetic Java pass reordering 98,304 column-major
codes into section order with local palette indexing took 73.23 microseconds.
Measurements are median batch times over nine warmed rounds.

For one native call per chunk, the estimated stage time in microseconds is
73.23 / k + 9.70, where k is the assumed native compute speed relative to Java.
At k=2 this gives 46.32 microseconds, about 37% less for this pass. If the
pass accounts for 5% of actual critical-path time, the corresponding end-to-end
time reduction would be about 1.8%. The break-even compute speed ratio is
about 1.15. Real inputs, allocations, synchronization and cache contention can
move this threshold. These projections use synthetic arrays and hot reused
buffers. No Rust implementation or native binary was included in this build.

## Beta.1 exploration and saved world

The completed gate recorded new NOISE generation and accepted peer terrain during
the 60-minute flight on each loader. After restart, both returning players and
the blocks they had placed were checked before new writes. The final lighting
read compared 10,649,600 values per loader with zero block or sky differences.
[Beta.1 verification](releases/v0.1.0-beta.1+mc26.3-verification.md).

## Prepared beta stability gate (2026-10-09)

The Forge row of 030617-533 completed all checks. For NeoForge, both players
completed 60 minutes; one touched down a block too low after switching to
survival before the return chunks arrived. The pre-restart and final saved
stand floor, clearance and neighboring placed block matched. The revised
test verifies the client and server landing patch before enabling gravity.

Prior stand-chunk receipt and actual residency are distinct. ClientLevel's
hasChunk predicate is unconditional on these client versions. Direct
ClientChunkCache checks now accompany every minute sample. All three
loaders need new stability runs to verify that part of the evidence.

Run-BetaStabilityGate.ps1 reuses exact publicalpha9 generation code and prior
generation/peer/audit/lifecycle proofs. Only unshipped original-input exploration,
process/receipt/health samples, same-world restart, loaded survival/block checks
BEFORE new writes and saved NBT/voxel/light are added. See BETA_STABILITY.md.
No new stage/authority bypass/default change/provisional rendering. Fabric
completed 60 minutes, restart and the original saved-light comparison. Forge
stopped at the unshipped flight handoff after restart; fresh native results
and beta publication are pending. See BETA_STABILITY.md.

Forge run 014119-334 completed 43 one-minute samples before a pause menu
interrupted the client input driver. The next driver handles an incidental
pause in the owned flight with the original screen close action and records
it in the client report. The 60-minute window still runs continuously.

Restart harness reference: primary26.2/exact26.3 server/dedicated/Settings.store
59-61 writes Java Properties.store; DedicatedServerSettings.forceSave19-20 calls
it. Timestamp comments change on startup. Preserve raw before/after properties,
compare all noncomment setting lines/arguments and actual existing saved inputs.

## Dev2 native client ingress: completed affected batch (2026-10-09)

`native-client-request-gate-20261009-050308-626/summary.json` succeeds:
all five parent steps, exactly three affected client methods (failures/errors/
skips0), three sequential builds. Forge050342-770 and Neo053327-855 each pass
all25 ordinary/lifetime/saved-light steps; source manifests/JARs stayed frozen.
Implementation commit `0d4bfe0`, alpha.9-dev.2, shared14/native6.
Both conditions use remote assistance, SAME dev2 JAR, batchingFALSE, MAIN first,
weak E-server/view32/two clients on one stronger PC/warm1/three matched regions.
This measures the additional client ingress switch, not assistance ON versus OFF.

| Median of matched NETWORK/MAIN ratios | Forge | NeoForge |
| --- | ---: | ---: |
| FULL completion | -2.9218% (3/3 faster) | -0.1960% (2/3 faster) |
| Client receipt | -3.6770% | -1.2628% |
| Job RTT | -21.2801% | -17.2566% |
| Server CPU | +9.9923% | -3.4267% |
| Tick p95 | +3.1584% | -0.5808% |
| Result application mean | +12.6503% | -8.7101% |

Actual successful dispatches join server-issued job IDs for both owners in
all three repeats and select the intended MAIN/NETWORK path. Each repeat10658
tasks/3461 required receipts per owner/10082 feature and light bodies/peak2/
zero footprint conflicts. Both native loaders pass original post-measurement
End/Overworld callbacks, permanent old-session revocation and client reconnect.
All8 saved players Health20/survival/onGround/nonflying/deaths0/damage0; original
client-placed COBBLESTONE persists. Four own-light cases each compare50 interior/
162 halo chunks/10649600 values, BLOCK/SKY differences0. No probe ships.

RTT decreases consistently, but whole-generation gains are small and Forge CPU
increases. No substantial/universal gain, opposite-order native reproducibility,
server restart, continuous exploration or beta proof. Receipt excludes rendering;
queue means have different starting points. Native batching/client ingress stay
defaultFALSE, remote stays defaultOFF. All previous failed/UNRUN checkpoints
retain their historical identities. Current release preparation may package
this exact candidate as a new alpha; alpha.8/tag/assets remain immutable.

Dev2 harness ready, all new verification UNRUN. ONE selected batch compares
native client MAIN/NETWORK with server batchingFALSE, actual per-owner job-ID
dispatch paths and original post-measurement dimension/reconnect fences.
Existing terrain computation/executor/server authority retain exact archive
identities. Three selected client methods/three builds only. Queue-start times
differ and cannot isolate MAIN waiting by subtraction. See
NATIVE_CLIENT_REQUEST_INGRESS.md.
Pending original respawns are counted in one captured session so admission
remains suspended if several packets precede their MAIN callbacks. The one new
lifecycle method includes this race. Both clients acknowledge actual original
End respawn before unmeasured return; no measured coordinate/order changes.

Dev2 native client request ingress is implemented but UNVERIFIED: MAIN acceptance
captures connection/dimension/private worker context; native NETWORK handlers
submit only through existing bounded worker admission. Exact-connection MAIN
fallback remains. Single session suspend/close permanently revokes old callbacks,
original MAIN respawn TAIL restores current context/new identity. No new executor,
generation, result decode/assembly, authority or wire14/native6 change. Native
batching and client-ingress defaultsFALSE; Fabric adapters/hooks unchanged.
Finish all harness/docs before ONE focused3-method/3-build/native SAME-JAR
comparison plus affected lifetime/saved checks. Harness incomplete; all new
builds/tests/runtime/speed UNRUN. See NATIVE_CLIENT_REQUEST_INGRESS.md.

Native batching033001-492 succeeds with both native ALL25 gameplay/own-saved-
light steps, SAME dev1 batchingOFF/ON BOTHremoteON/three matched regions. FULL
paired Forge+2.8553%/Neo+0.1877%; no demonstrated gain. Native request/result
handlers retain MAIN waiting and RTT means do not fall. Next source-confirmed
candidate uses captured client admission through existing bounded workers, with
connection/respawn revocation and original MAIN state capture. Forge PayloadFlow.
add and explicit Neo client HandlerThread.NETWORK dispatch before PacketUtils.
ForgeResultAssembler remains server-thread-only; moving its HashMap unchanged
would be invalid. Next implementation/test UNRUN; publicalpha8 unchanged/no beta.

Native batching's first031155 batch builds2/bootsForge/completes3 measured
regions, but ownerB's later location4 natural-site scan fails. Test harness now
returns to previously-generated location2 AFTER all measured ENDs/receipts and
waits both full-view return receipts before stock gameplay. No production
generation order/work/authority/measurement coordinate change or artificial
terrain/physics/health. Journal/saved checks require actual selected location.
Followup UNRUN; failed batch retained, unchanged builds reused with exact hashes.

Native alpha.9-dev.1 now uses bounded shared1..4-job request batches through
the original native MAIN handlers; disabled/unavailable uses original individual
sends. No new task/ticket/executor/wait, changed generation ordering or weakened
authority. JVM batching switch supports SAME-JAR OFF/ON, both assistanceON.
New builds/runtimes UNRUN; publicalpha8 individual-send findings below retain
their original identity. See NATIVE_REQUEST_BATCHING.md for controlled gate.

Both native weak-E/view32 ordinary input/saved-light pairs pass; no generation
pipeline change. Native senders currently inherit individual request sends;
only Fabric overrides sendJobs with shared bounded1..4-job batching. Native
batched registrations/receivers are absent. This gap is verified by source/
zero batch logs; its timing effect remains a hypothesis. Next controlled native
transport experiment is unimplemented; [evidence/plan](NATIVE_REQUEST_BATCHING.md).

Neo native paths now use16 hash characters as a directory label, with complete
manifest/file SHA256 authority and exact E-root checks. Max library path216;
old264-character extraction failed before Minecraft in021910-947. Forge paths/
game pipeline unchanged; corrected Neo runtime UNRUN. See TEST_RESULTS_LATEST.

## Native ordinary pipeline checkpoint (2026-10-09)

Forge003009-312 passes both weak E-server/view32 ordinary OFF/ON generation,
stock survival interactions/reconnect and own saved player/voxel/light checks.
No production pipeline change or beta/server-restart proof. Parent003008-389
and Neo004450-007 interrupted; fresh remaining Neo pair UNRUN. Exact source/
artifact/raw checkpoint and bounds are recorded in TEST_RESULTS_LATEST.

## Weak native Forge server boots; test-probe Mixin compatibility corrected

Closed native002708-820/session57807 exits1;Forge child002709-760. Preparation
and exact runtime hashes pass;actual E-native Forge server reaches SERVER_READY
case002813-707. Both clients exit1 before joining: separate probe requests
JAVA_25,unrecognised by installed Forge Mixin0.8.7. Exact cause retained in
stderr;production uses JAVA_21 and server loads alpha8 successfully. Cleanup
true/loopback closed;no measured generation/gameplay/assisted/Neo/saved pass.

Change ONLY native test JAR Mixin compatibility label to JAVA_21,matching
production;actual Java25 runtime/class files unchanged. Shared successful Fabric
input source/bytecode remains exact;no target/authority/product change. All edits/
docs before ONE fresh native batch,0newJUnit/MODbuilds. Do not reuse old probe
after metadata edit. Publicalpha8 immutable;new checks UNRUN,goalactive/not beta.

## Correct Forge preparation closed at Windows command length; helper corrected

native001917-645/session94666 exits1;Forge child001918-618 now records ACTUAL
Forge/alpha8 hash3E570F38... and correct native adapter. Four initial steps pass.
Local manifest+201555396-byte cached runtime archive and SCP staging complete;
long encoded preparation command is rejected by Windows: command line too long.
New retained failure-detail confirms Prepare-NativeGameplayRuntime/Invoke-Remote,
not Minecraft/worldgen. No game/survival/assisted/Neo/saved pass;failed records
unchanged,original cleanupfalse retained. First local bytes error does not recur
after explicit sum;historical exact throw was unrecorded so cause remains inferred.

Transfer the native preparation as an owned UTF8 .ps1 file,hash-check remote
bytes,invoke through a short command with PROCESS-only execution policy.
Existing manifest/archive/path/file/Mods bounds remain. Remote size sum also uses
explicit long arithmetic. All edits/docs before ONE fresh native sequential
batch;0newJUnit/WGA builds,only native test adapter/offline helper compilation.
Exact alpha8 production/JAR/tag/assets/defaults unchanged. All game checks still
UNRUN;beta/full goalactive,not an external blocker.

## First native batch closed before game launch; harness correction prepared

native-ordinary-gameplay-gate-20261008-001239-905/session46178 exits1;
child ordinary-forge-gameplay-gate-001240-871 has4 successful adapter/package/
offline/preflight steps then runtime-original failure. Core foreach($loader)
overwrote case-insensitive parameter $Loader,so ACTUAL requested Forge became
Neo. Retain original summary/probe as Neo preparation,not Forge/native gameplay
success. Local staging fails with invalid bytes argument; exact throw trace was
not retained. No world/clients/server started,remote read-only owned_java=[] and
staged helper time00:14:22 confirmed. Original cleanup_safe=false remains as
recorded. All release source/JAR identities untouched; prior alpha8 publicproof
unchanged.

Use separate artifactLoader variable; replace new local property-sum binding
with explicit bounded long sum,retain full exception/ScriptStackTrace in scenario
failure-detail.txt for any next failure. Byte-error cause remains unproved.
ALL repairs/docs before ONE fresh native batch;0newJUnit/MODbuilds,only native
test adapters/offline helpers and still-unrun native ordinary pairs. Do not reuse
misidentified adapter or failed runtime. Beta/full objective stays unproved.

## Native ordinary gameplay on the weak E-server prepared; UNRUN

New Run-NativeOrdinaryGameplayGate -Execute owns ONE sequential Forge then
NeoForge original/assisted batch, view32/warm1/measured1/two stronger-PC clients.
It uses exact published alpha8 JARs; closed release-alpha8-20261008 proof and
fresh archive-entry checks require ONLY version metadata to differ from dev23.
Original4 affected methods/one lighting-reader method/3-loader882 proofs reused;
ZERO new JUnit or MOD builds. Production/protocol14/native5/defaults unchanged.

The separate UNShipped client-only probe reuses the successful230655 THREE
original input class files after shared-source/JAR/frozen-parent checks. Only
native metadata/empty loader entry/three original packet receipt hooks are
compiled. Minecraft.tick TAIL/stopDestroyBlock HEAD and ClientPacketListener
handleSystemChat/handleDisguisedChat/handleLevelChunkWithLight TAIL require1
verified first against generated26.2 then exact26.3, Forge66.0.3 injected
source SHA E7BD5F6C96045414045A8629AA877AB5416E8750CCB14D0F9A5CEFE0C229C62F,
Neo26.3.0.13-beta source SHA
990FBD28DC46DD9A1C41E67F9389A972C0097D38D551678F125A481402E351DF.
26.2 packet uses getX/getZ;26.3 uses x/z. Packet receipt after replacement
still queues light work: NOT rendering/light-completion proof. Helper class
is outside Mixin package; probe is NOT copied to server or release assets.

Existing verified installed server libraries/shim are copied to private
E:/WorldgenAssist/port26.3/native-runtime/<loader>/<manifestSHA>; no new machine
install/download. Native args resolve in this E-working-directory; temp/user.home/
world/log/cache stay E. Manifest/files bounded and hash checked before/after;
same runtime identity required OFF/ON. Separate profiles/two original actor
UUIDs,original quit/input/read-only server witnesses; no physics pause/healing/
artificial floor/console block writes. Successful clean stops permit exact
saved player/COBBLESTONE and50 interior/162 halo/10649600 lighting checks per
condition. Same10658 tasks/3461 required receipts/10082 feature-light bodies/
ownership guards retained. Fail-fast original evidence preserved.

Finish ALL harness/docs edits before this selected batch; no concurrent builds/
runtimes. All new compile/loader/runtime/gameplay/saved checks still UNRUN.
One native repeat is functional evidence, NOT repeatable native speed/beta,
server restart/continuous exploration/combat/hazards or full goal completion.
Published alpha8/tag/assets stay immutable; next production changes need a new
development version. Prior headings retain original identities.

## Ordinary Fabric survival/input/saved-light gate230655 passes

Closed ordinary-gameplay-gate-20261007-230655-166/session50927 exits0,ALL25
sequential steps pass,issues empty,source/JAR/input identities frozen. Exact23
Fabric MOD and weak E-server/view32/two same stronger-PC clients,warm1/measured1,
remoteOFF/ON with identical parallel FEATURES;separate unshipped client-only
probe SHA256 DF902BF74C2B7B4AA366E55274BA58EC7DA7EF2D22C7805CF637A38FA3794C57.
ZERO new JUnit/WGA builds/native;retained4 affected-method/one lighting-reader
XML,three exact artifacts and three-loader882 proofs verified before reuse.

BOTH conditions/BOTH players pass all five scan/ground/mine/place/reconnect
phases with original server natural/player/AIR/COBBLESTONE witnesses and actual
lost/joined logs. Each original mining takes19 calls;stock quit before reconnect
works. Clean stop,all12 copied saved files match remote before/after/local
hashes. ALL4 final saved players exactly match their actual selected centered
positions,Y71/69,Health20,DeathTime0/survival/onGround/nonflying,recorded deaths/
damage0;ALL4 exact client-placed COBBLESTONE voxels persist. No fixture physics
pause,healing,console-set floor/blocks or changed production physics.

Each condition's original own-block light recomputation passes50 interior/
162 halo/10649600 values:BLOCK/SKY/changedchunks/saved15-below-source all0.
These are actual interaction centers,not every view32 chunk or a retroactive
explanation/fix of historical lighting failures. Both measured10658 tasks/
3461 required receipts per owner,failed tasks/timeouts0;10082 feature/light
bodies,peak2 and all ownership conflicts0. Extra receipts OFF264/709,ON331/709
are separate;exact required coverage retained. Coordinate SHA256
D139FBF27C77456D89D44842E05022B9F2105A3460CADA9E20B29364677E7F5C
matches the prior repeat1 set. Actual peer/audit/provided-biome inputs used.

This closes Fabric basic peaceful survival landing/mining/placing/client
reconnect and exact stopped saved-state/light gap. It does NOT establish
native ordinary gameplay,server restart,continuous movement/combat/hazards or
beta/full completion. ONE repeat is not new performance reproducibility or
causal edit evidence;previous six paired ratios retain their exact identity.
Production23/protocol14/native5/defaults/publicalpha7 unchanged. Failed earlier
roots remain failed;following UNRUN preparation headings are history. Goalactive.

## Cobblestone batch closed at controller mismatch; corrected before fresh pair

Closed ordinary-gameplay-gate-20261007-225935-386/session39766 exits1,cleanup
safe. Initial4build/preflight steps and original generation/scan/ground/mine
pass. Both CLIENT place reports contain COBBLESTONE/Health20, but local
WorldgenGameplayClient still expected DIRT and rejected them; no place ack
reached remote,which subsequently timed out. Original failure is local
"Actual client placed block missing",not an actual server placement verdict.
No reconnect/assisted/saved success;failed evidence remains retained.

Correct remaining local controller to EXACT minecraft:cobblestone,matching
input/server/saved reader; no added acceptance or product change. All four
placement validators now require that one block. ALL edits/docs before ONE
fresh ordinary original/assisted/saved batch,strict unchanged23 identities,
radius96/required3461/original quit and authoritative checks. ZERO new JUnit/
WGA builds/native. New followup UNRUN;goalactive/not beta. Earlier headings
are historical checkpoints.

## Stock quit passes; grass conversion makes DIRT persistence probe unsuitable

Closed ordinary-gameplay-gate-20261007-225014-958/session17477 exits1,cleanup
safe. Both original actors pass client scan/ground/mine/place/reconnect reports;
server confirms both initial DIRT placements,actual disconnected/later joined
events and A final survival/Health20/onGround. Reconnect DIRT/A condition fails
through SAME15s repeated checks; diagnostic observes GRASS_BLOCK. Original
placing succeeded and block changed later. Assisted/saved checks remain UNRUN;
whole failed verdict/raw files retained. Earlier cross-clock cause is unproved.

Primary26.2/exact26.3 SpreadingSnowyBlock.randomTick and Blocks.GRASS_BLOCK
registration confirm ordinary grass spreads onto adjacent base DIRT using
random ticks. No per-tick trace retained,so observed change is consistent with
that stock behavior,not exact historical cause proof. Exact DIRT persistence
is unsuitable for this basic interaction check beside natural grass.

Change ONLY unshipped input/server/saved reader to original COBBLESTONE item/
voxel for placement/reconnect/clean-stopped exact witness. Retain original
natural-floor scanning and mining,AIR witness,all player/death/damage/light
checks;no randomTick disabling,terrain edits,changed physics or broadened block
acceptance. WGA23/protocol14/native5/JARs/defaults untouched. ALL edits/docs
BEFORE ONE fresh original/assisted gameplay/saved batch,0newJUnit/WGA builds/
native. Corrected verification UNRUN;beta/full safety/new speed unproved.
Following DIRT headings retain historical evidence. Goalactive.

## Original placement witness fails; bounded authoritative observation corrected

Closed ordinary-gameplay-gate-20261007-224022-886/session95001 exits1,cleanup
safe. Compile/package/offline/preflight/original generation pass. Both client
scan/ground/mine/place reports pass; server confirms both natural landings and
AIR after mining. Server confirms A survival player state, but single-shot
DIRT condition produces no marker; original failure is Assert-GameplayBlock
place/A,NOT a reconnect failure. No reconnect/assisted/saved verdict. Client
predicted DIRT is not authoritative placement proof. Failed raw root retained.

The old assertion tested block state only ONCE,then waited for a marker that
could never appear if that console check preceded authoritative interaction.
Correct ONLY this test observer:reissue original read-only execute-if-block
every500ms for SAME15s bound,require exact authoritative marker;on failure
record bounded original AIR/grass/DIRT/stone/sand selectors plus SelectedItem/
Pos. No write,healing,extended deadline,retry action,authority weakening or
production change. A cross-clock race is a hypothesis,not a proven cause;
persistent missing DIRT still FAILS. Saved exact DIRT checks remain required.

ALL observer/docs edits BEFORE ONE fresh gameplay/saved batch;stock quit fix,
radius96/exact3461 and strict23 sources/JARs retained. ZERO new JUnit/WGA builds/
native. Corrected followup UNRUN; beta/new speed unproved. Goalactive.

## Ordinary landing/mining/placing pass; stock quit before reconnect corrected

Closed ordinary-gameplay-gate-20261007-222939-341/session60805 exits1,
cleanup safe. Builds/preflight/original generation and both scan/ground/mine/
place phases pass with original server witnesses. Both players survive natural
landing at Y71/Y69,Health20/onGround/nonflying/survival; each original mining
takes19 calls and AIR then DIRT are confirmed. Reconnect alone times out90s;
assisted/saved verification UNRUN,whole batch FAILED and raw evidence retained.

Actual server rejects BOTH replacement connections at22:35:11:server full;
old connections persist until timeout22:35:31/32. Primary26.2/exact26.3
ClientLevel.disconnect closes its network Connection, whereas
ClientPacketListener.close only marks closed/clears level/telemetry.
ConnectScreen's disconnectWithProgressScreen performs client teardown,not the
network quit itself. Stock Minecraft.disconnectFromWorld first calls
ClientLevel.disconnect,then teardown. Earlier test-driver omission left both
old sessions occupying the original max-players2 slots.

Correct ONLY unshipped test driver:stock disconnectFromWorld(DEFAULT_QUIT_MESSAGE),
bounded1s grace then original ConnectScreen;no player-limit increase,permission/
physics/network bypass or production change. Reports include current screen.
ALL edits/docs BEFORE ONE fresh original/assisted gameplay/saved batch,
same strict23 identities/required3461/radius96 and original server lost/joined
witnesses. ZERO new JUnit/WGA builds/native. Followup UNRUN;no beta or new
performance claim. Following headings retain historical scopes. Goal active.

## Saved-site diagnosis passes; focused gameplay followup prepared

Closed gameplay-site-diagnosis-20261007-222001-471 exits0, both offline steps
pass, issues empty. Exact reused immutable raw from221302 remains unchanged:
8356193 bytes/SHA256 FCDB4DC5DB72ABA178EA965BC4D6F958DA5C7CB54EABA57BA25A5B9DF7EE41FE.
Original reader finds1024 FULL chunks,missing/nonFULL0,245760 columns,
21174 dry supported patches;166042 top columns are water. Nearest B dry patch
is80 blocks away:stand(-24272,69,40264),target(-24271,68,40264),grass/grass/dirt.
This explains the64-block selector failure; it is not gameplay or beta proof.
Disposable original reader adds3743 zero EOF padding bytes only;raw unchanged.
ZERO new network transfers/games/JUnit/WGA builds. Failed roots remain failed.

Current test-only selector now scans already-loaded columns within96 blocks;
original server geometry bound97 includes the selected natural patch. No world
edits or forced generation. Main new gate uses original exact required-view
coordinate intersection3461 per owner; additional raw receipts are reported
separately, never weaken required coverage. Explicit allowed harness delta now
includes the two diagnostic scripts; production/test/build/JAR identities stay
strict. Old test-only JAR reuse is forbidden after selector source changes.

After ALL source/docs edits ONE fresh Run-OrdinaryGameplayGate -Execute:
separate client-only input JAR/offline helpers, original/assisted weak E-server,
two strong-PC clients/view32/warm1/measured1, scan/ground/mine/place/reconnect,
original server witnesses, stopped saved player/placed voxel/light checks.
ZERO new JUnit/WGA builds/native. New followup UNRUN; exact23 production and
six prior speed pairs unchanged. Native ordinary play/beta remain unproved.
Following preparation headings are historical records. Goal active.

## Site copy passes; targeted receipt correction/offline reuse prepared

221302-017 exits1: helper compile/remote before-copy-after4 steps pass,
then incorrect all-receipts==3461 assertion. ActualB all3725,core-region1024;
existing comparator correctly filters required view32 coordinates. Correct
ONLY new diagnosis to exact required3461 intersection; extra receipts separate,
not weakened coverage or changed original speed evidence. Source/B-region raw
unchanged,inspection not run. Keep failed summary.

Raw B-region8356193 bytes (not sector aligned). Primary26.2/exact26.3 original
RegionFile.close pads EOF. New reader uses DISPOSABLE byte-identical copy,checks
prefix unchanged/only zero EOF padding,keeps immutable raw intact. No chunk/
terrain/light repair. -ReuseRawRoot221302 requires exact closed pre-inspection
failure/all4steps/source except2 diagnostic edits/before-after SHA/localbytes.
After ALL edits ONE offline helper compilation/read;0newtransfer/games/JUnit/
WGA builds;no failed verdict reuse. New diagnosis UNRUN,goalactive/not beta.

## B64 site failure closed; offline saved terrain diagnosis prepared

215440-741/session55656 exits1,cleanupsafe. Builds/weak-host/both client starts
pass; original generation/receipts complete. B visits16641 loaded columns but
natural-floor0; actualY150/Health20/alive/flying,not a new observed fall. A scan
valid grass/dirt at24191,71,-40190. No survival/assisted/saved safety verdict.
Do not rerun generation blindly. Add ONLY Run-GameplaySiteDiagnosis and
GameplaySiteInspector263; primary26.2/exact26.3 Heightmap confirm stored
SimpleBitStorage ceillog2(384+1)/256,index x+z*16,firstAvailable=data-64.
26.3 predicate uses BLOCKS_MOTION_IN_HEIGHTMAP tags; read STORED heights,do not
recompute/unbind/normalize them or infer old predicate semantics.

ALL diagnostic edits before ONE offline batch: exact closed B64 failure/source
inventory except two additions/runtime23/JAR; no owned E-server live;hash/copy
only B center r.-48.78.mca before/after; original RegionFile/NbtIo/paletted codec/
stored heightmap/collision shapes within actual3461 receipt coordinates.
Missing/nonFULL saves reported,chunk boundary columns excluded. Histogram and
nearest dry supported patch diagnose test-site selection,NOT game/beta safety.
0newgames/JUnit/WGA builds;compile ONE helper. All new diagnosis UNRUN.Goalactive.

## Gameplay original generation completed; natural patch selector widened

214209-023/session20132 exits1. Corrected test input starts/both actors join;
original warmup/measured each10658 tasks,0failed/timeouts and full-view receipts
finish. A scan succeeds; B finds no grass/dirt patch within16. B remains
Y150/Health20/alive/creative/flying; no survival/assisted/saved pass. Failed
result retained. This is test-site selection failure, not observed new fall.

Permit14 named natural full solid ground blocks (soil/rock/sand/gravel), bounded
loaded64-block scan; still require full collision/no fluids/support/air and
exact original server natural IDs. Original iron PICKAXE,not instant break.
Scan reports column counts. Saved lighting centered on EACH actual interaction
patch per condition; copy original region files covering its exact9x9 halo,
unchanged reader50/162/10649600 zero-difference gates. No product/source/JAR
change or added worldgen tickets. ALL repairs/docs before ONE fresh test input/
offline build + original/assisted/saved batch;0newJUnit/WGA/native. New corrected
verification UNRUN; beta/full safety/new speed unproved. Goalactive.

## Gameplay first runtime closed: test-only package error corrected

213815-624/session68645 exits1: prior input JAR reuse/offline reader compile/
weak E-host preflight pass; original clients crash at their first tick because
helper GameplayProbe occupied the declared Mixin package (IllegalClassLoadError).
Cleanup safe; no measured generation/gameplay/assisted/saved pass. Production23
source/JAR unchanged. Both failures retained. Move ONLY2 test Mixins into .mixin
subpackage/import helper; update separate test JAR config. Preserve original
scenario failure instead of masking it with missing-journal validation.

ALL repairs/docs before ONE fresh input-driver/offline compilation and ordinary
Fabric pair/saved batch. Old test JAR cannot be reused after source changes;
strict reuse support refuses it. ZERO new JUnit/WGA builds/native. All corrected
runtime/saved verification UNRUN; no beta/new speed/physics-fix claim. Goalactive.

## Ordinary gameplay first batch closed at offline weak host

213332-493/session46104 exits1: test input driver compile/package and all3
offline reader compilation pass. SSH preflight exit255 connection timeout;
zero games/new JUnit/WGA builds. Source/JAR identities unchanged. Tailscale
target GenPC-Sub Online=false; user confirms powered off, now booting.
Failed batch remains FAILED, gameplay/saved proof UNRUN. Test JAR SHA256
A8834F1F80D3079320930D1820C2084953D6851C5C6F6C97C9815D2B654DDD5F.

After all coordinator/docs edits ONE -ReuseProbeRoot213332-493 followup:
reuse ONLY two successful test-input build steps, exact closed4-step SSH
failure/source inventory except coordinator/retained3 sources/JAR hash and
production/runtime identities. Recompile3 offline readers; no duplicate test
input build or new JUnit/WGA build. Fresh Fabric original/assisted ordinary
gameplay pair and saved checks; failed runtime verdict never reused. Native
ordinary safety/beta remain unproved. Goalactive; see ORDINARY_GAMEPLAY_PROBE.

## Dev23 ordinary gameplay input gate implemented; verification UNRUN

Separate unshipped Fabric CLIENT-ONLY test JAR drives standard survival landing,
multi-tick shovel mining, ordinary dirt placement and original client reconnect.
No production/JAR/version/protocol14/native5/default/authority change. Original
26.2 then exact26.3 Minecraft.tick TAIL and MultiPlayerGameMode.stopDestroyBlock
HEAD require1 verified; the latter holds ONLY the bounded owned virtual attack
against unfocused-window release, never changes mining progress/permissions.
Original continueDestroyBlock/useItemOn/ConnectScreen and server commands used.

After ALL edits ONE Run-OrdinaryGameplayGate -Execute: strict unchanged
production/test/build/runtime/JAR identities; retain4 successful methods,
3 builds/three-loader882 proofs and six paired speed ratios. Compile/package
ONLY separate test input driver plus offline readers. Fabric remoteOFF/ON,
natural weak E-server/view32/two same stronger-PC clients/warm1/measured1.
Five phases/both actors require client and original server witnesses; stopped
saved NBT/death-damage stats/placed DIRT voxel and original own-block lighting
50 interior/162 halo/10649600 values per condition. No fixture pause, healing,
console-set blocks or altered physics. ALL new verification UNRUN. One repeat
is not a new reproducibility/speed claim; native ordinary gameplay/server
restart/continuous movement and beta remain unproved. See ORDINARY_GAMEPLAY_PROBE.

## Dev23 ordinary saved-state/light followup011147 passes

Closed ordinary-saved-safety-20261007-011147-936 exits0,all3 offline steps pass,
issues empty. Reused exact raw copies from failed010802 coordinate expectation
only after original parent/world/inventory/source/hash identities match; failed
player result NOT reused. First failed summary remains retained. Correct original
/tp +0.5 X/Z expectations verified primary26.2/exact26.3; no tolerance/health/
position/world edits. ZERO fresh remote transfers/JUnit/MOD builds/game runs;
3 offline readers compile with exact original26.3 runtime hashes.

Both current dev23 parallel-FEATURES remoteOFF/ON ordinary creative worlds pass
own-block original light recomputation:each50 interior/162 halo/10649600 values,
BLOCK/SKY/changedchunks/saved15-below-source witnesses all0. All4 saved players
exact last centered X/Z,Y150/Health20/DeathTime0/creative/flyingtrue,recorded
deaths0/damage0; raw files/source/JAR/classpath unchanged. This is current narrow
saved-world evidence,NOT proof of old light failure cause/fix or everyview32
chunk. Flying states do NOT prove landing/mining/placing/survival/reload safety.
No production/Mixin/protocol14/native5/default/version23 change. Next ordinary
interaction proof;publicalpha7 unchanged,no beta/full completion. Goalactive.
Following UNRUN headings retain historical preparation. See ORDINARY_SAVED_SAFETY.

## Ordinary saved-state batch010802 closed: coordinate assertion corrected

First offline13928 exits1 ONLY saved-player expected integer X/Z versus actual
original /tp +0.5 centering. All4 actual saves Y150/Health20/DeathTime0/creative/
flyingtrue/deaths0/damage0; no new fall observed. Compile/hash/copy before-after
steps pass; lighting NOTRUN. Failed summary/raw copies retained,not relabeled.

Primary26.2 and exact26.3 WorldCoordinate/Vec3Argument/WorldCoordinates confirm
integer absolute X/Z +0.5 including negatives; GameType preserves spectator
flying when changed to creative. Correct ONLY offline coordinator exact targets,
not player/terrain/health/tolerance. Add strict -ReuseSavedRoot: only exact
closed18-step coordinate failure, unchanged original source/JAR/reader/runtime,
all6 raw copies per condition hash/bytes/source-world match. Re-read ALL4
players with corrected expectations and run still-unrun lighting once in ONE
offline batch after all edits. ZERO fresh remote transfers/games/MOD builds/
JUnit; helper compilation only. ALL followup verification UNRUN. No landing/
survival/continuous-trace/old-light-cause/beta claim. Goal active.

## Dev23 ordinary saved-world safety batch prepared; UNRUN

After closed reverse confirmation003107-976/9cc21da, add ONLY offline coordinator
Run-OrdinarySavedSafetyGate and original-NBT SavedPlayerInspector263; production/
JAR/protocol14/native5/defaults/version23 unchanged. All source/harness edits
complete BEFORE one sequential offline batch. Exact parent frozen inventory/
3current-retained artifacts and original26.3 runtime classpath identities checked.
Reuse one unchanged SavedLighting263Test method only after its exact XML plus
reader/test/digest dependencies match historical165556-107; that historical
overall lighting failure remains FAILED. ZERO new JUnit/MOD builds/game runs.

Read/hash/copy ONLY two stopped reverse-order E-worlds after verifying no owned
server live; all6 saved inputs per condition match before/after and local hashes.
Original saved light recomputation:50 interior/162 halo chunks/10649600 values
per condition, unchanged original inspector; all4 player NBT + death/damage stats
through original bounded NbtIo. Compile offline helpers only with existing exact
runtime; no Gradle/game/world mutation, healing or artificial floor. Final
positions must match last targets and normal Y range,fullhealth/DeathTime0/
creative/deaths0/damage0. This is final saved-state/recorded-stat evidence, NOT
survival interactions or continuous movement tracing. ALL new verification
UNRUN;no beta/old-failure-cause claim. See ORDINARY_SAVED_SAFETY.md. Goalactive.

## Dev23 opposite-order confirmation completed: reproducible assistance gain

Closed authoritative-biome-confirmation-20261007-003107-976/session78734 exits0;
all4 sequential steps pass, no issues, source/JAR identities frozen. SAME23JAR
assisted-first then remoteOFF, BOTH parallel FEATURES, natural weak E-server,
two same stronger-PC clients/view32/warm1/3same relocations. Exact original
production/test/build inventory,4 affected-method XML/all16 passed parent steps/
3 current-retained artifacts/three-loader882 four-stage proofs reused; ZERO
fresh JUnit/MOD builds/correctness/native. Same coordinate SHA256
0DC57CE29A8567861E7EC756E7EC8556AACC9A02A0912F0D5A371BB2CC4F886F.

Both execution orders combined: median of SIX matched ratios FULL-20.9329%,
receipt-21.1982%,server CPU-19.6261%;ALL6 improve. Tickp95+8.9485%,ALL6 higher
(assisted12.196..13.661ms). Six pairs reuse THREE coordinates, not independent
seeds or an isolated input-edit/previous-JAR effect. New pair all10658tasks/
3461receipts per owner/repeat,10082FEATURES/light bodies/peak2/all footprint
conflicts0;actual provided-input applications5407/6588/5519,peer and audits used,
failedtasks/timeouts/rejections/quarantine0,cleanstop. No defaults/version change.

Measured players are CREATIVE: Warm-AssistedOwners uses spectator only during
onboarding; first warmup sets all creative and later Start-Location only teleports.
Actual game-mode logs confirm this. Not survival, mining/placing, or a general
ordinary mixed-stage lighting proof. Prior saved-light failure stays retained.
Next inspect stopped ordinary-world player/light evidence, then close gameplay
stability gaps. Publicalpha7 unchanged;goal active/no beta. Following prepared
UNRUN headings are historical records; see AUTHORITATIVE_BIOME_INPUTS.md.

## Dev23 reverse-order performance confirmation prepared; UNRUN

New Run-AuthoritativeBiomeConfirmation verifies original231008-388 exact full
production/test/build inventory,4method XML/all16steps/3current-retainedJARs and
allthree-loader882four-stage proofs;original runtime/collector scripts unchanged.
Only post-stopped analyzer groups/new coordinator differ. Production/protocol14/
native5/defaults/version23 unchanged. ZERO fresh units/builds/correctness/native.
After all harness/docs edits ONE assisted-first/original natural weak E-view32
pair,sameparallel scheduler/two same strong-PC clients/warm1/3same relocations/
JFR. Actual coordinate hash must match original;10658tasks/3461receipts/owner,
10082feature/light/peak2/no conflicts and provided-input/peer/audit use/errors/
cleanstop/frozen identity checks retained. Combine six paired ratios explicitly;
three reused coordinates,not six independent seeds. All reverse verification
UNRUN;no new ordinary lighting/gameplay safety or beta claim. Goalactive.

## Dev23 gate231008-388 complete: current assistance gain, not beta

One sequential session21220 exits0:exactly4 affected methods/0 failures/errors/
skips,3fresh builds,all16steps pass. Physical/Fabric and BOTH native fresh
original/assisted ALL882 required coordinates per loader match NOISE,
decoration,savedstructures,savedlight;both owners use distinct peers and actual
provided BIOMES inputs. Required-region complete/peer/shaped/input counts:
Fabric583/432/7/152,Forge530/407/16/212,Neo466/306/16/166. Fresh post-fullphase
player checks pass Y150/fullhealth/alive/flying;not ordinary gameplay proof.

SAME23JAR remoteOFF/ON with identical parallel FEATURES,ordinary natural weak
E-server/view32/two clients on one stronger PC,predictionON/warm1/3same repeats:
paired FULL-20.4767%,receipt-20.5726%,CPU-19.4748%,ALL3 improve;tickp95+8.7435%,
ALL3 higher. All10658tasks/3461receipts per owner/repeat,10082feature/light bodies,
peak2/allownershipconflicts0,failedtasks/timeouts/quarantine/appreject0,clean
stops/frozen runtime identity. This is current client-assistance gain,NOT isolated
input-edit attribution or reverse-order reproducibility. Initial230842bootstrap
failure retained;following UNRUN headings are historical implementation records.

AFTER stopped batch,offline coverage/JFR only:actual complete8802/9886/9221,
provided5369/6461/5485;exact repeat2 original BIOMES4.227/6.488%,six-volume
assembly0.165/0.280%,input capture4.012%/digest1.271% ON. Inclusive overlapping
samples/truncated stacks are not CPU durations/critical-path savings. Five
analysis-only groups added AFTER runtime;raw hashes/sample populations/allprior
category counts unchanged. See AUTHORITATIVE_BIOME_INPUTS.md for full identities.
Next opposite-order confirmation with exact unchanged production/JAR/unit reuse,
then measured metadata/ordinary mixed-stage safety gaps. Protocol14/native5 and
new input/remote defaultsOFF;publicalpha7 unchanged. Old light/dev22 failure
retained;no beta/release claim and the full objective stays active.

## Dev23 authoritative biome inputs implemented; verification UNRUN

See [AUTHORITATIVE_BIOME_INPUTS.md](AUTHORITATIVE_BIOME_INPUTS.md). Fresh actual
COMPLETE requests can carry immutable original completed3x3 BIOMES inputs;
private original restoration avoids resampling those dependencies. Capture is
outside coordinator locks; no new task/ticket/Mixin or worldgen semantic policy.
Protocol14/native5 requires matching clients; new policy and remote assistance
remain defaultOFF. Peer/audit/epoch/domain/final-current3x3 checks stay intact;
snapshot input grants no reply authority. Speculative jobs are unchanged.
This does not remove server BIOMES work and may add capture/transport overhead.

After all edits ONE -AuthoritativeBiomeInputs gate:exactly4 affected methods,
3 fresh sequential builds,physical/both-native fresh strict882 four-stage pairs,
actual provided-input applications for both owners and player-safety checks.
Functional predictionOFF/native2server4client;then same23JAR remoteOFF/ON with
identical parallel FEATURES,ordinary weak E-server/view32/predictionON/warm1/
3same repeats/JFR. No unrelated unit suites. All dev23 verification UNRUN,
no speed/beta/release claim;older failed light/dev22 rejection evidence retained.
Full distributed acceleration/beta goal remains active. Following headings are
historical checkpoints with their original artifact identities.

## Actual-coordinate biome tie confirmed; production unchanged

Offline224045-917/99626 exits0:original chunk-volume climate sampling/ALLpreset
fitness atquart-8048,-16,12168 yields EXACTtwo globalminima1,532,644:
frozen_ocean andsnowy_plains. Combinedwith4history223527-608 andactualsaved
frozen_ocean,this establishes real standard selection history sensitivity here.
Failed liveclientpayload/threadtrace absent,so exacthistorical cause remains
inferred. Same rawregion hash unchanged;0unchangedhistory/JUnit/MODbuild/game
reruns,helpercompilation only. See BIOME_ORDER_DIAGNOSIS.md. No production/
Mixin/version/authority/default/digest change. Next preserve actual server BIO
inputs in distributed design;deterministic tiepolicy wouldbe deliberateworldgen
semanticchange,not silentlyvanillaparity. Dev22 performance gate remainsfailed,
goalactive;followingUNRUN fitnessheading is retained history.

## Actual dev22 biome history witness; tie fitness UNRUN

Offline saved-biome-diagnosis223522-724/16701 exits0,0JUnit/MODbuilds/games;
helper compilation only. One stopped E-region hash unchanged,ALL13824 saved
quart names versus4original cache/carver histories. Exactly1voxel atquart
-8048,-16,12168 differs byhistory:snowy_plains forward/frozen_ocean reverse;
saved=frozen_ocean. All289carver/orderedinput comparisons unchanged. This
supports current refusal's history hypothesis,NOTactualfailedpayload proof.
See BIOME_ORDER_DIAGNOSIS.md. Production/JAR unchanged;overall184431failure
retained. Afterallnewhelperedits,one narrowed tie-fitness analysis uses SAME
savedinput/original climate-volume sampling+originalfitness,0history/JUnit/
MODbuild/newgame reruns. All newfitnessverification UNRUN;no normalization/
removedcheck/semanticproductionchange/default/speed/beta claim. Goal active.

## Dev22 saved biome diagnosis implemented; offline batch UNRUN

New Run-SavedBiomeDiagnosis reads ONLY exact closed184431-462/parallel failure,
verifies cleanup/seed/view/JAR/rejection identity and no owned server live,hashes
and copies one E-drive r.-63.95.mca before/after. Expanded existing offline
BiomeHistoryInspector accepts only known public-2013,3043 saved input;original
RegionFileStorage/RegistryOps/paletted codec decodes ALL9 FULL/24sections/chunk,
compares ALL13824 quart names against each of4 original BIOMES/cache/carver
histories. Saved compaction may change unused palettes;name values are separate
from runtime digest framing. No failed payload or timing-cause proof.
ONE offline batch after all edits,0JUnit/MODbuilds/newgames/native/performance,
helper compilation only;all inputs/rawfile/JAR frozen. No production/Mixin/
authority/digest/default/version change. Primary26.2 and26.3 Climate.RTree
lastResult is thread-local and equal-distance search retains prior candidate;
previous synthetic/history results do not prove this current failure cause.
New diagnosis UNRUN;goal active and dev22 overall performance failure retained.

## Dev22 runtime followup closed: player correction passes; overall gate fails

Batch184431-462/session12222 exits1. Exact unchanged2 publication methods and
3 completed22 build artifacts were identity-checked/reused;0freshJUnit/builds.
Fresh physical/Forge/Neo original+parallel-assisted fixtures pass ALL882 each
NOISE/decoration/savedstructures/savedlight comparisons. Actual applications/
distinct-peer/nonempty-shaping:physical637/440/2,Forge448/268/14,Neo428/230/6;
both owners exercised. Every fixture's two actual post-fullphase players log
xyzY150/health20/alive/flying. Read-only stopped native gzip NBT separately
confirms ALL8 saved players Y150/health20/DeathTime0/flying1; hashes retained in
test-artifacts/feature-pipeline-gate-20261006-184431-462/saved-player-safety.json.
This resolves the observed fixture fall in these cases,not ordinary gameplay
or every void-fall mechanism. Source still unchanged after22builds.

Both same22JAR remoteON performance conditions finish/cleanstop,weakE/view32/
warm1/3same repeats/JFR. Parent correctly FAILS on one parallel prewrite
job.full_terrain_apply_rejected:authoritative3x3 biome-window differs,job
56864f6f-44e6-4008-aeab-cca3ec21050b,chunk-2013,3043 at19:12:36.
The rejection occurs before section writes;original fallback remains.
No speed/beta/full-safety pass claimed,do not waive/normalize the digest.
Exact historical partial21/shaping0 and first22premature-player-check failures
remain below. Next diagnose retained mismatch evidence before new performance
claims;goal active/publicalpha7 unchanged.


## Dev22 safety command after full phase (followup UNRUN)

Quiet NOISE prefix is NOT full fixture/SPAWN completion. First22batch183616-904
refused premature playercheck;3builds/unchanged2test reuse pass,othercasesNOTRUN.
Remote safetycommand moved after Complete-CorrectnessRegion requiring fullphase.
Production22unchanged;reuse exact3build artifacts/fullsource inputs and21tests
only,not failedplayer/runtime proof. Freshall3loader strict882+playerchecks and
same22JAR off/parallel weakE/view32 performance UNRUN;see fall diagnosis.

## Dev22 fixture client physics correction (verification UNRUN)

Dev21physical/Forge strict882 chunkparity passed butForge actualshaping0 guard
failed;Neo/performanceNOTRUN. Both original/assisted21 player saves have deepY
anddamage,positiveHealth/DeathTime0. Server-only fixture suspension leaves client
falling;afterbarrier movementacceptance is likely cause,not timedtrace proof.
Dev22 sends original flyingabilities beforetarget teleport and checks both
playersxyzY150/fullhealth/alive/flying after original phase. No terrain/ordinary
physics/authority change. See FIXTURE_PLAYER_FALL_DIAGNOSIS.md. Fresh3loader
runtime/playerchecks and sameJAR assistanceON BOTH off/parallel weakE/view32
comparison UNRUN;reuseONLY2unchanged publication tests with input/XML hashes.

## Dev.21 publication lifetime (verification UNRUN)

Originalapply scope -> capture immutable R8/point footprint+identitytoken ->
original ownedbody -> publishbodyresult -> original completeChunkGeneration
status/profiler -> signal publication -> releasefootprint/capacity. Worker CPU
permit returns on body invocation exit independently;no waits. This closes fast
body completion before original thenApply installation. Fixture replay retains
the admission token;FEATURES/INIT perchunk futures publish before phase barriers,
no SPAWN/TERRAIN token/barrier cycle. Privateappliedfuture/copyobserver protects
status callback from cancellation;errors release only afterbody and publication.
Otherstages/OFF/customworlds unchanged. See STAGE_PUBLICATION_GUARD.md.
Fresh affected batch UNRUN;old original saved-light20 failure retained,not causal
proof;no speed/default/beta claim.

## Dev.20 result: single worker loses useful overlap

Completed171927-610 retains strict physical/both-native882 four-stage equality.
Same-JAR remoteON BOTH guarded1 versusparallel2:paired FULL+12.6514%/receipt
+12.5380%,all3slower;CPU-3.6514%(2/3lower),tickp95-4.2286%(all3lower).
All10082FEATURES bodies/repeat;parallel peak2/overlaps3163/3916/4943 versus
guarded peak1/nooverlap,all regional conflicts0. Not causal CPU-time proof.
Keepparallel speed candidate/defaultOFF. Source verifies fast body may complete
before original ChunkStep.apply installs status thenApply;next hold ownership
until full original publication,without blocking execution permits or narrowing
R8. Historical lighting20 fail retained. See GUARDED_FEATURE_EXPERIMENT.md.
Following implementation-time UNRUN headings are history.

## Dev.20 regional single CPU worker (verification UNRUN)

Optional guarded keeps parallel's original R8 FEATURES/point INITIALIZE_LIGHT
conflicts while executing one body at a time. Pending original light futures
retain footprint/capacity and publish original status before ownership release;
idle CPU permits may execute disjoint original work. No response wait/newtask/
ticket/remote-stage/verification change. Hypothesis only:less contention may
retain off-dispatcher overlap benefit. See GUARDED_FEATURE_EXPERIMENT.md for
the single minimal affected-test/build/correctness/performance batch,allUNRUN.

## Saved lighting source diagnosis completed; timing remains unproved

Original INITIALIZE_LIGHT calls chunk.initializeLightSources then attaches the
engine before its original asynchronous initialization; LIGHT later propagates
these sources. Recomputing direct source height from own saved blocks gives a
separate saved15-below-source invariant. It can identify stale/inconsistent
values but cannot prove which historical stage produced them. New offline
helper preserves original comparison/failure.164020-135 confirms12 old original
saved15-below-source witnesses under oak leaves;all20 prior differences remain.
ProtoChunk updates sources/checkBlock only after persisted INITIALIZE_LIGHT;
source capture->asynchronous status publication is a possible vulnerable window,
not an observed historical witness. Existing replacement retains original
publication before conflict ownership release. Next current same-JAR off/
parallel remoteON performance-only164636-518 completes,3/3 faster FULL-4.9954%/
receipt-4.8922%,CPU+1.7530%/tickp95+5.0281%. Offline89698 exactrepeat2JFR and
all-repeatcoverage completes;actualcoverageoff8466/9433/8843 vs8270/9502/8835,
not a clear offload increase. Do not weakenR8 conflicts from
direct-call scans or equate old fixtures/current performance to beta safety.
Read-like WorldGenRegion.getBlockEntity installs lazily loaded data;getHeight
can prime absent maps;StructureStart has mutable pieces/afterPlace. A one-worker
regional option might reduce contention while retaining all ownership and
publication guards,but is unimplemented/unmeasured. See diagnosis document.

## Dev.19 gate154217-052 completed: no end-to-end gain

ONE sequential session51372 exits0;exactly1 affected method (0 failures/errors/
skips),3fresh builds,physical1,822 shared format2 NOISE digests/0 differences,
required applied-995,2000 and997,-2000 match original. Actual complete708/732
and distinct peers677/585. Independent full-BIOMES2,114 shared/0 differences;
ALL472 postmarker applications original-equal (2early_peer/470complete_cache).
Audit-only cached BIO authority now requires explicit server-local full-body
proof;domain-only unaudited/nonpeer replies have no BIO approval. Peer center
agreement and existing original3x3 TERRAIN guard remain;wire cannot import it.

Fresh native154618-136:Forge2,913/Neo2,852 shared full-BIO digests/0 differences,
ALL111/64 actual postmarker BIO applications match original (allcomplete_cache).
Full NOISE2,551/2,494 shared/0 differences;ALL618/513 counted applications
original-present/equal,both owners use distinct peers (82/206,59/133). Explicit
functional view10/4client-workers/2JVM-server-processors;not native speed proof.
Prior failed dev.18 attempts are retained. Passing now does NOT establish the
cause/fix of previous Neo onboarding0,18 private biome-window refusal.

Exact hashes:FabricA5A16BC24A75FFB94A72FF6E75CB164D8A6B590D2E8B607F3694038B1482619F;
Forge0F126E47262A3B9E4DCB5FC3E64E6BF1F0528D5C0E6B4883AB8B342DCDC00E55;
NeoCF48D139B24A7B484694EFDFD97750A37F87A96AE0060CDE9F17305BF9DE3C92.
SAME-JAR/source assistance ON BOTH,BIOMESoff/ready natural weak E-server/
two clients on one stronger PC,view32/4workers/owner32/global64/cache128/30s,
FEATURESoff/sectionprepINLINE/BIOdigestOFF,warm1/3same relocations.
All10658 tasks and3461 receipts per owner/repeat,0failed tasks/timeouts/
quarantines/terrain differences/application rejects,clean stops.
FULLoff87.189735/102.394324/103.584116s;ready86.933417/106.794932/104.507590s.
Receipt off92.083757/108.484672/108.257515s;ready91.882352/113.296220/109.166816s.
CPUoff325531.250/326968.750/329000.000ms;ready329187.500/327515.625/328375.000ms.
Paired median ratios:FULL+0.89%,receipt+0.84%,CPU+0.17%,tickp95+0.50%;
each only1/3 lower. Application+1.60%,decode+7.50%;RTT-0.87%(2/3 lower).
No demonstrated speedup/CPU saving. Ready BIO stays defaultOFF. NOT a
remote-OFF comparison;do not attach old~11% general gains to this artifact.

One AFTER-batch offline sequence/session66265 exits0,no new game/build/test/SSH:
actual ready BIO1079/1635/1534,ALL within same measured NOISE coordinates,
10.12/15.34/14.39% of10658 NOISE tasks (NOT all BIO-task coverage). Early first
reply only7/11/9;complete-cache1072/1624/1525. BIO apply event means0.342/
0.339/0.396ms;overlapping event spans,not CPU durations. Actual full TERRAIN
off8417/9580/8687 versusready8473/9446/8405. Exact repeat2 JFR18752/18748
computational samples,1225/1235 truncated. Original biome-stage inclusive
7.18->6.30%,generic biome11.52->10.68%,features30.14/29.84%,remote management
8.94/8.98%,early BIO application0.267%,center capture0.149%. Categories overlap/
sampling truncates;not critical-path or CPU-time proof. String capture therefore
is NOT supported as a large measured server bottleneck. Main evidence is low
early consumption and larger remaining original work;do not weaken checks to
force more accepted jobs. Next inspect earlier assignment/client ingress and
remaining FEATURES/light-proof gaps before another targeted change.

Frozen sourcefbe9c003e0a9d9cf060192a72b173fbab34e96a03eeb3d22fc2fe907cdc73d47;
coordinate0DC57CE29A8567861E7EC756E7EC8556AACC9A02A0912F0D5A371BB2CC4F886F;
coordinator641868F163E0EAE9CDF819F6EB87AAE956B71780E0A8F257D63BDE799CE23238.
Evidence:early-biomes-gate-20261006-154217-052/summary.json and both
analysis-biomes directories;block-density-gate154217-883/native154618-136.
Publicalpha7 unchanged;no new release/beta claim;goal remains active.
Following implementation-time UNRUN headings are HISTORY.


## Current dev.19: explicit audited BIOMES provenance (UNRUN)

Source0.1.0-alpha.8-dev.19+mc26.3 retains protocol13/native4/bodyv2 and all
original dev.18 stage/safety bounds. Cache BIOMES reuse now REQUIRES an explicit
process-local exact-center peer agreement OR a successful independent FULL
original server-body audit. Mere absence of peer approval/domain-only unaudited
comparison cannot grant BIOMES authority. Server-audit approval includes all
original metadata/blocks/heights/offsets,has its own current-context supplier,
does not masquerade as peer verification,and cannot cross the wire. Existing
first2/private1/64(peer) or1/8(nonpeer) audit policy stays unchanged.

Dev.18 gate125027-160 passed7+1 affected methods/3builds/physical parity:
2,113 full biome-stage shared digests/0 differences,ALL535 actual postmarker
applications match original (1early_peer/534complete_cache). Those hashes/source
belong ONLY to dev.18,not this new source. Unrestricted and2-processor native
view4 attempts correctly FAILED zero-route coverage. View10/4client-workers/
2-server-processors native152742-552 exercises Forge209/Neo128 actual BIOMES,
all equal original,2,883/2,913 shared full biome-stage digests match. Whole gate
still FAILS one Neo onboarding original3x3 biome-window refusal at0,18. No
partial remote terrain was written;original fallback's actual full biome and
format2 NOISE digests at0,18 independently match vanilla. Private history cause
remains unproved;do not normalize hashes,palettes or waive the retained failure.

After ALL edits:ONE Run-EarlyBiomesGate -Execute -TestProfile
complete-biome-authority sequential batch;exactly1 expanded affected existing
method,3fresh builds,small physical original/assisted full-biome/terrain parity,
fresh native pairs with explicit view10/4workers/2-processor functional profile,
then SAME-JAR assistance ON BOTH BIOMESoff/ready ordinary view32 on natural weak
E-server (CPU limit0),two clients on one stronger PC. Existing7 other methods/
fragment tests are NOT rerun. Diagnostic full-BIOMES digest OFF for performance;
frozen source/JAR/coordinates,actual application,receipt/CPU/tick checks remain.
ALL dev.19 tests/builds/runtime/performance UNRUN;no speed/beta/publication claim.
Publicalpha7 unchanged. Following dev.18 implementation-time UNRUN headers are
HISTORY;completed evidence above and EARLY_BIOMES_EXPERIMENT take precedence.


## Dev.18 early BIOMES experiment (UNRUN)

Existing observed EMPTY/task hints -> same COMPLETE_TERRAIN primary+peer ->
each client's original private3x3 BIOMES -> extra bounded CENTER first reply ->
each client continues original fill/surface/carvers -> existing full reply.
Server joins already-trusted NONAUDIT center replies without completing full
jobs; ready-only generateBiomes can preflight/fill from them on original
createBiomes background executor. Fully validated cached complete output can
also supply exact center BIOMES without consuming TERRAIN or refreshing TTL.
Unknown/unavailable/audited first replies do not authorize. Both epochs/deadline,
all voxels/unused palettes and early/final consistency remain; first2/private
audits and full terrain's actual3x3 input guard remain. No extra world work,
ACK,executor or blocking wait. Original future/status publication unchanged.
This removes eligible server climate computation; it does not shorten network
latency or guarantee a ready result at the earlier BIOMES stage. Coverage/FULL/
receipt/CPU/ticks must be measured. All tests/runtime/performance UNRUN.
New independent full biome-stage parity,not old format2NOISE alone,is required.
See EARLY_BIOMES_EXPERIMENT.md;source dev.18/protocol13,defaultOFF,no beta claim.

## Dev.17 gate113112-026 completed (early preparation not adopted)

One sequential batch/session98359 exits0:ONE affected existing method,0 failures/
errors/skips,all3 builds,physical1802 shared format2 noise digests/0 differences.
Required actual applied-1005,2000 and1000,-2005 match original;actual complete
ownerA733/ownerB718,both owners use peers,decoder-prepared path exercised.
Build gate113112-712 passes all7 steps;performance deliberately skipped there.
Fresh native runtime UNRUN;native builds alone are not runtime proof.
FabricBF2E0D4EBF632EAB88C414869B44F927BEA38317F3F6E2A7D2AED97908827680;
Forge9B0794C3E34B43E760F2A5F1836AFD0DD770217EDBC04BF3DB9AAA97FDA2A4D5;
Neo5C10DDF00C4DB39EE02A2515436240EA68C5901AB6F9F2AB8A596C244EC8462E.

Controlled SAME-JAR/source inline-first comparison with assistance ON in BOTH:
ordinary natural weak E-server/two same-strong-PC clients,4workers/client,view32,
owner32/global64/cache128/30s,FEATURES off/capture off,warm1/3same relocations.
10658 tasks/3461 receipts per owner/repeat,coordinate hash0DC57CE29A8567861E7EC756E7EC8556AACC9A02A0912F0D5A371BB2CC4F886F.
0failed tasks/timeouts/quarantines/terrain differences/apply rejects,clean stops.
Whole-process bulk markers:inline35411/decoder0 versus inline0/decoder36111;
these include warmup/onboarding and are NOT measured-interval counts.
FULL inline87.907245/97.832126/100.852712s versus decoder88.220532/101.415311/100.777093s.
Receipt inline92.666591/104.033511/105.120033s versus decoder93.336641/107.603035/105.723658s.
CPU inline318687.500/316046.875/315375.000ms versus decoder313046.875/320156.250/326062.500ms.
Paired medians:FULL+0.36%(only1/3 lower),receipt+0.72%(0/3 lower),CPU+1.30%
(1/3 lower),tickp95+1.65%(all3 higher). Application-10.69%(all3 lower):
5.486261/4.537027/6.045670ms versus4.899858/3.587005/5.544980ms.
Decode mean includes moved preparation:0.195544/0.188303/0.195717ms versus
0.717575/0.734280/0.762294ms. No end-to-end gain;default early preparation stays
FALSE. Not compared with remote-OFF;do not attach previous~11% general gains
to this new artifact. One order/three coordinates only,no beta/speed claim.

One AFTER-batch offline sequence91098 exits0:existing stopped logs/recordings
only,coverage plus exact repeat2 JFR for both conditions;no new Minecraft/test/
MOD-build/SSH run. Complete coverage inline8432/9863/8819(79.11/92.54/82.75%)
versus decoder8650/9814/8934(81.16/92.08/83.82%),all outside-window0.
Ready cache inline3395/3438/3496 versus decoder3453/3375/3682;pending prefetch
joins48/31/39 versus37/42/55. Early shares remain~35..42%,not a clear increase.
JFR inline17732samples/1120truncated,decoder18287/1158;features30.33/29.59%,
biome11.60/11.92%,remote management9.47/13.59% inclusive. Decoder pure section
prepare898samples/4.91%. Categories overlap,not durations/critical-path proof;
methods missing top150 are not0. The moved work remains server CPU work,and
source presently prepares BOTH primary and verification-peer replies even when
only one original terrain body will be applied. This is a concrete next lead,
not a measured attribution of the small whole-run difference. Next avoid useless
peer preparation or remove actual remaining server computation,then reassess
larger feature/biome bottlenecks. Goal remains active;publicalpha7 unchanged.
Evidence:prepared-sections-gate-20261006-113112-026/summary.json plus each
condition analysis/. Following implementation-time UNRUN text is HISTORY.

## Dev.17 early server section preparation (implemented; verification UNRUN)

Hypothesis: dev.16 did not demonstrate incremental gain; pack/prepare still
occupied generation workers. Opt-in WORLDGEN_ASSIST_REMOTE_PREPARE_SECTIONS=true
(or worldgen_assist.remote.prepare_sections) moves ONLY pure fixed-domain
original section serialization to the existing two bounded decoder workers,
before result readiness. Default false retains inline preparation. No live
chunk/biome/section/ticket/authority access; no new executor or network turn.
The decoded immutable data owns one safely published immutable representation;
no global cache, serialized attachment, mutable buffer escape or added approval.
Memory lives only with the already bounded pending/results cache. Duplicate
callers compute once. Peer alternatives each retain original data; every current
owner/epoch/audit/domain/shape/3x3 biome/height/empty-target/final authority check
and original target-strategy preflight remains at application. No partial-write
fallback. Original live state/biome objects,locks,recount and offsets remain.

Packing reuses scratch indices/codes per invocation and preallocates the
original getSerializedSize. Generated26.2,Fabric26.3,Forge66.0.3 and exact
Neo26.3.0.13-beta sources confirm SimpleBitStorage copies int[] and original
serialized sizing. Protocol12 unchanged;no Mixin target/new copied generation.
Production0.1.0-alpha.8-dev.17+mc26.3;publicalpha7 unchanged.

ALL edits before ONE sequential Run-PreparedSectionsGate -Execute batch:
exactly ONE existing exhaustive application method expanded for pure memoization,
concurrent callers,unchanged wire/no decoded attachment,all98304 voxels/four
counts,object identities and geometry. Three builds,small physical original/
decoder-prepared two-owner parity,then BOTH assistance-enabled inline versus
decoder view32 on natural weak E-server,two clients on same stronger PC,4workers,
owner32/global64/cache128/30s,FEATURES off/capture off,warm1/3same relocations.
Same JAR/source/coordinates,actual each path required;this isolates scheduling
from general remote-on/off gains. Native fresh runtime UNRUN,not implied by
builds. All dev.17 tests/runtime/performance UNRUN;no speed/beta claim.
Previous dev.16 completed results below retain their original identity.

## Dev.16 packed gate103141-722 completed (no demonstrated incremental gain)

One sequential batch/session3647 exits0:exactly1 affected existing method
(0 failures/errors/skips),3 builds,physical1813 shared format2 noise digests/
0 mismatch,actual complete applications711/758 and distinct peers696/642.
Required applied-1005,2000 and1000,-2005 match original. Actual bulk route
exercised. Fresh native110603-994 all6 steps pass:Forge1987/Neo1954 shared,
0 differences;ALL90/24 postmarker actual applications present/equal,both owners
use peers (Forge14/34,Neo1/4),shaping12/1 incidental. Native localview4/
owner16/global32/basewait1s correctness only. Neo10 of82 premarker warmup
applications lack original counterparts;outside targeted postmarker parity,
not claimed fully verified. No unchanged tests rerun;publicalpha7 unchanged.

Exact dev.16 hashes FabricCB54BF86BD6C33012FC471D62E36482655D184C0A5E350DAE99240DF7BF7176D;
Forge2E094484C830501537E75915C1EDDD0B43F567408738BD1BC78B816A208A8DA1;
Neo4362F1F3119AFE9D13225A11D0248988702574D14B5FEE73C01FAD4AF3A420AB.
Same-artifact weak E-server/two same-strong-PC clients,4workers/client,
ordinary view32,FEATURES off/capture off,assisted-first,warm1/3same relocations.
10658 tasks and3461 receipts/owner/repeat,0failed tasks/job timeouts/quarantines/
terrain differences/apply rejects,clean stops/frozen source+artifacts.
FULL97.284510/108.358822/107.306983s off,85.314926/104.385767/98.037085s on.
Receipt102.699225/114.933983/113.466624s off,90.010076/110.713088/102.887989s on.
CPU403468.750/452921.875/422531.250ms off,318453.125/316296.875/323562.500ms on.
SAME-repeat median ratios FULL-8.64%,receipt-9.32%,CPU-23.42%,all3 improve;
tickp95+6.91%,all3 higher. FULL gains3.67..12.30%. Not ratio-of-marginal-medians.
This is useful assistance versus off,NOT proof packed application beats dev.15:
different JAR/run from dev.15;application6.118664/4.461125/6.416479ms is mixed
versus prior same-order5.871810/4.872990/6.047382ms. No substantial/beta claim.

One AFTER-batch offline analysis of EXISTING logs/JFR (no new world/build/test):
actual complete8526/9762/8982 of10658 (80.00/91.59/84.27%),
direct5184/6336/5231,cache3286/3386/3701,prefetch joins56/40/50;
early share39.20/35.10/41.76%. Audit events377/186/362 are another population.
Exact repeat2 JFR17910 computational samples/1218 truncated;features30.97%,
biome selection12.10%,remote management8.72%,applicator.prepare5.33%.
Inclusive categories overlap,not CPU duration/critical path;missing top150
methods are not0. Preparation may offset avoided writes;do not claim a cause
without a same-artifact switch comparison. One initial compact arithmetic query
had a PowerShell pipeline parse error before output;corrected query succeeds.
Runtime/unit gates unchanged. Evidence csb-20261006-103559-752/u/analysis/.

Physical gate103142-439 actually finished10:56:56 with success/no issues,then
outer coordinator awaited redirected EOF despite child exit. Read-only process/
daemon logs proved only this batch's two Gradle daemons27752/13780(start10:31:43/
10:32:02) idle. Normal gradlew --stop stopped exactly2;EOF released and native
gate proceeded without rerunning any units/build/world/performance. Final
parent remains success. AFTER completed batch only its future build-launch
profile now adds--no-daemon to all3 builds,preventing retained ancestor pipes.
This harness-only repair changes no production/JAR identity;original copies
and measured evidence retain pre-repair harness identity. Syntax check only.

Next: preserve dev.15 reproducible baseline;do not treat packed route as a
proven improvement. A controlled opt-in switch/less allocation or earlier
preparation may establish its value;ordinary saved fast-profile/client window
usability also remains needed. All following implementation-time UNRUN text is
historical. Goal remains active;public release/beta unchanged.

## Historical dev.16 original-format bulk application (implemented; verification UNRUN then)

Hypothesis from corrected dev.15 metrics:comparison<0.0012ms versus whole
application~4.9..6.8ms. Existing JFR writeBlocks inclusive3.05/4.16% where
listed;missing top150 entries are not0. Samples overlap,not wall savings.
Reduce per-block palette lookup/previous-state/counter updates by server-owned
packed section states. Protocol12/fixed50-state payload/domain remains identical.

After every existing context/shape/current3x3 biome/height/empty-target check,
build server-only section local palettes/4096 indices from ALL immutable choices.
Use original Strategy index,PalettedContainer.unpack/write;preflight EVERY buffer
through original target recreate/read before any world write. Final authority
check remains after all allocations. Actual apply calls original live states
read (its own original lock) and original recalcBlockCounts for each section.
Keep live section/state-container/biome object identities;WG heights/ordered
postprocessing/markUnsaved remain. No sections from clients,no block registry
IDs on remote wire,no new Mixin/copied generation code/authority reduction.
Exact ProtoChunk/LevelChunkSection/PalettedContainer and exclusively canonical
AIR palettes only;custom or noncanonical/unused entries keep prior writer.
Never vanilla retry after partial write. Bulk route logs only after completion.

Primary26.2/Fabric26.3/Forge66.0.3/Neo26.3.0.13-beta original Strategy index is
(y<<4|z)<<4|x;stock block palette singleton0/otherwise>=4bits (fixed domain<=50/
6bits). Original read owns locks and checks raw lengths;write supplies its own
registry IDs. Native original recount retains loader-specific semantics (Neo
isEmpty vs primary isAir);do not copy primary counters/native constructor.
Production0.1.0-alpha.8-dev.16+mc26.3;publicalpha7 unchanged.

ALL edits before one Run-PackedApplicationGate -Execute batch:exactly ONE
existing application method expanded to compare all98304 voxels/four counts
against exhaustive original writes,live state/biome identities and current
edge/height cases. Three builds,small physical two-owner original/assisted
terrain parity with actual bulk use,then naturally weak E-server view32
assisted-first/off-on,warm1/3same relocations (FEATURES off/capture off,4workers).
Then fresh Forge/Neo two-owner pairs/view4 correctness only,actual bulk use/
all shared and postmarker applied digests/both-owner peers. No unchanged queue/
biome/peer/wire/JUnit suites. Every dev.16 test/build/runtime/speed is UNRUN.
Do not assert quicker/beta until completed evidence;extra preflight packing
can outweigh avoided writes and must be measured.

## Dev.15 confirmation222510-653 completed (reproducible moderate gain)

One sequential batch/session26427 exits0: reverse performance/coverage and
fresh Forge/NeoForge original-assisted pairs all pass. Unchanged production
f074234 and all3 exact dev.15 JAR hashes match gate214617-776; its5 successful
method XMLs/build evidence retained,not rerun. Publicalpha7 unchanged.

Same weak E-server/two clients on one stronger PC,view32,4workers/client,
FEATURES off/capture off,warm1/3identical relocations,now vanilla-first.
10658 tasks and3461 receipts/owner/repeat;0failed tasks/job timeouts/quarantines/
terrain differences/apply rejects,clean stops. FULL99.374207/111.283994/
106.076971s off,84.105120/98.873131/97.395035s on.
Paired medians FULL-11.15%,receipt-10.91%,CPU-23.75%,3/3 improved;
tickp95+3.92%,all3 higher. Both execution orders combined: FULL-11.36%,
receipt-11.74%,CPU-25.56%,6/6 improved;tickp95+3.10%,all6 higher.
Six pairs repeat the SAME three coordinates,not six independent seeds.
This is reproducibility in this environment/profile,not universal/default
performance,beta or causal before-after attribution to the dev.15 edit.
Reverse actual complete coverage8580/9690/8859 of10658;direct5181/6192/5096,
cache3339/3453/3721,prefetch joins60/45/42. Early share39.62/36.10/42.48%.

Fresh native gate224555-143 passes6 steps: Forge1971/Neo1954 shared format2
noise digests,0 differences;18/27 postmarker actual complete applications ALL
present/equal in original,both owners use distinct peers. Forge shaping1.
Actual native8192 hints/180s retention/prefix128 exercised. Local view4/owner16/
global32/basewait1s correctness only,no native speed claim. Neo25 premarker
warmup applications lack original coordinate counterparts; they are explicitly
outside targeted postmarker parity,not asserted verified. No unit/build rerun.

Rare LIVE biome-only recovery now observed once in reverse measured3:
chunk-2011,3041,primaryb9d4bf7c-0692-4519-acf0-d4eb869a4baf,
peerdec10215-ea42-4ccb-86b1-6f6b48f55bc8;pending then choice_applied side=peer,
peer_terrain_applied and complete98304 samples. Original whole terrain agrees;
the current authoritative server3x3 biome digest selects the ORIGINAL peer
payload before writes. Current dual epochs/final guards remain. Audited=false;
raw capture off,so no independent full-original terrain proof for this witness.
This demonstrates live mitigation,NOT the cause/fix of private biome history
or the old exact failed coordinate. No normalization or weakened comparison.

Evidence: test-artifacts/indexed-terrain-confirmation-20261005-222510-653/
summary.json and both-order-summary.json;csb-20261005-222513-948/u/;
terrain-native-gate-20261005-224555-143/. Next investigate actual remaining
costs and usable explicit configuration. Historical UNRUN paragraphs below
retain their original checkpoint identity and no longer describe current status.

## Historical dev.15 confirmation batch prepared (UNRUN at that checkpoint)

Run-IndexedTerrainConfirmation reuses gate214617-776's exact5 method XMLs,
common/native source identity and all3 JAR hashes;no production change or new
unit/build run. One sequential batch reverses the same weak E-server view32
pair to vanilla-first,warm1/3identical relocations,then fresh local Forge and
NeoForge two-owner original/assisted complete+peer pairs. Native view4/owner16/
global32/basewait1s are correctness only;require actual8192-hint/180s/prefix128
policy plus original dependency dispatch/both-owner peer applications and all
shared/applied noise digests. Physical performance retains original FEATURES
off/capture off and4 workers/client. All new runtime/reverse results UNRUN.
No beta claim; prior failed/history identities stay. Finish harness edits before
this one batch,then read compact results/all failures together. See
[validation results](TEST_RESULTS_LATEST.md) for the retained original dev.15 proof.

## Dev.15 gate214617-776 completed (promising acceleration; not beta)

Single sequential batch/session38614 exits0:exactly5 affected methods,0 failures/
errors/skips,all3 builds,physical two-owner Fabric1813 shared format2 noise digests/
0 mismatch. Actual complete applications ownerA689/ownerB753;distinct peer use
652/680,both owners. Required applied coordinates-1000,1995 and994,-2001 match.
Actual indexed policy16384/180000ms/dispatch256 and task-dependency dispatch
were exercised. Native fresh runtime remains UNRUN; builds are not runtime proof.

FabricSHA953C146A3D264C4316095683B68F322A4154B2AF42CBC7A9F7C504EDD0523D64;
Forge529C613E8E80FCD2BCD24E6BC6952A841C1296758BF5531461A8B3575CBF39B5;
Neo0ADFA3E92FE9F0A5D703DABB20DE5135936A1840AE74927C9572EB1E2A2BA80A.
Ordinary csb-20261005-214937-964/u is COMPLETE,assisted-first,same candidate JAR
for both conditions,original FEATURES off,capture off,4 workers/client,two clients
on one strong PC,naturally weak unrestricted E-server,view32,warm1/3same repeats.
10658 tasks and3461 receipts/owner/repeat,0failed tasks/job timeouts/quarantines/
terrain differences/apply rejects,clean stops/frozen source and artifacts.
FULL off98.062992/110.959155/108.895041s,on82.389949/98.331352/96.545223s.
Receipt off103.612664/117.036211/114.871167s,on87.242001/103.528191/101.163937s.
CPU off397890.625/446218.750/419468.750ms,on322031.250/315906.250/304640.625ms.
Same-repeat median ratios FULL-11.38%,receipt-11.93%,CPU-27.37%,3/3 improved.
FULL gains11.34..15.98%;tickp95+1.25%,all3 slightly higher (12.6085/12.3149/
11.4882ms off;13.0910/12.4691/11.5630ms on). Useful consistent acceleration in
this batch,not reproducibility/beta. Dev.14 used a different JAR/opposite order;
do NOT claim the difference from its3.93% proves this edit's causal effect.

Offline stopped-log helper joins actual original assignments/all98304-sample
applications to same-window NOISE completions:8173/9581/9054 of10658
(76.68/89.89/84.95%). Direct4818/6057/5479,ready cache3308/3489/3512,
prefetch joins47/35/63. Ready cache is31.04/32.74/32.95% of tasks,versus
descriptive dev.14 22.63/21.51/20.90%;total early application share41.05/36.78/
39.49% did NOT increase over dev.14. Separate already-ready results from pending
prefetch joins; do not equate the two or omit direct applications. Accepted full
audit events493/173/306 are a different population from actual applications.
Sampled200-tick maximum reservoir4545;actual dispatched hints older than30s
816/1384/1438,max ages40.93/47.98/49.80s. Thus the enlarged reservoir/retention
were actually used,not just configuration. No extra tickets/generation work.

Three exact measured-window EXISTING JFR analyses (no extra tests/build/worlds):
computational samples18820/17784/18498,truncated161/1172/923. Queue inclusive
0.133/0.180/0.184%,features19.10/30.10/25.74%,biome selection13.19/11.79/13.04%,
remote management11.99/8.58/10.90%. Categories overlap; not CPU durations or
critical-path proof. Methods missing beyond top150 are NOT zero cost. Initial
offline invocation auto-converted JSON dates to local display strings and stopped
before output; corrected invocation preserves ISO strings (-DateKind String).
Original runtime/JUnit gates did not fail or rerun. Prior queue2.11..2.30% is a
different-artifact/order descriptive comparison,not a controlled edit attribution.
Peer biome-choice pending/applied0;old rare private discrepancy not reproduced.

Next: same-artifact opposite-order ordinary view32 comparison without rerunning
unchanged units/builds;fresh targeted native runtime for this changed common
queue;then remaining measured server biome/application/feature cost hypotheses.
Do not broaden tests or claim beta before concrete speed/stability gaps close.
Publicalpha7 unchanged. Following implementation-time UNRUN and prior failed
checkpoints remain HISTORY; dev.15 production is now verified in the above scope.

## Dev.15 indexed early-demand reservoir (implemented; verification UNRUN)

Hypothesis: actual dev.14 complete coverage is80..93%, but most applications
are direct demand. Preserve already observed earlier work to hide reply latency.
GenerationPrefetchQueue now maintains bounded distance/FIFO indexes per owner,
an exact expiry index and pending-owner validation. Mutations remove entries
from every index; unchanged demand validates only newly offered hints; movement
rechecks the reservoir with original nearest-owner/view logic. Donor eviction
retains nearer hints. Immutable round-robin snapshots retain stable equal-distance
order/lookahead rotation; dispatch reads at most4*max_in_flight (256 here),
without sorting/materializing all16,384 candidates after each removal.

Only explicit complete+allow_complete_terrain opts into max_in_flight*256 hints
(capped16,384) and180s metadata retention. Other kinds retain*16/job timeout.
Actual job deadline30s,cache128,owner32/global64,epochs,current task eligibility,
persisted status,shape guards,audits/peer comparisons and final application stay.
Hints contain only existing observed tasks/positions; no tickets or invented
coordinates. Source-verified original TERRAIN dependencies/view halo and existing
Mixins are unchanged. A retained hint never authorizes world writes.

All implementation finishes before one sequential batch:
Run-CompleteTerrainGate -Execute -IndexedPrefetch -ViewDistance32
-ConditionOrder assisted-first. Exactly5 affected methods:3 existing queue
mutation/order/fairness methods,1 bounded16,384-entry oracle covering prefixes/
expiry/movement/owner cleanup,and1 explicit-mode/deadline policy method. Three
builds,small physical two-owner original/assisted parity,then same-artifact weak
E-server ordinaryview32 off/on,warm1/3repeats,original FEATURES off,capture off.
No unchanged transport/peer/light/fragment suites. Fresh native runtime remains
UNRUN. Offline Measure-CompleteTerrainCoverage reads stopped logs to join every
actual application source to measured NOISE coordinates; direct demand must be
included. All dev.15 tests/builds/runtime/performance UNRUN; no speed/beta claim.
Publicalpha7 and prior failed evidence remain unchanged.

## Dev.14 gate205235-246 completed (modest gain; not beta)

After all repairs, single sequential gate205235-246/session47792 exited0:
exactly3 affected methods,0 failures/errors/skips,all3 builds,physical two-owner
Fabric1803 shared format2 digests/0 mismatch. Complete applications740/770;
distinct peer applications693/703,both owners. Source26.2/Fabric26.3 plus exact
Forge/Neo sources confirm ProtoChunk's highest-generated-status BIOMES guard;
fast path retains it. Native fresh runtime remains UNRUN.

FabricSHA C337FA3EA449B94B964401F1F22DA5C16DED59B03B397D6B4EEF7BB25E46A010;
Forge577C1F1814FEF762B09DDF762B0AB9AFB83179601068D71D8642B1761D2FF123;
Neo71BDC1AF5D6F3EFC2323468BCAFE809EAF412B65FE3997EFCE7218675C27A1AB.
Ordinary physical view32 csb-20261005-205555-565/u is COMPLETE,vanilla-first,
original FEATURES off in BOTH,capture off,4 workers/client,two clients on the
same strong PC,naturally weak unrestricted E-server,1warm/3same relocations.
10658 tasks and3461 receipts/owner/repeat;0 failures/job timeouts/quarantines/
terrain differences/apply rejects,clean stops/frozen source and artifacts.
FULL off97.450917/108.225745/108.635665s,on92.448257/103.972431/106.412671s.
Same-repeat medians FULL-3.93%,receipt-3.75%,CPU-22.01%,all3 improved;
tick p95+2.16%(2 higher). FULL gains2.05..5.13%. This is modest acceleration
and CPU distribution,not substantial/beta. Dev.13 used a different artifact
and opposite order; do NOT attribute the lower3.93% versus7.08% to this edit.
Actual application means5.729/4.945/6.312ms; prior7.079/5.077/7.568ms are
descriptive different-run values,not a controlled causal edit comparison.
Rare peer-biome choice pending/applied events0; prior discrepancy not reproduced.

Offline exact-window JFR reports (6) and actual-application coverage reports
read EXISTING stopped recordings/logs only; no additional JUnit/build/world run.
Full original application log events with98304 served samples,all sources,
joined via actual server-issued UUID/coordinates to measured NOISE completions:
dev.14 8531/9864/8775 of10658 (80.04/92.55/82.33%); dev.13 8607/9796/8834
(80.76/91.91/82.89%). Prefetch+cache alone omits direct demand applications:
dev.14 direct4838/6046/5234. Do not claim only35% total assistance coverage.
Accepted server-full audits498/178/287 per interval; these are not exactly the
same population as applied jobs. Inclusive feature samples18.53/29.67/24.29%,
prefetch dispatch~3.54/4.01%(where top150). Samples overlap,not CPU durations
or critical-path proof; missing methods beyond top150 are NOT zero cost.

Next hypothesis (NOT IMPLEMENTED): most real assistance is still direct demand,
so remote latency is exposed despite already80..93% offload. Existing hint
reservoir is maxInFlight*16=1024 at this profile,while10658 existing terrain
tasks are needed; hints expire after the30s job timeout although generation
lasts~100s. A larger bounded metadata-only reservoir with efficient maintained
spatial/expiry indexes and separate bounded hint lifetime may preserve earlier
actual requests and turn direct waits into ready results. Do not just enlarge
the current full scans/sorts or invent coordinates/tickets. Keep owner/view/
epochs/persisted-eligibility/shaping/authority/job quotas and original fallback.
Measure original/off versus candidate/on with identical candidate artifact and
record actual early/ready versus direct applications; no speed claim until run.
Beta also needs native affected runtime,actual rare-branch verification and
further reproducibility/stability. Publicalpha7 unchanged; historical failed
204952-833 and implementation-time UNRUN paragraphs below remain HISTORY.

## Dev.14 reduced application scans (first unit gate failed; repaired batch UNRUN)

Source26.2/26.3 ProtoChunk.getNoiseBiome first rejects generated status<BIOMES,
then calls ChunkAccess. Direct section path therefore additionally requires
status>=BIOMES; other/early chunks use original getter and its exception. Initial
204952-833 fixture omitted BIOMES and original oracle failed; no runtime ran.
Fixture repaired and same existing method checks early-status rejection.

Dev.13 checkpoint f543a5d retains gate200326-361 and exact original evidence.
Offline reads of existing JFR only (no runtime/tests) produced exact per-repeat
measured-window reports under csb-20261005-200714-410/u/analysis. Dev.13 complete
application prepare+write appears in ~7.4..9.4% of computational samples
(where listed in top150); features18.8..29.0%,prefetch dispatch~3.7..3.9%.
Inclusive categories overlap and are NOT CPU durations or predicted wall gains.
The aggregate JFR reports also include short between-repeat gaps; prefer the
six exact-window reports. Terrain/surface work still remains locally.

Dev.14/protocol12 keeps the exact digestv2 framing/all quart voxels/unused
palette names. One invocation obtains and geometry-checks each of9 chunks once,
captures the palette union,then scans original sections directly ONLY for exact
ProtoChunk class. Source26.2/26.3 ChunkAccess.getNoiseBiome clamps quartY,chooses
(y-minQuartY)>>2 and section.getNoiseBiome(x&3,y&3,z&3); aligned complete geometry
puts every scanned Y inside that range. Other chunk classes retain original
overridden getter. No persistent live-window cache. Applicator reuses this same
palette union instead of rereading all9 chunks/palettes.

Height consistency checks stop only after BOTH original WG predicates found
their first match. Record highest code!=canonical AIR0 during that scan; all
CAVE_AIR and other states above WG heights remain real writes. Application
starts at that bound,keeps original z/x/descending-y write order,all section
locks/original setBlockState counters/heights/ordered offsets and authority
checks. Constructor/decode still checks EVERY choice/domain; no reduced biome,
peer or full audit verification,game target/thread/pipeline change.

Minimal affected batch: two existing TerrainBiomeWindow methods now compare
against independently framed original getter across full negative384-height
geometry,unused names,immutable summary,nine reads and overridden getter.
One new application method compares all98304 voxels and four original section
counts against exhaustive writes,plus empty/cave-air/water/no-floor/max-height
and both malformed heights. No unchanged peer/transport/lifecycle/fragment
suite. Run-CompleteTerrainGate -Execute -LeanApplication -ViewDistance32
-ConditionOrder vanilla-first:3methods,3builds,small physical two-owner parity,
then naturally weak E-server ordinary view32 off/on (original FEATURES off,
capture off,warm1/repeats3). Finish all edits before this one sequential batch.
All dev.14 verification UNRUN; no beta,causal speed claim,native fresh runtime
or demonstrated recovery of the old rare biome disagreement.

## Dev.13 completed gate200326-361 (not beta)

Single sequential gate `test-artifacts/block-density-gate-20261005-200326-361`
passed: exactly2 affected peer methods (0 failures/errors/skips), all3 loader
builds, physical two-owner Fabric correctness with1792 shared format2 noise
digests/0 mismatch; actual complete applications ownerA760/ownerB781 and
distinct peer use for both. Fresh native runtime remains UNRUN.

Same-artifact ordinary physical view32 comparison `csb-20261005-200714-410/u`:
naturally weak E-drive server, two clients on the same strong PC (4 workers
each), original FEATURES off in BOTH, diagnostic capture off, assisted-first,
1 excluded warmup/3 same relocations,10658 tasks and3461 receipts/owner/repeat.
Same-repeat median ratios: FULL-7.08%,receipt-7.42%,CPU-22.15%;3/3 improved.
FULL improvement ranges0.31..9.68%; tick p95+2.62%,all3 higher. Failures/job
timeouts/quarantines/terrain differences/apply rejects0; clean stops. This is
modest descriptive acceleration and useful CPU distribution,not substantial
speedup/reproducibility/beta. Opposite order/native stability still pending.
Biome-choice pending/applied events0: branch unit checks passed,but this run
does NOT reproduce or prove recovery of the prior private biome disagreement.

Exact SHA256 Fabric E59A89AF5EB80CB0936E102FC22B48C0E108BA07E790A552F993E7A6C2A8E4A2;
Forge BDA16E9E858967BF6A72F9109E84B0DC5D4F8EB5C748880DB77C3AB3A96DF7FB;
NeoForge0924D4503C8240D077540B9D642DF91672E87ABE2E7A6D1DE954864316B22FE9.
No release/tag changed. The following implementation-time UNRUN paragraphs
are retained as HISTORY,not the current verification status.

## Dev.13 local peer-biome choice, UNRUN

Peer results bind exact matching requests and every terrain block,WG height and
ordered fluid offset. Only a biome-digest difference permits retaining both
immutable original outputs in local dual-current-owner approval. Existing
CompleteTerrainApplicator prewrite3x3 server digest/palette scan selects an
original matching output,never substitutes a hash. Neither match rejects before
writes,then existing original fallback. All generator/geometry/shape/height/
empty-target/authority checks remain; changed terrain still quarantine.
Local choice data disappears on packet decode; no protocol/Mixin target change.
choice_applied records actual selected side after successful application only.
Default peer opt-ins/audits/quotas remain. Cause unresolved; targeted2methods/
3builds/Fabric correctness/original-FEATURES view32 pair pending. Not beta.

## Interleaved probe194623-235 and proposed recovery

All4 private-style cache/carver histories match at actual failed coordinate.
Cause is unresolved. Proposed next change keeps both original immutable outputs
when whole terrain agrees but provenance hashes differ,and existing original
server3x3 biome validation selects only an exact matching output before writes.
Neither matches:original local fallback; terrain mismatch still quarantine.
Process-local alternative must carry both epochs,never enter packets,replace
hashes or bypass audit/domain/shape/height/prewrite guards. Unimplemented.

## Dev.12 diagnostic evidence193053-041

Probe method/Fabric build/runtime/inspection pass:7822 exact body/window/digest
captures and3574 actual server independent pairs agree,0quarantines. Previous
real mismatch not reproduced; generation unchanged,NOT fixed/β/performance proof.
New analysis profile interleaves original17x17 carver biome queries between
81 private-style job centers with cached121 BIOMES chunks,4 traversal orders.
Original bulk biome reflection plus original resolver,not copied terrain/carve
or production state. Full target9-chunk digest/voxels/final carver lists compared.
Profile UNRUN; ordinary client cache/interleaving hypothesis still unproved.

## Dev.12 public biome diagnosis, UNRUN

Existing private computer exposes an optional diagnostic overload,used only
by clients. On its owned worker before cache reuse,capture immutable result,
exact assigned shaping/context and full3x3 palette/voxel window. Defaultfalse,
public8675309 final-region bounds,4096pairs/512MiB/process; no main/network wait
or server filesystem write. Existing three-arg server calls use null probe.
No original biome/terrain/surface/carver computation or authority change.
Offline inspector reconstructs digestv2 from exact all13824 samples and unused
palette names,validates original result decode and server-issued independent
pair UUIDs/equal requests,then reports actual voxel/palette differences.
180713 offline new-coordinate history probe found none; actual cause unproved.
Dev.12 one affected probe method/build/single ordinary reproduction pending.

## Diagnostic checkpoint174932-834

Ordinary dev.11 view32 repeated a peer disagreement at-2051,3027. Immutable
whole outputs match blocks,WG heights and ordered postprocessing; biome-window
digest alone differs. Existing quarantine/fallback correctly rejects it. Its
actual voxel/palette cause is unknown; original RTree history behavior alone
is not proof. Probe at previous coordinate captured matching outputs instead.
Analysis-only original bulk-biome helper can now select either known public
failure coordinate without changing generation/Mixins/authority. New-coordinate
offline run pending. No speed/beta claim or weakened comparison.

## Dev.11 selected-coordinate evidence capture UNRUN

174130-580 finds0biome/window-digest/carver-biome/ordered-carver differences
across4 original histories. The actual failed pair's~14ms computations produced
same99506 raw length but3512/3513 DEFLATE lengths; no bodies remained. New explicit
public-only diagnostic saves at most16 original encoded bodies plus complete
server request/shaping and worker thread per client for-2012,3041. Defaultoff,
existing compute worker/fileIO only,does not normalize,repair,approve or change
results. Its one-method/Fabric/same-view32 batch is UNRUN. Next compare actual
component bytes/group identical assignments; no assumed cause or speed claim.

## Biome history173832-248: target window stable in four orders

Synthetic nearest-biome tie is history-sensitive but exact failed9-chunk window
all13824voxels/digest equal4histories. Carver biome lookup separately reaches
17x17 source chunks atquartY0 in dx/dz order. Helper now compares those289
original resolved biome names and ordered carver registry inputs per history;
extension UNRUN,still no terrain generation. Do not attribute failure to ties
without a relevant witness. Actual failed result bodies remain unavailable.

## Dev.10 reproduction outcome / next isolated biome hypothesis

172225-719 ordinary assisted32 has0peer mismatches/quarantines,31,974 measured
tasks,clean stop,one modified test/Fabric build passed. Original failure remains;
diagnostics don't fix generation. New offline helper runs original private
doCreateBiomes only over4 x9 failed-window chunks and4 warm chunks/history.
Forward/reverse target order and earlier owner regions vary original search
history; compare13824quart values plus exact digest. Synthetic Climate two-leaf
history witness checks sensitivity. No actual failed payload retained,so any
finding remains a cause hypothesis. No terrain/runtime/production change.

## Dev.9 ordinary mismatch / dev.10 diagnostic hypothesis

Reverse170117-117 ordinary combined repeat3 has an actual distinct-worker
result mismatch at-2012,3041. Both quarantined; local original fallback reaches
FULL but does not make peer correctness pass. Other comparisons blocked.
Dev.10 adds bounded failure-only component breakdown before same strict peer
rejection; compute/transport/authority untouched. One-method/Fabric/single-view32
reproduction batch unrun. Candidate beta/readiness withdrawn pending diagnosis.
Original Climate.RTree ThreadLocal last leaf plus strict distance replacement
can retain equally fit biome by search history in both26.2/26.3. Private workers
have different warm/cached lookup histories; whether that explains this payload
is only a hypothesis until component evidence. Keep actual server biome digest
and entire peer equality. Don't globally canonicalize authoritative biomes.

## Ordinary saved-light checkpoint165556-107

One reader test passes after original omitted-zero-layer fix. Parallel and
assisted each match all10,649,600 light values in50interior/162halo own-block
chunks. Original retains20 SKY mismatches across two adjacent chunks,Y80..82;
BLOCK0. Gate stays failed. Ordinary stage ordering is a possible explanation,
not proved; no saved data normalized. Next same-JAR reverse-order performance
adds missing original+remote control without rerunning unchanged tests/builds.

## Own-saved-block lighting invariant (implemented, UNTESTED)

Initial165307-729 all three conditions failed only SKY,including original.
Original serializer deliberately omits all-zero allocated DataLayers. Merely
loading present SkyLight fields incorrectly treated those as absent topology,
leaking above-layer15 into zero sections. Corrected reader uses only original
allocated section geometry to restore omitted zero layers before raw saved
overrides; no expected values are copied. One test now covers zero omission.
Same offline batch pending; no ordinary generation bug conclusion.

Analysis-only helper reconstructs private162 FULL chunks per ordinary condition
from saved block-state palettes; initializes original chunk sky sources,registers
original24 world sections, enables columns and propagates original block/sky
light to quiescence. No world generator/features run. Every value in50 interior
chunks incl Y=-80..335 is compared with a separate read-only saved-storage view
using original sky top/missing-layer behavior and block missing=0. Raw saved
bytes/presence remain untouched. Two-chunk halo exceeds light's15-step lateral
reach. Baseline original is a necessary control for checker/boundary assumptions.
No result yet; not cross-world voxel/decoration or general native parity proof.

## AH dev.9 completed targeted pipeline and ordinary view32 measurement

Resume155345-461 completes with identical dev.9 JARs/production and retained
142412-76810-test/three-build/physical/Forge proofs. Fresh Neo strict882 all4
stages match,1254 feature overlaps/0conflicts and both owners complete+peer.
All ordinary performance fixtures/replay/freeze are disabled. Parallel alone
slows FULL5.84%/receipt5.55%;parallel+clients versus original/off shortens FULL
16.33%/receipt15.35%,serverCPU20.63% paired medians,all3 improve,while tickp95
worsens7.25%. Same31,974 tasks/condition,3461 receipts/owner/repeat,0timeouts/
failed tasks,clean stops. This demonstrates useful client distribution with
this scheduler,not superiority over original+clients (unmeasured) or beta.
Source review: old synchronous feature bodies sum~40s in repeat1;parallel body
compute mean4.15ms versus queue15.21ms/light queue8.02ms. These measured waits
suggest broad async conflict ownership offsets parallelism; they are not a
proved causal decomposition. Keep R8/point ownership until a source-verified
safe change. First close reverse-order/control and ordinary saved-light proof.

## Historical dev.9 partial pipeline verification (superseded)

Gate142412-768:10methods/3builds, four physical fixtures+strict comparisons,
Forge original/assisted+strict comparison and Neo original runtime pass.
Every882 physical/Forge terrain/decoration/structures/light equal. Neo hook
preserves actual datamap100/100/200 and logs canonical skeleton/spider/zombie.
Only coordinator expected1/1/2 and stopped. Pinned Neo data_maps/entity_type/
monster_room_mobs.json verifies actual weights. Correct marker, restrict resume
to identical production/tests/builds/child harness and all three JAR hashes,
keep original failure. Neo assisted/parity and view32 trio remain pending.

Dev.8 fixed-phase physical+Forge strict882 noise/decoration/structures/light
match. Neo10block-entity differences remain and prevented performance. Saved
inspection141051-985 uses original codecs over882:0changed voxels/final-height/
light,10 spawner SpawnData.id differences (spider/skeleton),loot seeds equal.
Neo API MonsterRoomHooks25..28 builds WeightedList from unsorted datamap map
entries;37..38 selects with original feature RNG. Generated MonsterRoomFeature
delegates hook; primary26.2/Fabric fixed arrays, Forge ordered DungeonHooks
builder. Unordered registry iteration
is a comparison confound hypothesis; no ordinary off/off runtime was run.

Dev.9 fixes order only during an actual scoped fixture feature body, sorted by
registered mob id, retaining exact original Weighted values/weights and selector.
Root ThreadLocal sets real fixture level for original body invocation and removes
in finally. No normal mob-choice change, no client/performance fixture behavior.
Neo-only Mixin/remapfalse/separate config(defaultRequire1); cache changes with
original list identity. Log actual order weights. One focused weighted/RNG method
added,now10; completed scope above, remaining runtime/performance pending. Strict ids remain in NBT
comparison. Fixed-phase fixture does not prove ordinary mixed-stage gameplay;
beta gap and original failed results remain explicit.

## Historical dev.8 implementation-time pipeline (superseded)

## AH dev.8 free idle CPU permits; canonical fixture phases (UNTESTED)

Dev.7 all four physical runs complete,but strict comparisons fail2 intermediate
decoration/25 saved light coordinates in all serial/parallel/assisted conditions.
Read-only saved inspector134027-413 confirms all882x98,304 final voxels and final
saved Heightmaps tags equal; light includes real changed nibbles and presence.
Do not classify as harmless or erase failure. Native/performance were unrun.

Initialization original invocation averages<0.2ms; original future ownership
averages35-47ms. Dev.8 separates actual execution permits (max2) from retained
async ownership (total admittedmax128). A returned future frees its worker
permit, while conflict region and original completion/status callbacks stay
owned until finish. Same FIFO/bypass/failure/observer cancellation/draining.
No new executor or uncoordinated body. Existing async test adds third distinct
owned future before first two complete; active ownership may exceed workers,
executing/peakExecuting diagnostics distinguish CPU permits from ownership.

Fixture-only phases remove uncontrolled terrain/feature/initial-light timing:
hold1682 demanded TERRAIN completions until original bodies ready,then1458
FEATURES canonical order,then1458 original INITIALIZE_LIGHT jobs via existing
message/owned queue. Snapshot every1250 before original SPAWN. Same882 tickets,
no expanded equality scope or dropped fields. Geometry stock FULL Terrainradius2
plus FORCED FULLradius2 implies scope14 (two29x29); actual dev.7 logs cover1682.
Require actual phase/order/counts. Pure controlled-fixture proof is not ordinary
mixed-stage gameplay correctness; that remains a beta gap. All fixtures false
in ordinary view32 performance. Nine methods/3 builds/fresh physical/native/
performance dev.8 all UNRUN. Keep primary26.2 and actual26.3 sources distinguished.

## Historical dev.7 implementation-time pipeline (superseded)

## AH dev.7 FEATURES and INITIALIZE_LIGHT ownership (UNTESTED)

Dev.6 four physical fixtures passed all882 noise/decoration/saved structures
comparisons (serial/parallel/assisted), actual disjoint overlap and both-owner
complete/peer/nonempty shaping. Forge fixture failed before arm because native
Entity.setPosRaw forces FULL synchronously, before all882 tickets are inserted.
Dev.7 guards only that discarded call for active two fixture players; unchanged
ordinary movement/other entities. Primary26.2/Fabric target lack that call;
require0 explicit. Native/performance dev.6 unrun; current dev.7 allproofunrun.

Original initializeLight scans sky sources then sets ProtoChunk.lightEngine.
Neighbor FEATURES may update blocks while source scan and engine attachment
are separated when FEATURES are asynchronous. This is a source risk, not a
measured regression. Dev.7 reserves point ownership for stock INITIALIZE_LIGHT,
R8 for FEATURES,globalserial for unexpected geometry,through original future
and synchronous stage publication before release. Same bounded128-body queue,
1/2 workers; no extra executor, joins, tickets or retries. Generation/loading
stock FULL accumulate radius1 for both stages, so message reservation18;
fixture replay still<=9FEATURES per message. Propagation stays original.

Source initializeLight:primary142/146/147,Fabric146/150/151,Forge/Neo157/161/162.
ChunkStep.Builder default write radius=-1; generation/loading init directradius0.
ThreadedLevelLightEngine target initializeLight138 uses PRE section state and
POST enable/retainData. Light interval covers original async completion, not
CPU compute time. Feature timings remain synchronous original invocation only.
SerializableChunkData copies nonempty block/sky arrays:primary345/346,
Fabric334/335,Forge336/337,Neo374/375; writes primary438/442/flag453,
Fabric419/423/434,Forge421/425/436,Neo473/477/488. SavedLightDigest preserves
flag=true and every present2048-byte array, sorted sectionY including exterior
-5/20. UniqueY/bounds<=26 enforced; no byte/presence normalization. Require all882
saved-light equality in addition to prior comparisons before performance.
Nine affected methods only; dev.7 tests/builds/runtime/performance UNRUN.

## Historical dev.6 implementation-time pipeline (superseded)

## AH dev.6 fixture guards both movement and teleport acknowledgement (UNTESTED)

Dev.5 original completed generation/snapshots/clean stop,but main tick27,980ms
and only one player pause marker failed fixture coverage. No enabled/assisted/
native/performance ran. Actual26.3 teleport acknowledgement also validates client
position through private handlePlayerPositionChange,unlike primary26.2. Guarding
public movement packets alone cannot prevent its collision FULL wait.
Dev.6 guards the shared synchronous(DDDFFZZ)V helper,after callers' original
thread/id/value checks. Acknowledgement clears original state normally;network
keepalive/context/results stay active. Exact two fixture players' tick/doTick
and this collision helper pause only until scoped SPAWN completion/failure/close.
Ordinary/performance behavior unchanged. Strict two actual pause markers,all882
comparisons,both-owner complete/peer/shaping and clean stopped proof remain.
All dev.6 selected9 methods/builds/runtime/performance UNRUN. Beta unproved.

## AH dev.5 fixture keeps server connection loop progressing (UNTESTED)

Dev.4 serial strict882 noise/decoration/saved structures now match after
completion publication correction. Parallel1458 features/1250 snapshots/SPAWN
completed,but main tick waited31,247ms on FULL while the fixture held SPAWN;
both clients timed out and runner failed disconnect wait. No assisted/native/
performance executed. This is fixture liveness failure,not ordinary speed proof.

Vanilla frozen ticks deliberately exclude Player entities. Explicit dev.5
fixture pause affects only exact two named players while scoped SPAWN completion
is outstanding:cancel ServerPlayer.tick/doTick and movement collision validation.
Original PacketUtils dispatches movement to main thread before cancellation;
network keepalive/context/remote-result handlers remain unchanged and active.
Once all1250 original SPAWN futures finish (or fixture fails/closes),pause ends.
No production/player/performance change with startup flagfalse. Existing fixture
methods assert pause lifetime;still9 selected methods. Require actual pause
markers,both-owner in-scope complete/peer/shaping and strict882 comparisons.
All dev.5 tests/builds/runtime are UNRUN. Beta and substantial speedup unproved.

## AH dev.4 source-based completion-order correction (implemented, UNTESTED)

Dev.3 fresh physical parallel fixture matched all882 noise/decoration/saved
structures with1295 actual overlapping pairs/0 conflicts. Serial2 intermediate
terrain+height digest differences remain,despite all882 saved final block voxels
matching in read-only inspection. No native/performance executed; assisted
fixture completed generation but failed actual in-scope assistance/onboarding.

Feature queue released its active footprint before completing result callbacks.
Original ChunkStep.thenApply updates ProtoChunk persisted status; neighboring
setBlockState chooses heightmaps by persisted status. Dev.4 completes original
result and synchronous stage callbacks first,then releases and dispatches next
conflicting work. This corrects a source-proven ordering risk; causal explanation
for the2 differences remains a hypothesis until fresh strict comparison.
New stage-order latch method verifies conflict cannot start while status commit
callback is executing; shutdown gate synchronizes changed publication order.

The fixture now installs scope/freezes,puts exact two named participants into
creative at their actual fixed centers via original ServerPlayer.teleportTo,
then inserts the same882 tickets. Ordinary /tp additionally grounds entities,
whose supporting-block collisions can wait for existing demanded FULL before
later creative/second-owner commands. Marker/offset must precede atomic arm.
No general demand-policy or ordinary gameplay movement change. Performance
forbids fixture control and still uses ordinary view32 workload. Nine affected
methods/three builds/fresh physical/native/performance are UNRUN. Beta unproved.

## AH dev.3 correctness-only fixture (implemented, UNTESTED)

Dev.2 physical runs show equal882 NOISE/saved-structure tags but decoration
differences284serial/377parallel/366assisted. Original controls also differed272;
read-only saved voxels confirm real block changes. Production214 class entries
match between controls except stopped storage logger; control JAR identities
are not identical. Strict safety remains unmet,no AH performance executed.

Fixed882 original FORCEDlevel31 tickets imply FULLradius2 (1250) and
FEATURESradius3 (1458),observed identical inventory in all four prior runs.
Explicit public-seed fixture inserts all882 tickets via original ChunkSource
update API before waiting; ordinary forceload/ServerLevel.setChunkForced waits
on one FULL and would deadlock the barrier. Existing worldgen scheduler is
captured even for OFF. Baseline records1458 original starts; other fixtures
replay complete bounded fixed-coordinate admission,at most9 per guarded message.
Normal owned128-body admission/conflict/FIFO bounds remain. Scoped SPAWN futures
wait for all1458 FEATURES and1250 SPAWN arrivals; all1250 snapshots precede any
scoped original SPAWN body. Actual original frozen tick manager is checked at
arm/body/snapshot. Original features/stage futures and local fallback unchanged.
Default fixture off;diagnostics/seed8675309/stockOverworld/-64,384 gates. This
changes test scheduling only; performance explicitly forbids fixture markers,
uses ordinary full view32 workload and original/off,parallel/off,parallel/on.
Two fixture methods plus prior six and all runtime/build evidence are UNRUN.
General custom/native feature hook safety,hostile-client seed/confidentiality,
final gameplay state and beta-level speed/stability remain unresolved.

## AH experimental feature scheduling core (alpha.8-dev.2/protocol12; enabled runtime unrun)

The original FEATURES operation now has an explicit off/serial/parallel wrapper.
Enabled mode replaces only the original worldgen consecutive message scheduler.
Before an original message,space for stock maximum9 feature jobs is required;
capacity exhaustion pauses the message lane via a completion wake,not a thread
wait. Existing generation messages remain FIFO; no extra world task or ticket.
The owned body queue caps128 jobs/one or two workers. Exact Overworld noise/
stock step geometry can use whole direct-read radius8 footprints; all conflicts
with active or earlier queued jobs retain FIFO. Constructor admission is exact
Overworld NoiseBasedChunkGenerator only; other dimensions/generators keep their
original scheduling. Region StructureManager resolves
every shared start through region.getChunk(...,STRUCTURE_STARTS),so a shared
start holder is included in both footprints. Other contexts serialize through
the same queue when step geometry differs. General mod/native hooks remain unproved.

Original body and stage future retain authority/dependencies; no copied feature
math. Hold ownership through asynchronous completion and drain accepted work
on close,including canceled observers. New decoration snapshot is pre-SPAWN,
after original neighboring FEATURES/LIGHT dependencies,not final saved-world
state. New optional ServerStopped diagnostics read saved FULL Overworld chunks'
entire structures tags,including shared piece flags,through original RegionFile/
NbtIo and16MiB NBT quota. All three hooks are untested. Post-load effects and
general readiness still need appropriate verification. Core/six affected methods
and sequential harness are written; every882 required coordinate is compared
for noise/final decoration/saved structure tags. Controlled view32 performance
separates scheduler-only and additional client assistance. First dev.1 six
methods/three builds passed; original/off decoration completed but saved-path
diagnostic failed. Dev.2 uses DimensionType.getStorageFolder(OVERWORLD,root)
then region,not root/region. Primary26.2 DimensionType114 and target26.3 at113
both resolve dimensions/minecraft/overworld; LevelStorageSource509 delegates
to the same API. Enabled runtime/saved-structure parity/performance remain unrun.
No speed/beta claim.

Primary26.2 reference rechecked: ChunkMap190 creates the consecutive worldgen
executor,ChunkStatusTasks.generateFeatures126 is synchronous (includes its
older heightmap priming). Target26.3 original bodies remain untouched rather
than copying26.2 behavior. Lifecycle source verification: Fabric lifecycle
4.1.9 MinecraftServerMixin72/74 invokes SERVER_STOPPED at stopServer TAIL;
Forge MinecraftServer796 and NeoForge793 call handleServerStopped after
stopServer in finally. Those paths can also run after a shutdown failure,
so the fixture must separately prove clean exit and saved completion/coverage.

## Pre-AH hypothesis: serial FEATURES dispatcher (2026-10-05; originally unimplemented)

Generated26.3 Fabric/Forge/NeoForge ChunkMap.java189/192 create one
ConsecutiveExecutor(executor,"worldgen") and use it for ChunkTaskDispatcher.
The dispatcher's scheduleForExecution88-92 runs each message through that
executor; it polls again after the message group completes. Original
ChunkStatusTasks.generateFeatures(Fabric133/Forge+Neo144) synchronously calls
applyBiomeDecoration and Blender.generateBorderTicks before returning a
completed future. Thus this synchronous work occupies the consecutive worldgen
message stream; offloaded terrain alone does not remove it.

FEATURES has STRUCTURE_STARTS requirement radius8,TERRAIN radius1 and block
write radius1 in ChunkPyramid. WorldGenRegion exposes cached neighbors and
checks its write radius. Radius1 alone does not prove independent execution:
reads and shared StructureStart/piece mutation must also be accounted for.
Retained AG feature samples23.44% are inclusive CPU samples,not serialized
wall time or a promised speedup. Next experiment is bounded asynchronous
original FEATURES,then concurrency only for proven disjoint access/state.
Preserve stage completion and order for conflicts; never run uncoordinated
local fallback beside an active conflicting worker. FULL-state parity is
required; existing noise-digest parity cannot validate decoration changes.
See FEATURE_PIPELINE_EXPERIMENT.md. No changed scheduler or runtime test yet.

## AG per-chunk shaping completed (dev.16/protocol12; not beta)

Actual ordered server sampler inputs now reach primary/peer/private computation
and final preflight/cache keys. Fabric1,813/Forge1,971/NeoForge2,002 shared noise
digests matched,with actual nonempty shaping applications96/15/13 respectively.
Structures/features still execute on the server. Physical vanilla-first view32
paired FULL-2.24%/receipt-1.74%/CPU-20.53%,all three improved,tick p95+0.32%.
This is modest acceleration,useful CPU distribution,not beta. Retained JFR shows
features23.44%,original BIOMES6.53%,private full audits4.93%,complete apply5.64%,
local terrain workers28.29% inclusive/overlapping samples,not durations. Next
work should address remaining original computation/critical dependencies;
these shares do not prove a particular offload or timing change will help.
Native view4/base wait1s is functional evidence only. Following unrun plans are
historical; exact current evidence is in TEST_RESULTS_LATEST.

## AG per-chunk structural shaping implementation-time findings

AF removed much verification CPU but retained local terrain work. AG dev.16/
protocol12 captures actual canonical Beardifier inputs,not structure generation
itself. Request/key/peer assignment and cache reconstruction carry immutable
ordered pieces/junctionXYZ/affected box; each body is bounded4,965 bytes,64
pieces/256 junctions. The original private NoiseChunk receives reconstructed
original Beardifier. Actual server shaping must still match at final preflight.
Base owner/epoch/context audit cohort excludes shape while cache keys include
shape. Thus variants do not force two full audits per chunk or share cached
outputs. Incompatible early EMPTY assumptions are canceled/reclaimed when
actual shaping arrives. Unsupported bounds/classes and intermediate kinds keep
local fallback. Features/structure placement remain original server operations.
No new worker/executor/world task/ticket,audit reduction or provisional drawing.
Remaining affected tests/harness review must finish before one sequential batch.
ALL AG tests/builds/runtime/performance are UNRUN; no AG speed/beta claim.

AF dev.15/protocol11 completed5 affected methods/three builds/1,824 matching
digests with actual peer use596/620. Physical assisted-first FULL-4.27%/
receipt-3.71%/CPU-17.10% all three improved,tick p95+6.18% all higher. No beta.
Retained JFR private full audits4.11%,features22.44%,local terrain workers33.13%
inclusive samples (overlapping,not durations). Next investigate the still-local
nonempty-Beardifier terrain; generated26.3 public Beardifier(List<Rigid>,
List<JigsawJunction>,BoundingBox) consumes ordered rigid boxes/terrain adjustment/
ground delta,source junctionXYZ and exact affected box. Capture the actual
server-produced sampler, not a reimplementation of structure traversal;
NeoForge's PieceBeardifierModifier changes traversal. NOT implemented yet.
Application must bind the same per-chunk shape without turning every shape into
a new first-two audit cohort; base owner/context audits remain stable.
Native complete/peer and opposite-order AF are unrun. Older unrun sections
are historical implementation checkpoints; current truth is TEST_RESULTS_LATEST.

## AF verification on another client (dev.15/protocol11; unrun)

AE eliminated constant validator queue waits but did not improve latency
reliably. AF assigns a second complete computation to a distinct current trusted
owner for the same already-demanded chunk. Original private biome/fill/surface/
carver invokers and EMPTY-Beardifier eligibility are unchanged; no Minecraft
symbol/threading target changes. The server compares ALL blocks, WG heights,
ordered duplicate fluid offsets and the complete biome digest without blocking.
Both owners require two server-full successful audits of the base context.
Default verification stays server/private1/8. Explicit peer mode uses private
1/64 when a trusted peer has capacity, plus whole peer equality for all other
such work. Failed peer admission forces a full server audit; no peer retains
normal1/8. A failed pair falls back locally; mismatch revokes both owners.
Process-local approval carries both owner/reload epochs through cache and final
pre-write checks, never through wire. Peer application is credited exactly once.
Global64/owner32 selected fixture windows and existing preparation limits also
bound secondary work; no additional world task/ticket or executor is created.
Additional client computation/traffic may outweigh saved server recomputation;
measure equal work/coordinates with one warmup and three paired32-view repeats.
Five affected methods/three builds/Fabric parity/performance remain unrun.


AE completed4 affected methods/three builds/1,803 matching digests, but same-
region view32 FULL+1.43%/receipt+0.92% only1/3 faster despite CPU-12.99% all
three lower. Private independent full audits still13.81% inclusive JFR samples.
No beta or causal speedup claim. Earlier unrun sections are historical records.

## AE constant preparation bypass (dev.14/protocol11; unverified)

Diagnostic AD correctness shows accepted unaudited replies waiting median23ms/
p95 206ms behind private full audits, although their preparation has no terrain
CPU work. AE immediately creates their existing constant Prepared validator,
using BoundedRemotePreparation.Ticket.startPrepared. Shared started guard permits
exactly one queued or immediate path. Preparation exits immediately, but ticket
capacity persists through remote wait/comparison; cancellation releases once,
late results cannot compare or release a replacement. Heavy full audits and all
old work kinds retain the owned validation executor. Existing decoded bounds,
current token/owner/context checks and execution-time application still apply.
No audit-frequency reduction, worker increase or blocking network/server wait.
Four affected methods/three builds/fresh parity/view32 are unrun. AD completed
FULL-7.02%/receipt-6.45%/CPU-11.65% all three improved,tick p95+6.24%;not beta.

## AD wider private biome frontier (unverified)

AC completed paired FULL-6.65%/receipt-6.58%/CPU-10.40%,all three improved,
but only~13% private biome reads reused64-entry caches. AD dev.13/protocol11
raises the same private LRU to512. Cached canonical inputs remain BIOMES-only,
center sections copied, generator/state/geometry reset and owner/epoch/context
invalidation unchanged. Every actual server biome voxel is still scanned.
No new workers/jobs/tickets/audit-policy change. More retained private memory
is the tradeoff. Two affected cache methods/builds/parity/view32 are unrun.

## AC bounded private biome reuse and exact bulk digest (unverified)

AB consumed74-84% of complete results and reduced server CPU10.67%, but FULL
only7.30%. Recorded original private biome creation8.87% and window digest7.17%
inclusive sample shares motivate AC; shares overlap and are not CPU durations.
Original bulk float climate computation still creates private BIOMES chunks.
Each owned computer keeps at most64 canonical BIOMES-only chunks, never runs
terrain on those cached objects, and copies center sections using verified
LevelChunkSection.copy(). Generator/state identity or geometry changes clear
the cache; canceled computation cannot expose a partially mutated center to
the next task. Client computers remain per-worker/per-context. At most64 server
audit computers belong to owner/epoch/dimension/fingerprint keys; only its
existing validation executor computes, lifecycle invalidation revokes entries.
Full audit selection/comparison is unchanged and independent of client data.

Digestv2 hashes names of the sorted complete actual palette union once, then a
bounded uint16 code for every9*16*(height/4) voxel in the existing z/x/qz/qx/y
order. Codes are bound to names, not registry numeric IDs. Position/geometry,
unused palette entries and every voxel are retained. The actual server biome
window is still scanned on every application; no live-world biome hash cache.
Complete contextv2 and protocol11 reject old semantics. All AC gates are unrun.

## Complete terrain core in development (2026-10-04)

Z completed with two of three paired speed/CPU improvements; see exact evidence
in TEST_RESULTS_LATEST. PrivateTerrainComputer now constructs only private
ProtoChunks and calls original private biome/fill/surface/carver methods through
registered invokers. AA source now connects separate complete-mode requests,
private client computation, variable compact transport, independent audits and
execution-time server application. AA Fabric parity and physical view32 passed;
FULL-8.21%/receipt-8.64% all three faster, CPU+3.91% all three higher. AB dev.11
passed its separate physical batch: FULL-7.30%/receipt-6.51%/CPU-10.67% all
three improved, complete consumption74-84%; tick p95+4.48%. No beta, native
complete runtime or opposite-order confirmation.

Primary26.3 ChunkStatusTasks collects possible surface biomes from all palettes
in3x3 already-generated BIOMES chunks. WorldGenRegion uses LevelReader's default
getNoiseBiome: prefer existing BIOMES chunk, otherwise uncached resolver.
Consequently a point-only climate resolver is insufficient for surface parity:
MultiNoiseBiomeSource.createResolverForChunk samples six bulk float buffers.
The new prototype computes all nine biome chunks with original doCreateBiomes,
uses their clamped quart samples for the zoomed BiomeManager and collects the
same union. The32-byte TerrainBiomeWindow digest binds all nine vertical quart
inputs; eventual application must compare it to authoritative existing chunks.
Carvers retain original uncached source and original seed/index ordering, with
null WorldGenRegion only on private chunks (avoiding real cached neighbor data).

Original ProtoChunk before TERRAIN has persisted statusBIOMES and WG heightmaps;
surface/carvers update those maps via setBlockState. Postprocessing is ordered
per-section ShortList, can contain duplicates and entries that are no longer
fluid in the final snapshot. New immutable CompleteTerrainData retains exact
ordered lists and WG relative heights, checks a fixed server-owned50-state
palette and all counts before allocation. A conservative total4*volume offset
cap is a refusal/fallback limit, not a claim that vanilla never exceeds it.
No client-defined palette, block entity or arbitrary registry ID is accepted.
Protocol10 encodings4/5 now transport its variable body without fixed padding.
Initial owner/context work is limited to two independent full audits until
both succeed; subsequent jobs have private1/8 whole-chunk audits. Pending tokens
are bounded by global in-flight capacity, contexts64, and invalidated on owner/
epoch/reload cleanup. Audit preparation overlaps client calculation and never
waits on network/server threads. AA forced complete mode to consume only ready
output. AB permits explicit overlap mode to use existing asynchronous bounded
awaitDemand (100ms base, adaptive200ms ceiling in this profile), then original
executor application or local fallback. Ready profile remains available. No
thread join or blocking wait is added. Application does two bounded passes:
complete preflight/height consistency, then section writes with original locks.
Biome/material/carver registries/source and block tags extend the context hash.
NoiseStageDigest format2 retains ordered fluid offsets, rather than sorting,
so the independent original-vanilla pair compares ordering as well as blocks,
WG heightmaps and duplicate count. Historical format1 evidence remains separate.

## Z: avoid ordering candidates while admission is full (2026-10-04)

Y completed with exact X code and opposite order: FULL-6.86%,receipt-7.08% all
three faster, CPU+6.31% all three higher. X's CPU reduction did not reproduce.
X JFR shows dispatchCandidateBatch2.94% and candidate queue2.49% inclusive;
the dispatcher ordered up to1024 observations even when every owner was full.
Z alpha.7-dev.9 returns before ordering/request-batch allocation if both metadata
queues are empty, global/preparation capacity is full or no current demanded
owner has capacity under its adaptive limit. ownerHasCapacity reads accepted
worker state/quarantine/synchronous-wait suspension without acquiring a lease.
These hints do not admit work: trySubmit retains all original sender/owner/global/
identity/deadline checks. Concurrent capacity change may simply defer until a
completion callback or the next existing tick; no sleeps/new tasks/tickets.
Original request dispatcher still refreshes authoritative player demand first,
and original expiry/owner/context cleanup remains. capacity_skips is diagnostic
only. Protocol9, sampled validation, seed gates, native senders and Mixins unchanged.
Three affected tests/builds, physical parity and view32 comparison pending.

## X: register actual queued terrain ahead of observation hints (2026-10-04)

Ready-only work previously offered a generation candidate then entered vanilla's
terrain executor. The deferred dispatcher could lag behind that runnable, while
the readiness probe classified its unregistered work LOCAL. X alpha.7-dev.8
captures only the already passed actual EligibleContext's level/generator/
settings/noise and complete owner/epoch/fingerprint/work-kind key. A separate
QueuedTerrainAdmission holds at most max_in_flight snapshots, rejects overflow,
never extends duplicate deadlines and orders owners round-robin. This metadata
contains no new tickets, task creation, chunk writes or permission to apply.

The existing coalesced server dispatcher drains these entries before observation
candidates, in the same coordinator request batches. It rechecks current owner
epoch/quarantine and selected generation demand, expiration and whether original
terrain already started. Shared submitPreparedAhead retains cache/global/owner/
preparation bounds and server-secret verification. The actual snapshot avoids
another live ready-chunk lookup, prediction eligibility evaluation and key build.
Registration/packet sending still run on the server; worker/network threads never
wait. A queued entry is PENDING before registration; READY remains validated cache
only. Eight bypasses force oldest terrain; all-pending queues compute locally
immediately. Original execution removes the entry before cache claim/local work;
completion, owner invalidation and reload clear retained snapshots. The entry
identity check prevents an old dispatcher snapshot deleting a replacement.
Protocol9/default gates/validation policy and all Mixin targets are unchanged.
Focused units/builds/Fabric parity/view32 performance pending one batch.
X gate140104-921 now passed5 focused methods/three builds and1,813 matching
Fabric digests. The new lane sent485 jobs, fully applied426; both owners used
full decisions. View32 csb140421-423 remains running; no X speed claim yet.
The completed X pair is now FULL-13.93%,receipt-14.04%,CPU-2.80% (median paired
ratios), all three improved, tick p95+3.66%. Full cache completions~40-50%; early
cache.hit alone omits queued-ready uses. Actual-stage applications1756/1096/1547
per measured repeat. See exact logs/offline analysis in TEST_RESULTS_LATEST.
The prior pending sentences retain checkpoint chronology. Different vanilla
baselines in separate W/X runs prevent direct incremental-causality attribution.
Native X correctness running; condition-order confirmation precedes beta judgment.
Native X142525-576 now completed fresh Forge/NeoForge parity,1,987/1,971 matching
shared digests,32/145 in-workload full applications and8/28 through the new lane.
No native performance claim. Y uses exact X JAR/source/settings, vanilla-first,
reusing original five methods/builds/parity after matching all identities.

W exact V deep32/64 assisted-first comparison completed: same-region FULL-5.29%
and receipt-5.47% all three, CPU+5.21% all three. Cache use~35-39%; merely enlarging
the pipeline has not produced a large gain or CPU reduction. Full evidence in
TEST_RESULTS_LATEST; no beta claim or direct randomized V/W attribution.

## V: earlier actual dependencies and less metadata work (2026-10-04)

U exact T JAR with ready/lookahead0 completed: same-region FULL-13.84% median
paired ratio, two of three faster; receipt-13.48% all three; CPU-3.75% two lower.
Client cache completions~31-34% of10,658 terrain tasks/repeat. No beta claim.
Measured repeat1 JFR candidate queue accounts for2.10% of assisted execution
samples; manager5.04%, terrain fill23.78%, surface28.57%. Categories overlap.
V alpha.7-dev.7/protocol9 maintains owner counts instead of recounting every
saturated offer and caches immutable ordering until candidate mutation, changed
owner demand/lookahead or first expiry. Admission and final claim rechecks remain.

Generated26.3 ChunkGenerationTask.create already acquires a StaticCache2D of
holders for the worst EMPTY radius; getRadiusForLayer(TERRAIN,true) reads
GENERATION_PYRAMID.getStepTo(targetStatus).getAccumulatedRadiusOf(TERRAIN).
V visits exactly that existing subset at the same ChunkMap RETURN observation.
TERRAIN targets visit center only; FULL targets visit radius2 (FEATURES adds1,
LIGHT adds1). Pre-TERRAIN targets and cancelled tasks are ignored; every holder
must have unknown/pre-TERRAIN persisted status and current owner generation
demand. The larger EMPTY/structure radius is never offered. No acquire, load,
ticket, wait, scheduled layer, dependency or world write is added. Existing data
may be discovered later; actual-stage eligibility discards speculative output.
task_dependency origins and dependency_hints identify the new route. Fabric,
Forge and NeoForge generated sources have identical fields/radius/cache reads.
Six affected methods/builds, actual dependency dispatch/parity and view32
ready/lookahead0 performance are pending, after all implementation completes.
V gate124404-025 now passed6 methods, three builds and1,802 matching digests,
with510/407 actual decision applications and dependency-origin dispatch.
csb124721-766 COMPLETE: same-region FULL-5.70%/receipt-6.69% all three,
CPU+4.94% all three, cache use~31-34%. Existing repeat1 JFR candidate queue1.25%
assisted (U2.10% in a separate run), manager4.27%, terrain23.16%, surface29.25%.
Reduced metadata cost has not reduced total CPU; no beta basis. Native targeted
decision/parity batch running after the physical batch; product source fixed.
Native gate132009-383 now completed Forge1,971/NeoForge1,954 matching digests,
304/28 full in-workload applications, both-owner use and dependency dispatch.
Forge successful runtime reused; initial failed fixture gates remain recorded.
W keeps the exact V code and increases only bounded pipeline windows16/32 to
32/64 (owner/global; clients32, still2 compute threads each). Existing total
hard cap64/per-client64, deadline/owner/validation8/cache128/fallback gates stay.
Physical performance order is reversed to assisted-first; within-run pairs
remain matching, not a randomized V/W comparison. Fresh parity/performance
pending; original six tests/builds/native evidence reused without repeat.

## T: use existing task requests before disk and dependency stages (2026-10-04)

Alpha.7-dev.6/protocol9 observes ChunkMap.scheduleGenerationTask RETURN, after
Minecraft creates/claims its own task but before runGenerationTasks dispatches
its layers. A TERRAIN-or-later center with null/pre-TERRAIN persisted status is
an earlier candidate than scheduleChunkLoad completion or STRUCTURE_STARTS.
Only the actual center is offered, inside current owner generation bounds;
no guessed neighbors, additional tasks or world tickets. Existing load/stage
hints remain, capacity/fairness/expiry and dispatch reservations remain. Dedup
retains first observation/time; job.sent includes hint and candidate_age_ms.
Disk may reveal existing/old terrain or later structures/blending may exclude
the candidate: original actual-stage eligibility and execution-time authority
checks still discard it. No speculative output may overwrite authoritative
existing world state. Four prefetch methods, three builds and1,802 matching
terrain digests passed, actual task-hint dispatch verified. View32 same-repeat
FULL-6.79%/receipt-7.26% in all three; CPU paired median+3.83%, two higher.
Client cache coverage~22.5%, no failures/timeouts. No beta basis.
U reuses the exact T JAR and changes only existing lookahead32->0: dispatch
near queued work first now that S can defer pending work without response waits.
U completed two-owner parity and full view32 comparison; original T tests/builds
were reused with matching source/JAR hashes, not represented as fresh checks.

## S: compute independent work while clients compute assigned work (2026-10-04)

Alpha.7-dev.5/protocol9 cooperative mode keeps the original whole buildTerrain
Runnable, dependency fences and section locks, but selects its bounded queued
work by availability: READY, LOCAL, PENDING. Cached readiness/prospective job
presence are hints only; the original execution-time claim still verifies owner,
epoch/context/deadline. Per-chunk opportunity peek never consumes it. No-cache
expiry scan of all entries on each hint. Oldest work may be bypassed at most8
times; all-pending queues compute immediately, never park on a remote future.
The same owned ForkJoinPool runs at most2 drainers, with original admission
semaphore covering active+queued commands, permit release on failures and
vanilla fallback when full/stopped. Lifecycle lock fences enqueue/drainer submit
against shutdown; each state owns its queue. Cooperative auto queue increases
4->16 per worker, within existing max16; LOCAL explicit mode retains FIFO/defaults.
Both measured conditions use these settings. No extra world tickets or mutation
authority. S passed3 focused methods, three builds and1,792 matching terrain
digests. Same-repeat view32 FULL-4.56%, receipt-5.38%, all three faster; CPU
all three higher (paired median+3.28%). Roughly22% of terrain tasks use cached
client work. This is limited descriptive speedup, not a beta basis.

## R fill and storage hypothesis (2026-10-04)

Alpha.7-dev.4/protocol9 retains private validated code bytes from computation to
server application; the decoder no longer expands98,304 codes to floats. Result
construction checks domains once and clones arrays; validation/application may
skip only the repeated domain scan, never the independent secret samples.
RemoteDensityField derives the highest non-AIR outcome per column from code1/2,
which vanilla doFill never writes or postprocesses. The fill loop starts there
and skips AIR before section lookup. Both WG heightmaps cache firstAvailable-2
per column: source Heightmap.update immediately returns below/equal that bound;
refresh after successful updates. Existing state, descending traversal, section
count maintenance and scheduled nonempty-fluid positions are preserved. No new
Mixin or dependency/threading target. Runtime/build/performance pending.
The decision_samples counter denotes complete assigned-prefix coverage; skipped
AIR outcomes are included, not counted as literal per-block accessor calls.

## N measured; O removes integration overhead (2026-10-03)

N alpha.7-dev.2 Fabric683F21E69BEA4422DCF91AF0F2EFF1EF74D7C66A5392566463DB6F872A02B83B
gate block-density-gate-20261003-214940-991 passed8 affected methods, three builds
and1,813 shared terrain digests, zero mismatch. Both owners used724/749 full
decision chunks. csb-20261003-215314-750 view32 completed: FULL97.685->104.002s
(+6.47%), receipt102.926->109.374s (+6.26%), CPU458.453->452.297s (-1.34%).
Only one of three FULL repeats improved. Payload6–7KB, RTT43–45ms, validation
1.37–1.46ms, decode0.84–0.90ms; zero generation failures/job timeouts.
First measured JFR window: terrain fill32.14% off/15.70% on; aquifers7.19/2.60%;
remote management0.34/9.58%; decode/validation threads3.15/3.13% on. N's per-block
aquifer operation wrapper5.87% inclusive, sampleVolume hook4.95%. Overlapping
sample categories are neither CPU durations nor end-to-end savings.

O alpha.7-dev.3/protocol9 hypothesis: avoid result integration erasing computation
savings. Use one chunk-level context/geometry check then the source-verified
server fill loop; no volatile field lookup/mixin dispatch for each block and no
98,304-code float buffer. Byte prefix plus769 float suffix reduces raw expansion
396,292->101,380 bytes. Decode/results use immutable floats; application stores
98,304 code bytes plus769 floats. Validation amount/secret choice unchanged.
All world writes, heightmaps, fluid updates, surface/carvers and later stages
remain on their original server tasks. O gate block-density-gate-20261003-223904-155
passed13 units,2 Forge fragment units, three builds and1,813 shared terrain
digests, no mismatch. csb-20261003-224238-620 FULL96.771->100.192s (+3.54%),
receipt101.971->105.384s (+3.35%), CPU459.594->438.953s (-4.49%). No acceleration.
Next experiment uses unchanged O code with ready-at-executor-start timing:
server work enters its executor immediately, captures a validated ready field
only when the queued supplier starts, and falls back locally otherwise. This
existing route differs from awaiting remote completion before enqueue. It was
previously slower for the grid representation; O's smaller integration costs
require a fresh comparison. Original unit/build evidence retains its own hash.

## Candidate M result and N next experiment (2026-10-03)

M alpha.7-dev.1 Fabric A76EF3B02EF1F902983A03DDD364B8388759F0154DDC3415606F14CC70FE7CF4:
block-density-gate-20261003-210629-271 COMPLETE;8 affected methods pass,
three builds,1,814 shared terrain digests/zero mismatch, two owners consume
full density657/685. csb-20261003-211013-745 COMPLETE but view32 slower:
FULL95.455 ->118.414s (+24.05%), receipt100.308 ->124.726s (+24.34%),
CPU447.547 ->507.031s (+13.29%). Client compute3.54–3.55ms; verification
3.23–3.26ms, encoded54–58KB, RTT69.7–77.9ms, decode1.03–1.10ms. Larger
transfer and near-client-sized verification erase savings. M stays opt-in control.

N alpha.7-dev.2 transfers seven aquifer decision classes per position and the
existing surface suffix. User authorized changing distributed work; server
allows it only with additional operator choice. Only doFill interprets these
classes, server writes and final world decisions remain; arbitrary block IDs
are not accepted. Client reproduces the private aquifer and density sampler,
not live client world data. Carvers' density0 queries remain local. Limited code
domain improves compressibility while removing fill density plus aquifer work.

Validation keeps1,024 checks but moves them from128-value column prefixes to
eight actual4x8x4 cells. Verified fillCell starts repeated additions at y0=0
for each aligned cell. Independent aquifer checks recompute authoritative
surface prepass; suffix checks remain separate. Actual measured gains/CPU/payload
and exact terrain parity are pending one affected gate. No beta claim yet.

## Natural slower server baseline and candidate M (2026-10-03)

Alpha.6 Fabric SHA2E98CAA38F6E7FA020B97BC2093F4904C767BA0E50A00D93CF2A5C47355A0D3D
on the new i7-7700K server (all8 logical processors, no artificial CPU limit)
and two clients on i7-12700K completed remote-overlap-gate-20261003-202231-068.
1,813 shared terrain digests matched; both owners actually used wait plus grid.
Instrumented view32 pair csb-20261003-202550-676 had median FULL99.121s off,
107.260s on (+8.21%); median CPU446.266s off,447.656s on (+0.31%). No speedup.
First-measured-window computational JFR sampling (categories overlap, not CPU
duration): terrain fill31.60% off/22.08% on; density26.27%/15.65%; surface
27.43%/30.29%; remote management0.39%/3.96%; validation0.17% on. Positive
noise reduction alone did not shorten completion. RTT about46–49ms versus
client grid computation2.55–2.59ms; tiny registration/validation do not explain
the entire slowdown. No causal comparison to the old artificially limited PC.

Candidate M transfers full block-fill density plus the two surface fields.
Client uses a private cached sampler context and pool; positive density values
become1.0f only for doFill/Aquifer's verified positive branch, reducing payload
entropy. Server doFill copies the exact assigned full volume and performs all
aquifer/block/heightmap/fluid work. Other final-density queries remain canonical
vanilla samplers. The existing asynchronous bounded demand continuation and
owner-based prefetch dispatch overlap independent chunks with client work.
Density validation keeps128-value groups and adds independent surface groups;
no blanket validation reduction. Goal: remove remaining fill DAG/interpolation
cost without extending waits. Communication/compression may erase the gain;
the affected units/builds/two-owner correctness/view32 pair will decide. No
candidate performance/correctness or beta-readiness claim yet.

## Candidate L: yield a pending chunk while independent work continues

K's exact-JAR same-backend view32 pair csb-20261003-085104-175 completed:
FULL284.325 ->308.269s (+8.42%), receipt302.373 ->324.980s (+7.48%), CPU
598.141 ->647.047s (+8.18%), all three completion/receipt repeats slower.
Actual grids2733/2461/2732, zero late stores across43,114 completed positions.
Distance10's small gain did not carry into distance32.

No MOD/Mixin change for L. RemoteWorldgenManager.generate already checks
cached output first; with ready_surface_only=false a pending prediction goes
through awaitDemand(...).handle(...).thenCompose(...), and only a successful
bounded result installs the density field before scheduling local terrain.
Otherwise the original local continuation runs. AdaptiveDemandWait schedules
a deadline; it does not join/get or block a generation/server/network thread.
The server can process independent chunks while the owner computes the grid.
Fixture profile overlap selects this existing path explicitly, base100ms and
max200ms, keeping protocol6, owner16/global32/client16 and cooperative backend.
This changes the time at which TERRAIN's future completes, not its dependency
order, world authority or tickets. All harness changes precede the focused
correctness/performance batch. Completed remote-overlap-gate-20261003-094940-125:
1,813 matching shared chunks and actual bounded wait plus grid consumption for
both owners. Matching view10 FULL -6.66%, receipt -7.20%, CPU -9.65%; all three
FULL/CPU repeats improved, only two receipt repeats. Demand wait fell back
27/13/30 times, distinct from zero generation failures/job timeout counters.
Actual grids1480/1282/1375; zero late stores across7,145 completed positions.
The exact unchanged JAR/profile view32 pair csb-20261003-100930-620 completed:
FULL298.622 ->293.005s (-1.88%), receipt314.194 ->309.659s (-1.44%), CPU
624.859 ->583.500s (-6.62%), tick p95 +3.64%. FULL/receipt improved two of
three repeats, CPU all three. Actual grids9541/8908/9064, bounded wait
fallbacks158/225/173, zero late stores across43,084 completed positions.
Each repeat completed10,658 terrain tasks and3,461 receipts per owner;
JAR/source/settings/coordinates match. No extra build/unit/correctness tests.
The modest fixed-order result does not establish stable/general acceleration.
Density intermediates were consumed widely, but remaining server terrain,
surface/block conversion and later stages still limit completion; a waited
chunk can also hold its dependent neighborhood. Their individual costs in
this view32 run were not profiled. Defaults remain unchanged.

Generated26.3 scheduling was rechecked: ChunkMap.runGenerationTask submits a
short dispatcher message, calls task.runUntilWait and registers future.thenRun
to resume. ChunkTaskDispatcher.scheduleForExecution completes its message
future after message.run returns, then polls other tasks. ChunkGenerationTask
waitForScheduledLayer uses getNow and returns an incomplete layer future.
Thus the same task/dependent layer waits, while independent tasks can advance;
this does not guarantee that a critical neighborhood has independent ready work.

## Candidate K: supply more work across measured round-trip latency

Recovery gate remote-window-gate-20261003-083305-914 is COMPLETE: fresh
Fabric correctness1,803 matching shared chunks, both windows16 and clean
fixture disconnects. Matching cooperative view10 csb-20261003-083838-402:
FULL40.544 ->39.341s (-2.97%); receipt46.534 ->45.122s (-3.03%);
CPU102.656 ->96.938s (-5.57%). Two of three FULL/receipt repeats improved.
Actual grids778/667/729 from894/946/834 sent; raw cache hits are different.
This is a small descriptive gain under an explicit wide profile, not a
default/general improvement claim. The same exact JAR's view32 pair completed
with matching cooperative backend and the same window profile on both sides.

First remote-window-gate-20261003-034557-843: five tests/three builds passed,
normal correctness runtime passed, assisted runtime recorded both owners'
applied output but shutdown failed; comparison/performance NOT_RUN. Exact
Fabric dev.12 SHA97187A759E3AE7D2DA74E00BB50AF3EC70FD7AAF15248D7AAE8DEFEB5CC1672D.
Read-only stop diagnostic: generation tasks0, only one owner disconnect, tickets
still present. Generated PlayerList.removeAll's mutable indexed loop plus
synchronous onDisconnect removal can skip an owner. Fixture shutdown now
observes each owned client disconnect individually after measurements. This
does not alter the generation method or performance window. Runtime recovery
must use fresh matching source/harness cases, exact unchanged JAR; unit/build
reuse retains the original evidence identity.

The old owner4/global8 window and approximately 2.5ms client computation versus
27–29ms result RTT can leave helper compute idle. Dev.12 exposes bounded
owner_window and client.job_window overrides, retains normal defaults, and
tests owner16/global32/client16. Refills may queue up to the configured owner
window instead of two validation entries; original total reservations,
adaptive growth/backoff, cancellation and lifecycle fences still apply.
No stage reorder, extra ticket, new Mixin or network wait. Initial view10 data
show a small descriptive gain; view32 was slower as recorded above. Protocol6 stays
unchanged. Lookahead default0 restores
nearest-first after dev.11 failed to improve either CPU2 or CPU1 completion.

dev.11 csb-20261003-031726-969 is complete at actual logical/JVM1, cooperative
both modes. NOISE +3.63%, FULL +1.07%, receipt -0.23%, CPU -1.77%. NOISE and
FULL are separate metrics; the benchmark summary's region_ready_ms is NOISE.
Existing H JFR material-rule density only occupies about 2.5–2.8% inclusive
CPU samples, so a larger material offload is not prioritized from that record.

## Candidate J: later demand works correctly, no view10 speed gain

Completed gate generation-lookahead-gate-20261003-024234-087: two tests,
three builds and 1,813 matching shared Fabric chunks / zero mismatch. The
same-backend pair csb-20261003-024820-512 (actual logical/JVM2, view10) completed
all repeats: FULL 39,978.974 -> 41,151.292 ms (+2.93%); receipt 46,174.2811 ->
47,115.7074 (+2.04%); CPU 97,312.5 -> 100,578.125 (+3.36%). Cached grid use
444/347/388 from 661/605/543 sent jobs. More adoption did not offset costs.
The server's reference cached full density volume measured 2.5603ms in A's
local diagnostic; this is not a timing for the current remote server. Completed
measurement used one actual logical/JVM CPU to test a more constrained server,
unchanged dev.11 JAR and matching cooperative backend: FULL +1.07%, receipt
-0.23%. Fewer processors limit
concurrency; they do not simulate a particular older CPU's instructions/clock.

Dev.10's complete same-backend view10 test still showed FULL +1.37%, receipt
+1.53%, CPU -0.90%, with mean job RTT median 29.42 ms. Actual cached grids
used 377/309/351 out of 610/559/495 requests; all 1,682 terrain tasks and both
owners' 385 receipts completed per repeat. Direct request admission works but
does not establish a speedup. Generated ChunkTaskPriorityQueue pops the lowest
queue level first and ChunkMap uses holder.getQueueLevel. Our distance ordering
approximates immediate demand, so a request for the same head can lose the
race even with a shorter reply. Candidate J prioritizes later observations
within each owner's bounded queue: rotate up to sixteen candidates, preserving
at least four candidates beyond the offset, then append the immediate head.
The full list remains fair between owners and no candidate is dropped by this
rotation. Actual local stage/task order stays vanilla-compatible. No extra
generation, ticket or server wait is introduced. Property
worldgen_assist.remote.prefetch_lookahead / WORLDGEN_ASSIST_REMOTE_PREFETCH_LOOKAHEAD
accepts 0..64; default16, control0. Queue/cache/job caps remain unchanged.

## Candidate I: remove a client frame turn (dev.10, Fabric verified)

The dev.9 same-backend view32 comparison is COMPLETE: cooperative/no-assistance
FULL 289,001.270 ms, receipt 304,766.7000 ms, versus assistance 301,262.651 /
318,581.2107 ms (+4.24%/+4.53%). Server parallelism accounts for the combined
gain. Matched-backend JFR cpu-profile-20261003-014354-350 recorded 8,861/8,975
execution samples. Inclusive density 24.51%/21.92%, assistance management
0.49%/1.25%, validation two assisted samples. Categories overlap; this is one
instrumented repeat, not elapsed CPU attribution. DensityVolume.indexOfBlock
callers are mainly authoritative material/ore rules, not remote grid copying.

Dev.10 captures accepted connection, dimension, private density session and
reply sender on the client main thread. Fully decoded Fabric requests go from
Connection to the existing bounded worker queue, without the render-thread
receiver turn. Queue saturation still returns BUSY; total/per-owner server
limits are unchanged. Worker admission, cancellation and context revocation
are serialized; no computation runs under the admission lock. A complete
four-job batch either uses this route or retains the original receiver route.
Respawn suspends old admission and cancels outstanding attempts before vanilla
schedules the transition. Main-thread handleRespawn TAIL publishes the new
context. Connection close/protocol change revoke only the captured connection.
Native requests retain the original route. This hypothesis improves result
lead time, not the amount of work represented by each returned grid.

Scenario controllers now capture live stdout independently of midnight log
rotation and retain original rolling logs. The two-check PS5 console gate and
the completed dev.9 JFR pair verified live reads and end-of-process persistence.

## Candidate H: bounded cooperative terrain workers (dev.9, view10 complete)

The dev.8 JFR pair `cpu-profile-20261002-213032-205` completed with the
unchanged dev.8 JAR. Deep computational analysis excludes NativeMethodSample
waits: 5,745 vanilla and 5,849 assisted measured-window ExecutionSamples.
About 84%/82% of those samples came from one Worker-Main thread. Inclusive
surface processing was ~30%/29%, block fill ~27%/26%, density samplers
~24%/21%; categories overlap and these are not absolute CPU durations.
Validation appeared in only two assisted samples. One diagnostic repeat
cannot establish a stable cost percentage or a speed improvement.

Generated Fabric 26.3 Util.maxAllowedExecutorThreads clamps processors-1
to at least one. The measured JVM with availableProcessors=2 therefore has
one ordinary background worker. The next explicit cooperative backend reuses
the existing bounded local terrain executor, automatically selects min(2,CPU)
workers (at least one), and permits four queued tasks per worker. Explicit
worker/queue overrides remain authoritative; default backend is still vanilla.
It submits independent vanilla buildTerrain suppliers while the normal
background executor can continue other stages. No chunk's stage dependencies
or server authority change, no duplicate execution, no wait on admission;
full/stopped executor falls back normally. Local backend lifecycle registration
and tick saturation sampling include cooperative mode.

The new gate compares vanilla backend without remote assistance against
cooperative backend with remote assistance. Any resulting gain belongs to
the combined scheduler/assistance candidate, not client offload alone. Two
focused tests cover policy bounds/overrides and concurrent independent density
scopes with worker reuse; three builds and the two-owner correctness pair
precede one matched view10 speed pair. Gate cooperative-terrain-gate-20261002-233308-926
passed both tests, three builds, 1,803 shared digests / zero mismatch and
both-owner grid use, with real local peak >=2. The exact dev.9 view10 pair
csb-20261002-233926-431 improved FULL/receipt medians 10.43%/10.76% across
three complete repeats, while CPU increased 19.68% and tick p95 51.46%.
Bounded admission returned 608 terrain tasks to the normal executor without
generation failure. Recovered same-JAR view32 comparison completed with matching
workload/settings/coordinates: FULL/receipt medians -9.26%/-9.15%, CPU +20.72%
and tick p95 29.8794 -> 48.6834 ms. Both owners received all 3,461 chunks per
repeat. It is a combined scheduling/assistance gain; cooperative/no-assistance
ablation completed and found assistance slower by 4.24%/4.53%. The original midnight-log failure and first recovery
wrapper failure remain INCOMPLETE, separate from valid runtime/comparison data.
Required validation timing is restored even in quiet traces; request counts
come from retained job.sent source=prefetch and unavailable quiet ingress
counts are null, not zero. Protocol remains 6.

## Candidate G: increase useful lead time (2026-10-02)

Fabric dev.8's focused gate proved early-load observations and both-owner grid
use with 1,803 shared digests / zero mismatch. The two view10 performance cases
completed, but quiet tracing removed the required validation timing, leaving
the original gate incomplete. Recorded FULL/receipt medians were +4.54%/+1.94%
and CPU +11.97%; this candidate does not support speedup. See TEST_RESULTS_LATEST
for exact hashes and artifacts. JFR CPU diagnosis with the unchanged JAR is
pending; do not infer that all remaining cost is network latency.

Candidate F's actual two-CPU distance-32 pair was slower: FULL +3.47%,
receipt +3.33%. About 3,000 jobs per repeat yielded only 372-436 cache uses.
G observes a completed EMPTY/sub-TERRAIN load before structure/biome work,
while skipping loaded completed terrain and obsolete world instances.
Balanced metadata capacity can replace a same-owner farther hint with a
closer one without reducing another owner's allocation. Existing structure
observations remain a fallback. This changes no generation tickets/order
and does not wait for a client.

Grid verification still chooses eight distinct secret values, but aquifer
surface points no longer trigger all 769 surface computations. Material
points keep their original 16x16 repeated-add float volume. A controlled
quiet trace flag removes routine ingress/decode/validation/duplicate logs,
while job sent/result/application, cache stores and warnings stay available.
Correctness and previous diagnostic gates retain detailed tracing. The new
candidate has no measured improvement yet.

## Shutdown investigation (2026-10-02)

The first candidate F batch failed clean assisted shutdown after correctness
generation. MinecraftServer.stopServer drains ChunkMap.hasWork with ticket
deactivation and source.tick before waitUntilNextTick. A thread stack alone
cannot identify which work flag remains. Local dev.7 schedules read-only
server-thread diagnostics after 15 seconds of shutdown to distinguish
unfinished generation/save dependencies, tickets and dispatcher work.
The batch failure is retained and no performance result is inferred from it.

## Candidate F: retire work before refilling (2026-10-02, Fabric verified)

Candidate D's complete assisted log recorded 996 of 1,541 cache saves after
the corresponding NOISE completion, and 299 saves at cache capacity. Those
results cannot help an already generated chunk. Candidate F marks the exact
owner/epoch/context key at actual execution, consumes only ready output,
cancels remaining attempts, and refills other observed work. Completion
clears pending work and cache atomically against cache-write callbacks.
Started-key metadata is bounded to 16,384 entries, expires after the job
timeout, never extends on reads, and clears on owner/world invalidation.
A nonblocking server-thread TERRAIN-holder query prevents new requests for
already generated chunks. No extra generation or tickets are introduced.
Grid validation checks eight secret single-point bulk queries instead of
128 values; input grid alignment avoids the final block interpolation's
repeated-add rounding dependency. Full bit tests cover every grid point.
This remains sampled verification for explicitly trusted raw-seed workers.
The dev.7 focused gate verified zero late cache saves, two-owner equality
and a small distance-10 FULL/receipt improvement (-2.30%/-2.00%). Full view
32 was slower (+3.47%/+3.33%); general speedup and a fix for the retained dev.6
intermittent shutdown failure are not established.

## Candidate E: offload interpolation inputs (2026-10-02, Fabric verified)

Generated 26.3 NoiseRouterData defines Overworld finalDensity as nonlinear
operations on one postProcess interpolator and four NOODLE interpolators,
plus Beardifier. Their outer cell sizes are all 4x8x4. The new bounded work
kind sends those five 5x49x5 input grids plus surface fields instead of
98,304 final-density floats. The server still executes InterpolatedFunction's
unchanged float repeated-add interpolation, min/squeeze/range selection,
aquifer/block assignment, carvers, material rules, features and lighting.
Only ready independently validated output can enter an eligible task;
there is no response wait. Original input samplers handle missing/outside
queries. Graph metadata uses weak identity keys to avoid hashing a deep
settings graph for every chunk; state templates are reused, not job-specific.
This is a hypothesis awaiting the focused batched validation, not a speed claim.

## Ready surface work in the generation queue (2026-10-02, candidate D pending)

Surface work no longer holds a TERRAIN continuation waiting for a client. An
eligible chunk carries one single-use opportunity for its generation supplier.
The supplier claims only cache data already independently validated at execution
time, checking owner epoch, fingerprint, kind, shape and settings/state before
installation. No ready result means immediate original sampling. Pending work
can finish into the existing bounded cache, but cannot replace running terrain.
No extra terrain ticket, polling loop or network wait is introduced. Each
opportunity is removed when the generation future finishes; the finally-restored
thread scope clears installed data after success/failure. Completion logs identify
actual queued consumption as application=queued_ready. DENSITY work keeps its
previous bounded wait and fallback path; ready_surface_only=false selects the
candidate C surface wait control. Remote policy/raw-seed gates still apply.

Client executor queues allow twice the computing-thread count, while hello
advertises twice the thread count including running tasks. This leaves bounded
slack for old tasks that sent responses before returning to the executor. The
server's existing global/owner reservations remain unchanged. A focused executor
test holds both old workers in this handoff, admits the advertised fresh window,
proves the next excess job is rejected and cancellation frees queued capacity.

## Candidate C resource utilization (2026-10-02, verification pending)

Player ownership for already-observed generation includes the square terrain
dependency radius derived from ChunkLevel's TERRAIN and ENTITY_TICKING ticket
levels (26.3: viewDistance+4). Delivery remains the original circular view.
Prefetch cleanup uses the same generation boundary. Observations still never
advance a Minecraft stage or create an extra ticket. Existing global/per-owner
quotas, source fingerprints, cancellation and local fallback remain in place.
Client hello advertises its existing running plus bounded queue slots (normally
two computing threads plus two waiting jobs); cancellation removes queued tasks
immediately. Computational thread count is unchanged. The experimental server
runner can pass -XX:ActiveProcessorCount alongside CPU affinity and requires
the server's startup diagnostic to report that actual availableProcessors count.
Historical affinity-only runs retain their original condition and evidence.

## Surface-field development candidate (2026-10-02, Fabric gate passed)

Generated 26.3 buildTerrain constructs and closes one NoiseChunk inside its
background supplier, then executes doFill, buildSurface and generateCarvers.
The new thread scope supplies two bounded surface density intermediates to that
chunk's caching sampler set before aquifer construction. Aquifer grid centers
span chunk +/-16 plus random offsets 0..9; its surface offsets extend -3..1
chunks in X and -1..1 in Z. Quart quantization yields the bounded 27x19 grid
at chunk minimum minus (64,32), four-block spacing. Constructor max-surface
sampling is an 11x11 subset. MaterialRuleContext lazily samples a 16x1x16
chunkSurfaceLevel volume. Its point and shifted sub-volume queries retain
vanilla sampling because interpolated float arithmetic can differ from the
original full volume. Nonmatching state/settings/geometry/functions fall back.
The field never substitutes final block mutations. Wire/raw data shrinks from
98,304 values to 769, with typed jobs/caches and protocol 5; runtime consumption
is recorded as work_kind and remote_samples on job.complete. Correctness and
speed are gated separately by Run-SurfaceDensityGate.ps1.

## Validation-cost candidate (2026-10-02, focused gate passed)

The unpublished alpha.6 candidate retains protocol 4 and the existing secret
random groups (128 values each), identity, owner, deadline and fallback gates.
Previously each selected column recomputed the entire height with internal
density caches disabled. Preparation now first determines each selected
column's required prefix, retains its original minimum Y for exact float
interpolation, and uses an invocation-private cached sampler and buffer pool.
The pool is returned in a finally block, including cancellation/failure.
Eight groups still check 1,024 exact float values. No worker data is used to
produce expected values or to choose their positions.

Hypothesis: eliminate repeated density-DAG work and unused vertical samples
to reduce authoritative preparation CPU and its queue. This does not move
surface, carvers, aquifers, features, lighting or final world state to clients.
The first focused gate compares exact full volumes in three vanilla noise
settings plus a 48-block geometry, then measures old uncached columns, the
candidate and vanilla's cached full volume descriptively. The installed
two-owner correctness pair precedes a matched full-distance performance pair;
all steps run sequentially after implementation. Speedup is not yet established.


## Distance-32 measurement boundary (2026-10-02)

The focused benchmark measures all 3,461 coordinates in the generated 26.3
`ChunkTrackingView.isWithinDistance(..., false)` region at distance 32 for each
of two owners. Neighbor delivery margin is outside this target. Server and
client distances are both 32; installed clients use CUSTOM graphics preset
because FANCY resets distance to 16. The batch waits for measured client receipt
before advancing to another fresh location. This changes measurement only;
the alpha.5 density-assistance pipeline is unchanged. See VALIDATION_MATRIX.md
for the bounded runtime pair and TEST_RESULTS_LATEST.md for completed evidence.

## Alpha.5 release scope

Alpha.5 packages the candidate pipeline below. Final JAR contents match saved
candidates except version metadata; runtime records retain their original JAR
identities. Latest Fabric Overworld correctness passed; latest native hooks
were built but not rerun. The NOISE-region improvement did not persist through
FULL completion or client receipt. See
`releases/v0.1.0-alpha.5+mc26.3-verification.md`.

## Result dispatch candidate (2026-09-29)

Client computation/encoding now sends on its worker through a captured
connection instead of queuing `client.execute`. A revocable reply session
serializes cancellation/connection replacement with packet submission. Client
world/dimension inspection and request admission still happen on the client
main thread; server identity/context checks remain authoritative.

Fabric fully decoded results enter a bounded decoder queue before vanilla's
main-thread packet dispatch. The network thread uses immutable connection/owner
attribution and offers work only; registry claiming, density decoding and
validation remain off the network event thread. Connection replacement,
disconnect and protocol changes revoke queued results. Ownership, deadlines,
context epochs, validation and local fallback are retained. Forge/NeoForge
use captured worker senders but retain their original server receive path.

A single observed-generation scheduling pass groups approvals by owner and
sends at most four jobs per optional batch packet; individual results return
immediately. No tick/batch-fill delay is introduced. Existing adaptive owner
limits (initial one, maximum four/advertised threads), global reservations,
fair candidate order and demand-slot reservation are unchanged. Refill is
requested at decoded-result completion as well as validation completion.
The dispatcher permits a small bounded server queue (watermark at most two)
instead of requiring completely empty decoder/validation queues.

New logs separate `job.registered.registration_ms`,
`job.request_dispatch.request_queue_ms`, `job.result_ingress.ingress_queue_ms`
and `claim_ms`. On Fabric, RTT ends at full payload availability on the network
thread, excluding the later decoder queue; on native loaders it still ends at
their main-thread receiver. `send_wait_ms path=worker_direct` measures local
worker submission/handoff, not actual wire completion. The former
`estimated_transfer_ms` becomes `unattributed_ms`: request elapsed time minus
client compute/encode, including unseparated queues and transport. Server decode
occurs after the RTT endpoint and is no longer incorrectly subtracted.
Cross-clock absolute timing and pure network latency are not established.

Focused gate `network-dispatch-gate-20260929-215751-919` passed six tests,
all affected builds and the installed Fabric two-owner correctness pair.
Both applied chunks and 1,802 shared NOISE digests matched. It exercised 276
accepted network receipts, zero main-route receipts and ten batches. The
clients' mean local send handoff was 0.0536/0.0560ms. Whole correctness logs
still show a mean 33.33ms decoder ingress queue; main-thread bypass does not
eliminate CPU/executor contention. These include warm-up and do not establish
whole generation speedup. See `TEST_RESULTS_LATEST.md` for hash and warnings.

The subsequent constrained-server performance pair used the same JAR, two
logical server CPUs and two clients (`csb-20260929-220931-467`). Three measured
repeats per mode showed server 9-by-9 NOISE completion at 11.26s vanilla versus
7.45s assisted, FULL completion at 14.58s versus 14.84s, and client receipt
of all 81 chunks at 17.44s versus 17.80s. Assisted measured repeats recorded
20 demand-wait fallbacks, which the separate paired-summary counters omit.
Throughput was 29.44 versus 29.56 tasks/s. This measures faster completion of
the server-side proxy while FULL and end-to-end receipt did not improve; the
small sample is descriptive. The changed Fabric RTT endpoint is not comparable
to the previous handler-entry endpoint. Full details are in
`TEST_RESULTS_LATEST.md`.

## Adaptive waiting and earlier dispatch (2026-09-29, focused gate complete)

Generated `MinecraftServer.wrapRunnable` and inherited
`BlockableEventLoop.schedule` allow an explicitly queued server task, including
from the server thread itself. Unlike `execute`, this does not run inline.
Generation observation and preparation/fingerprint completion request one
coalesced task per server/context to refill prefetch slots without waiting for
the next START_SERVER_TICK. Task execution still obeys vanilla `shouldRun`
and available server time; it cannot bypass a busy server thread. Reload and
server identity checks reject obsolete tasks. No additional chunk is loaded.

Actual TERRAIN demand now waits using the owner's observed validated
turnaround, elapsed prefetch time and a bounded decoded-response grace. Default
waiting is 100–200ms, including a single grace of at most 25ms. Learning is
cleared on owner/context changes. Slow estimated direct work is skipped only
while that owner already has active ahead work; otherwise bounded direct
admission remains available. A full candidate queue admits an underrepresented
owner by displacing a candidate of an owner with at least two more entries.
Prefetch can still use the owner's slots. Validation and all vanilla downstream
stages are unchanged. Completion checks the absolute ceiling even if the timer
executor runs late. Cached application now retains the original server-issued
request ID and immutable result, allowing the fixture to track early results
through actual application. The focused gate is the wait-policy JUnit class,
one cache provenance test, the affected candidate-queue test and one two-owner
Overworld correctness pair; no new performance matrix.

The final focused gate passed seven affected tests and Fabric build. Installed
Overworld with two owners and two logical server CPUs confirmed successful
overlapping assistance, both required applied digests and 1,822 shared NOISE
digests equal to vanilla. Logs exercised wait budgets from 100 through 200ms.
Evidence: `test-artifacts/demand-wait-gate-20260929-200658-043/summary.json`.
This verifies the selected lifecycle/application changes. The matched
two-logical-CPU performance pair was slower with assistance; this gate does not
verify native-loader or custom-generator runtime. See `TEST_RESULTS_LATEST.md`.

## Pipelined 26.3 candidate (2026-09-29, selected gate complete)

Generated `ChunkPyramid.GENERATION_PYRAMID` orders STRUCTURE_STARTS,
STRUCTURE_REFERENCES, BIOMES, TERRAIN, FEATURES, INITIALIZE_LIGHT, LIGHT, SPAWN,
FULL. TERRAIN depends on BIOMES at radius 1 and structure starts at radius 8.
The HEAD observer on `ChunkStatusTasks.generateStructureStarts` records an
already scheduled new generation coordinate. Loading separately calls
`loadStructureStarts`. Only bounded coordinate/owner/epoch/deadline metadata
is retained; no observer requests additional generation.

```text
server-approved generation coordinate
  |-- vanilla structure references and biomes ----------------------|
  |-- client context reuse -> density -> encode -> return -> decode -|-|
  |-- server secret validation sample preparation -------------------|-compare
                                                                    |
                       actual-demand checks + both prerequisites ready
                                                                    |
                          vanilla block placement -> surface -> carvers
                                                                    |
                               features -> light -> spawn -> full
                                                                    |
                                       vanilla send queue -> client
```

Generated `NoiseBasedChunkGenerator.buildTerrain` calls `doFill`,
`buildSurface`, and `generateCarvers` in one async task. Surface and carvers
are part of the stage historically logged as NOISE on this branch. Only
final-density `sampleVolume` is replaced. Dependent block work stays local.
Custom generator delegates keep direct demand; early scheduling is limited
to the exact vanilla noise generator until actual eligibility is known.

Generated `RandomState`/`DensityFunctionCompiler` confirm lazy sampler creation
and compiler locking. Clients reuse a state per worker/context with
`SamplerContext.EMPTY_UNCACHED`, never the mutable live chunk context.
Server validation uses a separate uncached context. It now prepares expected
values on one bounded worker before the response, then compares when both
inputs exist. Cancellation retains admission until real preparation exits.
Actual demand uses a default 100ms wait budget before the original continuation.

Generated `ChunkStatusTasks.full` converts on the main-thread executor.
The diagnostic wrapper observes its future completion. Generated
`PlayerChunkSender.sendNextChunks` subsequently enforces batch quota and
acknowledgement limits, so full completion and client receipt remain separate
measurements. The candidate gate measures both over the fixed 9x9 target;
neither is rendering completion. Historical timings below retain their
original artifacts and definitions.

The selected Fabric Overworld two-owner gate matched both applied chunks and
all 1,814 shared digests. Eight matched two-logical-CPU performance scenarios
completed. Prefetch improved continuous receipt versus the current-style
control, but did not beat vanilla; relocation regressed. Useful remote density
applications covered only about 4–10% of the 1,682 NOISE tasks per measured run,
and direct demand frequently exceeded the fixed 100ms wait. Early comparison
shortens a continuation, while preparation still consumes server CPU and all
dependent generation stays local. See `TEST_RESULTS_LATEST.md` for exact
artifacts, timings, coverage and limitations; no general speedup is established.

### Deadline investigation (2026-09-29, existing evidence only)

Generated `MinecraftServer` constructs `PacketProcessor` with `serverThread`;
`processPacketsAndTick` drains queued packets before `tickServer`. Cached Fabric
networking 6.3.8 sources deliver play handlers on that processor. Consequently
the manager's `receivedNanos` timestamp is handler entry on the server thread,
not socket arrival; `rtt_ms` includes waiting for server packet processing.
The client explicitly queues a successful response through `client.execute`.
In the selected prefetch runs, client worker-total medians were about 11ms,
send-wait medians about 22ms, and successful per-run RTT means 112–140ms.
These differently aggregated measurements must not be summed or subtracted as
an exact critical path. Request delivery/client dispatch and server packet
queue waiting remain unseparated from actual transfer latency.

`awaitDemand` starts a separate fixed 100ms budget when TERRAIN needs the
validated density result. Direct requests need the whole return path within
that budget; prefetch needs only its remaining work. The watchdog runs on its
own executor and can expire a request while an already received packet is
still awaiting server-thread handling. Validation preparation runs on one
bounded worker and comparison needs both preparation and decoded response;
its queue/CPU contention can also prevent readiness. These are concrete paths
to expiry, not measured per-expiry attribution. No new tests were run for this
investigation.

### Deadline investigation (2026-09-29, existing evidence only)

Generated `MinecraftServer` constructs `PacketProcessor` with `serverThread`;
`processPacketsAndTick` drains queued packets before `tickServer`. Cached Fabric
networking 6.3.8 sources deliver play handlers on that processor. Consequently
the manager's `receivedNanos` timestamp is handler entry on the server thread,
not socket arrival; `rtt_ms` includes waiting for server packet processing.
The client explicitly queues a successful response through `client.execute`.
In the selected prefetch runs, client worker-total medians were about 11ms,
send-wait medians about 22ms, and successful per-run RTT means 112–140ms.
These differently aggregated measurements must not be summed or subtracted as
an exact critical path. Request delivery/client dispatch and server packet
queue waiting remain unseparated from actual transfer latency.

`awaitDemand` starts a separate fixed 100ms budget when TERRAIN needs the
validated density result. Direct requests need the whole return path within
that budget; prefetch needs only its remaining work. The watchdog runs on its
own executor and can expire a request while an already received packet is
still awaiting server-thread handling. Validation preparation runs on one
bounded worker and comparison needs both preparation and decoded response;
its queue/CPU contention can also prevent readiness. These are concrete paths
to expiry, not measured per-expiry attribution. No new tests were run for this
investigation.

## 26.3 development candidate: custom dimension and float32 result

Generated 26.3 `NoiseBasedChunkGenerator.buildTerrain` constructs a scoped
`NoiseChunk`, then private `doFill` obtains `finalDensity` with
`DensitySampler.Bound.sampleVolume`. The existing `doFill` Mixin consumes a
chunk-scoped result regardless of the dimension ID; the previous three-ID
allowlist was an admission policy, not a requirement of that source target.
The new candidate permits a custom dimension with that exact density path
and bounded registry-backed noise settings. A custom generator may opt in only
when it delegates to this path; other generators use local generation.
Generated `RegistryDataLoader.SYNCHRONIZED_REGISTRIES` does not synchronize
noise settings/density/noise registries, so an unmatched datapack context is
still rejected by the client fingerprint check. The result wire format is
now exact float32 bits under general protocol 4. A selected Fabric
custom-dimension pair matched 841 shared NOISE digests and the one remote-
applied chunk; a selected Overworld pair matched 941 and one. Native loaders
built but were not run in custom dimensions for this candidate. The published
alpha.4 scope and earlier observations below remain historical.

The 2026-09-27 two-owner constrained-server Fabric experiment still uses
this same density-only handoff and authoritative server continuation. The
trusted-raw coordinator constructs `PendingTerrainJobRegistry` with one
in-flight job per owner. Across its measured windows, assisted runs sent
211, 187, and 232 jobs at unrestricted, four-logical-processor, and
two-logical-processor server affinity while each tier completed 5,046 NOISE
tasks. Prediction and cross-window completions prevent treating those counts
as an exact offload ratio. Median assisted throughput did not exceed vanilla
in any tier. The test's 9-by-9 region-ready metric is observed on the server,
not at client chunk receipt; see `TEST_RESULTS_LATEST.md`.

## 26.3 source and runtime finding (2026-09-24; port incomplete)

In generated 26.3 source, `NoiseSettings` has only `minY`/`height`.
`NoiseBasedChunkGenerator.buildTerrain` makes a
`DensityVolume(16,height,16,chunkMinX,minY,chunkMinZ)` and a scoped
`NoiseChunk`. `doFill` binds `noiseRouter().finalDensity()` through that
chunk's `DensitySamplerSet`, samples the full volume into a
`ScopedDensityBuffer`, and reads **float** densities by
`DensityVolume.indexUnchecked(x,y,z)`. Aquifer selection, block placement,
heightmaps and later stages remain server-side. The 26.2 interpolation-cell
transport and injection do not apply. The Fabric candidate transports a full
block-density volume as exact float values represented by doubles. A focused
test matches vanilla's caching `sampleVolume` for one chunk each in Overworld,
Nether and End, including every value computed as an independent vertical
column. Single-point `sampleValue` was found to differ by one bit at some
coordinates, so optional server validation uses column `sampleVolume` instead.
One earlier Fabric Overworld assisted/vanilla pair matched 962 shared NOISE
digests with a remotely applied chunk, before the loader split. A selected
installed-client pair after the split matched 951 shared digests and one
remotely applied chunk. The new native
Forge and NeoForge adapters have each applied validated remote chunks in an
isolated development client/server run (18 and 17 results respectively).
Subsequent same-seed Overworld development comparisons matched all 812 shared
NOISE digests per native loader, including all 17 NeoForge and 14 Forge
remotely applied chunks. Installed-artifact and remaining loader/dimension
equivalence are release gates. Server-side aquifer, block writes, heightmaps and later
stages are unchanged in the three adapters.
A subsequent NeoForge transition pair matched 2,573 shared NOISE digests and
53 remotely applied chunks across Overworld, Nether and End. Other loaders and
arbitrary modded dimensions remain outside that result.
See `PORT_26_3.md` for the migration gate. The sections below document the
published 26.2 implementation.

## Alpha.3 source findings (2026-09-15, verification pending)

Generated 26.2 `NoiseSettings` defines Overworld as minY -64, height 384,
cell width 4 and cell height 8; Nether as 0/128/4/8; End as 0/128/8/4.
Nether/End noise can occupy only part of the dimension's build height.
Eligibility now checks that the complete generator noise range is contained
within the level, rather than requiring equality with level height. Truncated
noise, old-noise/retrogen, blending and nonempty structure beardifiers still
fall back. The context fingerprint uses that same noise range, matching client
sampling and authoritative validation. Dimension remains part of job identity
and cache keys. Only vanilla dimension identifiers are admitted.

Fabric entity-events 5.0.5 exposes `AFTER_PLAYER_CHANGE_LEVEL` with the actual
player and origin/destination ServerLevel. It invalidates that owner's cached
results and prediction state and cancels outstanding work while retaining the
worker handshake. Other owners continue. This also covers cross-level respawn
according to the resolved Fabric source. Runtime verification is still pending.

The settings channel is separately named `settings_v1`; density CURRENT remains
2 and the public transcript fixture remains Overworld/public seed only. Saved
server policy is loaded at mod initialization with command-line/environment
overrides, so changes require a process restart. Server permission checks use
generated `PermissionSet.hasPermission(Permissions.COMMANDS_ADMIN)`.

2026-09-13 disconnect-thread recheck: generated 26.2 `Connection` and
`ServerCommonPacketListenerImpl.disconnect`, together with Fabric API 6.3.3
`ServerPlayNetworkAddon.invokeDisconnectEvent`, establish that the Fabric
disconnect callback may run on Netty NIO. Both raw and public-fixture route
managers now schedule owner-map mutation, cancellation, and connection
cleanup through `server.execute`; the callback itself does not touch
worldgen state. The raw route ignores an old disconnect notification if that
UUID now belongs to a different connected player instance. This preserves the server-thread
ownership of demand and lifecycle state. A-D `20260913-231321-924` passes with
246 tests / 52 suites, zero failures/errors/skips, and matching manifests. The
disconnect runtime `two-client-fixture-disconnect-20260913-231502-332` passes:
owner A is cancelled on the server thread and owner B subsequently applies its
result. Both clients exit naturally with code 0. See `TEST_RESULTS_LATEST.md`
for the separate vanilla comparison and complete current runtime evidence.

2026-09-12 concurrent-owner development: both raw and public-fixture routes
select direct work from immutable server-tick player-demand snapshots. Vanilla
`ChunkTrackingView.isInViewDistance` supplies the rounded geometry; the closest
eligible non-spectator owner wins overlaps, with UUID tie-breaking. Missing or
busy selected owners fall back locally. Prediction/cache keys include owner and
raw-route connection generation. No Mixin target, density payload format or
authoritative vanilla continuation changes. Generated `RandomState` reinspection
confirms its sampler/positional-factory caches use `ConcurrentHashMap`; each
recording/validation traversal still owns a separate mutable `NoiseChunk`.
The fixture's single shared authority controls all owner attempts, reload and
synchronous-wait cancellation. See `MULTIPLAYER_SUPPORT.md` for verification.
Timeout-breaker quarantine is visible through a lock-free owner set: cache
lookup, storage and installation reject that owner immediately. The next server
tick removes its cached/predicted state and demand, without a watchdog callback
under the coordinator monitor or invalidating a replacement connection.

## Status

2026-09-10: direct protocol-v2 client computation now passes two full-height
raw-bit comparisons against independent authoritative NoiseChunk traversals,
including negative coordinates. The final checkpoint is 240 tests / 51 suites.
Installed-client shutdown verification uses existing window-close behavior;
no vanilla pipeline/Mixin descriptor or production code was changed.

2026-09-09 follow-up: fixture player counts other than one suspend orchestrator
admission and cancel pending work; returning to one balances that suspension.
This is independent of nested synchronous-wait suspension. The count-only,
package-private trace test observer exercises interruption inside actual leaf
record/replay traversal; it changes no Minecraft target or trace payload field.
The final A-D checkpoint is 237 tests / 50 suites. See `TEST_RESULTS_LATEST.md`
for runtime evidence, not a general/private-world activation claim.

Runtime-discovered constraint (2026-09-05): `ServerChunkCache.getChunk` and
`getChunkFuture` can call the private chunk-source executor's `managedBlock` on
the server thread. Its `pollTask` advances distance/light/chunk tasks, not
END_SERVER_TICK or the server network-handler queue. Tick-drained remote work
cannot finish there. `ServerChunkCacheFixtureWaitMixin` brackets only incomplete
future waits with nested admission suspension, pending cancellation and finally
resumption. Already-complete waits/default mode retain vanilla behavior. Exact
targets are in `MIXIN_TARGETS.md`; tests cover nested and reentrant admission.

2026-09-05 public-fixture adapter: the existing NOISE entry can now delegate to
`SeededLeafFixtureManager` only for the opt-in fixed public seed. Generated 26.2
`ServerLevel.getSeed` and `MinecraftServer.getWorldGenSettings` confirm the start
gate checks the actual world options, not a client claim. `ServerPlayer` requested
view distance/chunk position and `PlayerList` count/view distance are sampled on
the server tick thread into an immutable owner-demand snapshot. Recording uses
server-owned RandomState and an independent sampler; replay uses the dummy-seed
client worker. The original fill supplier runs once on the vanilla background
executor, with cleanup before its downstream completion. See
`SEEDED_LEAF_FIXTURE_PROTOCOL.md`; older "unregistered" notes below describe the
pre-fixture baseline. General/private-seed activation remains forbidden.

This document separates:

- **conceptual architecture**
- **facts verified from the generated Minecraft 26.2 source**

Anything marked `TODO: VERIFY` must be checked locally after `genSources`.

Do not convert assumptions into code without verification.

---

## 1. Conceptual chunk-generation stages

Modern Minecraft chunk generation is staged rather than one monolithic function.

The project is primarily interested in the area conceptually corresponding to:

```text
structures
    |
biomes
    |
base terrain / noise
    |
surface
    |
carving
    |
features / decoration
    |
lighting
    |
full usable chunk
```

The exact 26.2 `ChunkStatus` sequence and stage task wiring must be copied from generated source into the verified section below.

---

## 2. Why the noise/base-terrain area is the first target

A good remote-compute target has these properties:

- expensive enough to matter
- deterministic from bounded inputs
- little dependence on live gameplay state
- parallelizable
- result can be serialized compactly
- safe for server to verify/apply
- does not grant direct control of valuable resource placement

Noise/base-terrain computation is a strong candidate.

---

## 3. Important dependencies to investigate

The earlier design assumption “seed + chunk coordinates is enough” is unsafe.

Inspect at least:

### `RandomState`

Questions:

- How is it constructed in 26.2?
- Which settings/registries/seed-derived states does it encapsulate?
- Can a client construct an equivalent state?
- Is any part mutable or cached?

### `NoiseChunk`

Questions:

- How is it created?
- Which density functions are cached/interpolated?
- Which object owns its lifecycle?
- Does it require an actual `ChunkAccess`?
- Which methods mutate chunk output versus calculate intermediate values?

### Aquifer

Questions:

- Which inputs affect water/lava decisions?
- Can aquifer decisions be represented as an intermediate result?
- Is aquifer logic tightly coupled to final block-state materialization?

### Structure terrain adaptation

Structures may modify terrain density or base-terrain behavior.

Questions:

- Which structure data is read?
- At what stage is structure information guaranteed to exist?
- Can the server serialize only the required structure influence?
- Can structure adjustment remain server-side while the client computes a “raw” terrain field?

### Blending

Blending may be relevant near chunks generated by older terrain-generation versions.

Initial PoC should prefer a fresh world and may fall back to vanilla whenever blending is required.

---

## 4. Candidate offload boundaries

### Option A — full base-terrain stage

Client computes the same effective result as the current vanilla base-terrain/noise stage.

Advantages:

- easiest conceptual replacement
- large amount of CPU work moved

Disadvantages:

- more Minecraft state must be replicated on client
- result may be larger
- structure/blending/aquifer coupling
- harder correctness proof

Use as a PoC only if source boundaries make it convenient.

---

### Option B — raw density / noise field

Client computes a lower-level deterministic field.

Server performs:

```text
structure adjustment
aquifer/material selection
final block-state application
heightmap updates
```

Advantages:

- cleaner server authority
- less client control over final blocks
- potentially easy spot verification

Disadvantages:

- may require deeper hooks into vanilla implementation
- intermediate representation may be large
- vanilla APIs may not expose a clean boundary

This may become the preferred long-term architecture.

---

### Option C — selected density-function subtree

Client evaluates only identified expensive functions.

Advantages:

- narrow trust boundary
- easier validation of individual samples
- potentially reusable for speculative computation

Disadvantages:

- invasive integration
- high coupling to Minecraft internals
- version-sensitive

Only consider after profiling proves one subtree dominates.

---

## 5. Features remain server-side initially

Examples of feature/decorative work include trees, flowers, ores, and lakes.

Reasons not to offload initially:

- resource cheating
- neighboring-chunk interactions
- ordering dependencies
- stateful placement logic
- more difficult validation

The fact that a stage is expensive does not automatically make it a good distributed-compute target.

---

## 6. Lighting

Lighting may become expensive once terrain generation is accelerated.

However it has strong adjacency and final-block-state dependencies.

Keep server-side initially.

A later research branch can measure whether lighting becomes the dominant bottleneck.

---

## 7. Verified 26.2 source notes

Verification baseline: Minecraft 26.2 generated common source from Fabric Loom
1.17.20, inspected 2026-09-01. The matching bytecode descriptors were checked
with `javap` against the Loom-produced common game JAR.

Fill this section after running:

```powershell
.\gradlew.bat genSources
```

### `ChunkStatus`

Status: `VERIFIED`

```text
Classes:
  net.minecraft.world.level.chunk.status.ChunkStatus
  net.minecraft.world.level.chunk.status.ChunkPyramid
  net.minecraft.world.level.chunk.status.ChunkStatusTasks
  net.minecraft.world.level.chunk.status.ChunkStep

Source artifact:
  .gradle/loom-cache/minecraftMaven/net/minecraft/
  minecraft-common-043a8b3edf/26.2/
  minecraft-common-043a8b3edf-26.2-sources.jar

Exact statuses:
  EMPTY, STRUCTURE_STARTS, STRUCTURE_REFERENCES, BIOMES, NOISE,
  SURFACE, CARVERS, FEATURES, INITIALIZE_LIGHT, LIGHT, SPAWN, FULL

Relevant stage:
  ChunkStatus.NOISE

Task:
  ChunkStatusTasks::generateNoise

Next status:
  ChunkStatus.SURFACE
```

The generation pyramid declares structure-start requirements at radius 8,
biome requirements at radius 1, and a block-state write radius of 0 for the
noise step. `ChunkStep.apply` waits for the task future and advances the
persisted status only after completion.

### Concrete Overworld chunk generator

Status: `VERIFIED`

```text
Exact class:
  net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator

Superclass:
  net.minecraft.world.level.chunk.ChunkGenerator

Base-terrain method:
  public CompletableFuture<ChunkAccess> fillFromNoise(
      Blender, RandomState, StructureManager, ChunkAccess)

Descriptor:
  (Lnet/minecraft/world/level/levelgen/blending/Blender;
   Lnet/minecraft/world/level/levelgen/RandomState;
   Lnet/minecraft/world/level/StructureManager;
   Lnet/minecraft/world/level/chunk/ChunkAccess;)
  Ljava/util/concurrent/CompletableFuture;

Executor:
  Util.backgroundExecutor().forName("wgen_fill_noise")
```

The future's worker acquires the affected chunk sections, performs `doFill`,
and releases the sections in `finally`.

### `NoiseChunk`

Status: `VERIFIED`

`NoiseChunk.forChunk` receives the live `ChunkAccess`, `RandomState`, a
structure-derived beardifier, `NoiseGeneratorSettings`, an aquifer fluid
picker, and `Blender`. It is cached by
`ChunkAccess.getOrCreateNoiseChunk` and reused by biome, noise, surface, and
carver work.

It contains mutable interpolation state, wrapper/cell caches, a preliminary
surface cache, and a stateful aquifer. Treat it as owned by one chunk
calculation, not as a generally thread-safe object. `NoiseChunk` calculates
values; `NoiseBasedChunkGenerator.doFill` writes block states, updates the two
worldgen heightmaps, and records fluid post-processing positions.

### `RandomState`

Status: `VERIFIED`

`RandomState.create` accepts either a holder provider plus a noise-settings
resource key, or concrete `NoiseGeneratorSettings` plus registered noise
parameters; both forms also require the seed. It owns the wired noise router,
climate sampler, surface system, aquifer/ore positional random factories, and
concurrent maps that lazily cache normal-noise instances and named positional
random factories.

Vanilla shares this object with asynchronous generation, but that alone does
not make every object reachable from it safe to reuse in a separate client
worker design. The remote path must construct an equivalent client-owned
context from versioned registry/settings data.

### Structure adjustment

Status: `VERIFIED` for the exact-empty eligibility case; non-empty
serialization remains out of scope

`NoiseBasedChunkGenerator.createNoiseChunk` creates a
`Beardifier.forStructuresInChunk(structureManager, chunk.getPos())` and passes
it into `NoiseChunk`. `ChunkPyramid` requires structure starts out to radius 8
for the `NOISE` step. `Beardifier.forStructuresInChunk` returns the public
singleton `Beardifier.EMPTY` when no terrain-adjusting structure contribution
exists. The PoC requires object identity with that singleton and falls back for
all non-empty influence; its minimal serializable form is intentionally not
defined.

### Blender

Status: `VERIFIED` for the fresh-world fallback condition

`Blender.of(WorldGenRegion)` returns the singleton empty blender unless an old
generation chunk is present within its configured blending ranges. A fresh
world normally takes this empty path. The implemented assisted path requires
`Blender.isEmpty()` and falls back locally when it is false.

### Aquifer

Status: `VERIFIED`

`Aquifer` is called from `NoiseChunk`'s block-state material rule with the
current density function context and density. Its output is a nullable
`BlockState`, and its stateful `shouldScheduleFluidUpdate` flag controls whether
the filled position is added for post-processing. Aquifer computation is
tightly coupled to final base block-state materialization.

### Ore veins inside the noise stage

Status: `VERIFIED` and security-relevant

When `NoiseGeneratorSettings.oreVeinsEnabled()` is true, `NoiseChunk` adds an
`OreVeinifier` rule after the aquifer rule. That rule can emit copper ore, raw
copper blocks, deepslate iron ore, raw iron blocks, granite, and tuff during
`NOISE`; this is separate from the later `FEATURES` stage.

Therefore Option A (remote full base-terrain stage) would let the client choose
gameplay-sensitive ore-vein output unless the server recomputes, strips, or
validates it. The current security boundary favors Option B: remotely compute a
mathematical density/intermediate representation while the server retains
aquifer/material/ore-vein selection and chunk mutation.

---

## 8. Output equivalence definition

Before remote execution, define exactly what “equal to vanilla” means.

Possible levels:

### Level 1 — block-state equivalence at target stage

Every block state in the chunk matches immediately after the selected stage.

### Level 2 — plus generation heightmaps

Relevant worldgen heightmaps match.

### Level 3 — downstream final chunk equivalence

After continuing normal server-side stages, the final generated chunk matches vanilla.

Level 3 is the strongest useful acceptance criterion.

For the PoC, aim for Level 3 on a fresh Overworld test world.

---

## 9. Hashing strategy for tests

Do not hash arbitrary serialized object memory.

Phase 0 implements canonical format version 1 with SHA-256. It contains, in
order:

```text
format name and version
chunk X/Z, minimum Y, and height
section count and each absolute section Y
all block states in section-index, local Y, local Z, local X order
WORLD_SURFACE_WG raw heightmap data
OCEAN_FLOOR_WG raw heightmap data
post-processing packed offsets grouped by section and sorted unsigned
```

Each block state is encoded as its block registry identifier followed by
properties sorted by property name, for example:

```text
minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]
```

All strings and arrays are length-prefixed before hashing. Missing heightmaps
are represented explicitly without calling `ChunkAccess.getHeight`, because
that method would prime a missing heightmap and mutate the object being
observed. Post-processing lists are sorted because insertion order is not part
of the intended canonical state.

Biomes are deliberately excluded: `BIOMES` is the preceding stage and
`NOISE` does not mutate biome containers. Format version 1 compares the output
owned by the selected stage: block states, its two worldgen heightmaps, and
post-processing markers.

The digest is opt-in through the JVM property
`worldgen_assist.noise_digest=true` or environment variable
`WORLDGEN_ASSIST_NOISE_DIGEST=true`. When enabled, the returned stage future
waits for hashing so downstream mutation cannot race the snapshot. The normal
metrics path retains the original vanilla future and does not calculate a
digest.

Use the same format version and canonicalization for vanilla and assisted
results. Changing any field or traversal order requires incrementing the
format version.

---

## 10. Phase 1 backend-selection boundary

Status: `VERIFIED` against generated source, bytecode, and a dedicated-server
run; Phase 1 Gate 2 complete for the exact-executor delegation baseline.

`NoiseBasedChunkGenerator.fillFromNoise` creates the complete vanilla terrain
calculation as a `Supplier<ChunkAccess>` and passes it to the static overload:

```text
CompletableFuture.supplyAsync(Supplier, Executor)

Descriptor:
  (Ljava/util/function/Supplier;Ljava/util/concurrent/Executor;)
  Ljava/util/concurrent/CompletableFuture;
```

Generated Minecraft 26.2 source lines 352–377 show that line 359 supplies the
executor as:

```java
Util.backgroundExecutor().forName("wgen_fill_noise")
```

The Phase 1 Mixin leaves both arguments unchanged in vanilla mode. In
`delegate` mode it crosses project configuration/backend selection and returns
that exact captured executor object. In `local` mode it changes only the
executor argument. The supplier still acquires and releases the affected
sections, invokes the private `doFill`, mutates the same chunk, and completes
the same kind of future. Consequently the local prototype executes the full
authoritative noise stage, including aquifer/material/ore-vein selection, on
server-owned local workers.

With `WORLDGEN_ASSIST_NOISE_BENCHMARK=true`, the Mixin also wraps that supplier
to record its queue-wait and execution intervals using the same JVM monotonic
clock. It also records current worker-thread CPU time with `ThreadMXBean` when
the JVM exposes it; unsupported runs emit `cpu_ms=-1` and the summarizer
excludes those values. The flag is off by default. When it is off, the original
supplier object is passed through unchanged. Task execution timing ends before
the benchmark log write; the enclosing stage timing completes afterward and
continues to include retrogen and future-continuation work.

Configuration:

```text
WORLDGEN_ASSIST_NOISE_BACKEND=vanilla|delegate|local
worldgen_assist.noise_backend=vanilla|delegate|local

WORLDGEN_ASSIST_LOCAL_WORKERS=1..64
worldgen_assist.local_workers=1..64

WORLDGEN_ASSIST_LOCAL_QUEUE_PER_WORKER=0..16
worldgen_assist.local_queue_per_worker=0..16
```

System properties take precedence over environment variables. Default mode is
`vanilla`. `delegate` uses the exact vanilla executor with no project worker or
lifecycle resource. The default local worker count and queued-tasks-per-worker
ratio are both one. A non-blocking semaphore admits at most
`workers * (1 + queued-tasks-per-worker)` commands to the local pool; queue
capacity is `workers * queued-tasks-per-worker`. Admission failure or executor
rejection before execution delegates the unchanged command to the original
vanilla executor.

Benchmark task records distinguish the requested backend from the actual
execution route. Delegate mode records `execution=vanilla_delegate`; local
acceptance records `execution=local_pool`; rejected work records
`execution=vanilla_fallback`; vanilla mode records `execution=vanilla`. This is
necessary because a bounded local-mode result can otherwise be a mixture of
both executors. Fallback warning logs are rate-limited, but execution-route and
tick/shutdown counters retain exact totals.

This boundary intentionally does not solve remote context extraction. The
supplier captures live worldgen objects and cannot cross a network or be
treated as an immutable `TerrainComputeJob`.

Deterministic runtime verification used seed `8675309` and explicit target
chunks `(0,0)`, `(8,12)`, `(-7,5)`, and `(128,-96)`. Dependencies caused 331
chunks to reach `NOISE`. Two independent vanilla worlds matched each other for
all 331 canonical format-1 digests, and the local-backend world matched that
baseline for all 331 as well. The revised asynchronous ForkJoin backend was
then checked in another fresh world and also matched the vanilla baseline for
331/331 coordinates. Both local checks had zero stage failures and zero
vanilla-executor fallbacks.

A later fresh `delegate` world used the same seed/targets and matched the
independent vanilla baseline for all 331 coordinates and digests, with zero
failures or mode-only coordinates. This confirms that crossing the backend
selection seam preserves the verified NOISE result while retaining the exact
vanilla scheduling object.

Generated `Util` source confirms that the vanilla background executor is an
asynchronous-mode `ForkJoinPool` sized to
`availableProcessors() - 1` (subject to its configured clamps). The benchmark
host exposed 20 logical processors, so both vanilla and the comparison local
pool used 19 workers. The initial local backend used a fixed
`ThreadPoolExecutor` with one bounded FIFO queue. The revised backend uses a
dedicated asynchronous-mode `ForkJoinPool` with bounded admission. It remains
different from vanilla's shared pool because both pools can compete for the
same CPUs while upstream vanilla work is still active.

The initial FIFO implementation was measured in three fresh-world burst
comparisons, each containing 648 measured tasks after 25 spawn warm-up tasks.
Across those three run summaries:

```text
mean of run means                 VANILLA   LOCAL_BACKEND
stage elapsed (ms/task)             23.23           63.50
supplier queue wait (ms/task)        3.08           40.88
supplier compute (ms/task)          20.00           22.38
workload span (ms/648 tasks)      5063.69         4970.20
throughput (tasks/s)                128.11          130.39
```

The revised asynchronous ForkJoin implementation was then measured with the
same three-pair fixture and fresh worlds. This historical series still used a
fixed 1024-task waiting window:

```text
mean of run means                 VANILLA   LOCAL_BACKEND
stage elapsed (ms/task)             22.03           44.26
supplier queue wait (ms/task)        3.05           23.08
supplier compute (ms/task)          18.80           20.91
workload span (ms/648 tasks)      4796.40         5162.86
throughput (tasks/s)                135.32          125.65
```

Relative to the separate historical FIFO series, asynchronous fork/join
scheduling reduced local mean queue wait from 40.88 ms to 23.08 ms and local
mean stage elapsed from 63.50 ms to 44.26 ms. That directional comparison is
not a paired speedup claim because the two series used different fresh-world
runs. In the current paired series the local stage mean was still about twice
vanilla's, and local throughput was about 7.2% lower. Both modes execute the
same server-owned supplier on the same machine, and the benchmark logger is
enabled in both. The dedicated pool therefore remains an experimental seam,
not a performance-equivalent vanilla fallback.

### Tick-health observation at this boundary

`WorldgenStageMetrics.NOISE` also tracks current and lifetime-peak active stage
operations. With `WORLDGEN_ASSIST_TICK_BENCHMARK=true`, an independent logger
correlates those counters with Fabric's server tick events. Local Fabric API
0.156.0+26.2 source places START immediately before
`MinecraftServer.tickChildren(BooleanSupplier)` and END at the tail of
`tickServer`; the recorded duration is this event interval, not the complete
method invocation. This uses Fabric callbacks and adds no project Mixin.

NOISE completion/failure deltas span previous END to current END, preserving
asynchronous completions between tick event intervals. Active NOISE values are
point samples at START and END. The local backend supplies both point-in-time
ForkJoin/admission state and resettable interval peaks for exact active and
admitted commands, so work that begins and ends inside one long tick is still
visible. The JDK 25 runtime smoke observed a local interval peak of 19 active
and 61 admitted commands even though the end-point samples were zero.

A subsequent three-pair, 648-task fixture observed local interval peaks of 19
active and 137 admitted commands. Mean local stage latency was 50.83 ms versus
23.69 ms for vanilla, with 25.60 ms of the 27.14 ms delta attributable to
additional queue wait. Local pooled NOISE-active tick mean/p95 were also higher
(325.69/4178.07 ms versus 226.70/3895.05 ms), and its over-budget share was
10.0% versus 5.56%. These conditional tick samples do not represent all server
ticks, but they show no tick-health improvement. The current executor boundary
remains deterministic and operationally bounded but fails Gate 2's
negligible-overhead requirement.

The admission policy was then changed from the fixed 1024-slot window to the
worker-proportional formula above. A 19-worker screen at ratios 0, 1, 2, and 4
exposed a direct latency/fallback tradeoff: the zero-wait run fell back 159/648
tasks, while ratio 4 reduced fallback to 3/648 but raised mean stage/queue time
to 55.12/30.21 ms. A final route-aware ratio-1 run bounded the interval peak to
19 active and 38 admitted commands, completed with zero failures, and routed
586 tasks through the local pool plus 62 through vanilla fallback. Aggregate
stage mean was 40.66 ms versus 22.93 ms for its vanilla comparison; active-tick
mean/p95 and over-budget share also remained worse. Worker-proportional
admission materially tightens the operational bound but does not make this
same-machine dedicated-pool boundary pass Gate 2.

The different `delegate` baseline then ran three order-balanced fresh-world
pairs with 648 measured tasks per mode/run. All 1,944 delegate tasks used
`vanilla_delegate`, the same `minecraft_shared_fork_join_async` scheduler as
vanilla, and all 3,888 tasks completed without failure. Mean queue wait was
3.237 ms for vanilla and 3.053 ms for delegate; workload span was 5341.23 and
5267.06 ms; throughput was 122.05 and 123.03 tasks/s. Both modes had 50
NOISE-active ticks and three over-budget ticks. Per-run delegate-minus-vanilla
stage deltas changed sign (`+4.538`, `+2.390`, `-3.242` ms/task), so seam
overhead was not distinguishable from run noise. Gate 2 passes for backend
selection, while the dedicated local-pool policy remains rejected.

---

## 11. Questions answered for the first remote Mixin

- [x] exact 26.2 stage
- [x] exact method/descriptor
- [x] stage input lifetime
- [x] stage output mutation
- [x] asynchronous completion semantics
- [x] server thread safety
- [x] structure dependence
- [x] blending dependence
- [x] aquifer dependence
- [x] heightmap updates
- [x] downstream assumptions
- [x] safe timeout/fallback point

The PoC resolves these only for its narrow eligibility boundary. Live server
objects never cross the network; the client owns a separate `RandomState` and
`NoiseChunk`; the server installs a validated immutable field before invoking
the original asynchronous fill. The original future preserves section
ownership and downstream lifecycle. Any ineligible or failed attempt calls the
captured original `ChunkStatusTasks.generateNoise` operation.

---

## 12. Phase 2 immutable identity and context

Phase 2 defines bounded common metadata for a server-owned pending job:

```text
protocol version: current value 2
job ID: non-zero UUID issued by the server
dimension: canonical Identifier, at most 256 UTF-8 bytes
chunk: coordinates accepted by Minecraft 26.2 ChunkPos.isValid
context fingerprint: immutable 32-byte SHA-256 value
```

Generated source is the reason coordinate validation calls `ChunkPos.isValid`
instead of inventing a world-border number: that method delegates to
`ChunkPyramid.MAX_CHUNK_COORDINATE_VALUE`, which includes the generation
dependency safety margin derived by Minecraft 26.2.

`TerrainDensityJob` combines this identity with the raw seed, structure flag,
keyed noise-settings ID, and bounded height/cell geometry. It still contains no
live density router, structure/blending manager, or chunk state. The owning
player is not a client field. `PendingTerrainJobRegistry` binds the server-issued
UUID to that owner and full identity, with bounded admission, monotonic timeout,
lifecycle cancellation, and single-winner response claims.

Generated Minecraft 26.2 source establishes the implemented base-context hash
inputs. `ChunkMap` constructs `RandomState` from the selected
`NoiseGeneratorSettings`, the noise-parameter registry, and the level seed.
`RegistryDataLoader` loads noise settings, density functions, and noise
parameters through their direct codecs. `ServerLevel.getSeed()` returns the
server world-options seed. Format `1` therefore hashes the Minecraft/data/game-
protocol versions, Worldgen Assist protocol, dimension, seed, structure flag,
min Y/height, selected direct-coded noise settings, every direct-coded density-
function and noise-parameter entry, and the debug flags that change this stage.
Registry IDs and JSON object keys are sorted before typed binary hashing; array
order remains significant.

The factory is used by the opt-in startup logger, server coordinator, and client
worker. The client builds a vanilla worldgen lookup because the play registry
sync does not contain noise settings. Its digest commits to the base-noise
context but does not prove a particular chunk has `Beardifier.EMPTY`, empty
`Blender`, or no retrogen; the remote path performs those checks separately for
every job. Unsupported custom registry/datapack context fails closed.

## 13. Phase 2 interpolated-density payload

Generated source confirms that `NoiseChunk` wraps
`DensityFunctions.add(wrappedRouter.finalDensity(), BeardifierMarker)` in the
`CacheAllInCell` used by the server-side aquifer material rule. The client PoC
therefore computes the same `NoiseChunk` interpolation loop with
`Beardifier.EMPTY` and `Blender.empty()`, returning a canonical array indexed as
`(yOffset * 16 + xOffset) * 16 + zOffset`.

Before sending a job, the server requires all of the following:

- the vanilla Overworld dimension and a `NoiseBasedChunkGenerator`;
- no old-noise-generation or below-zero retrogen state;
- `Blender.isEmpty()`;
- exact singleton `Beardifier.EMPTY` for the target chunk;
- a keyed noise-settings holder whose clamped min Y/height/cell geometry matches
  the level and the protocol bounds;
- exactly one handshaken worker, preserving the initial one-player fairness
  scope.

On an accepted response the server validates identity, sample count, finite
values, absolute density bound, and exact `NoiseChunk` geometry. It then skips
only the original `fullNoiseDensity` cell fill and copies the returned density
values into that cache. Aquifer computation, ore veins, block selection and
writes, both generation heightmaps, fluid post-processing, retrogen continuation
(ineligible in this PoC), and all downstream stages stay server-side.

The protocol caps height at 384 and therefore density values at 98,304 per job.
Protocol version 2 turns the exact big-endian density bytes into either RAW or
zlib DEFLATE, using compression only when it is smaller. The result remains
registered through Fabric's bounded large-payload splitter with a packet limit
of 787,456 bytes. Remote mode remains disabled by
default and any unavailable worker, bad result, explicit client failure,
timeout, disconnect, send failure, or shutdown completes the waiting future via
the untouched local path.

The cached `NoiseChunk` is explicitly ensured before submission. Generated
source verification and runtime testing found that a persisted partial chunk may
reach NOISE with the field absent, so an exact `@Invoker` exposes private
`NoiseBasedChunkGenerator.createNoiseChunk(ChunkAccess, StructureManager,
Blender, RandomState)` and passes it to `ChunkAccess.getOrCreateNoiseChunk`.
This preserves vanilla construction and downstream object identity.

Timeout expiry normally runs at `END_SERVER_TICK`. A second daemon watchdog is
required for synchronous server operations such as `forceload`: while the main
thread waits for chunk completion it cannot dispatch the remote result handler,
so a tick-only timeout cannot advance. The watchdog marks the pending job
expired and completes its future without calling Fabric networking off-thread.
Local fill then releases the synchronous wait; the queued result is rejected as
late.

## 14. Phase 2 runtime verification

The 2026-09-02 Minecraft 26.2 dedicated server/client fixture used seed
`8675309`, one accepted client worker, and new Overworld coordinates. The client
computed 98,304 densities per standard-height chunk on
`CAWG-RemoteWorldgen-1`. Server logs confirmed `job.sent`,
`job.result_received`, `job.complete`, and the original NOISE-stage completion.

Seven chunks that reached remote `job.complete` were regenerated in an
independent local-only world with the same seed/configuration. Their canonical
format-1 digests, covering all 98,304 block states, generation heightmaps, and
post-processing positions, matched exactly (`7/7`, zero mismatches).

A separate 500 ms fixture forced the synchronous-wait condition. The watchdog
logged `source=watchdog`, vanilla fallback completed, the late remote response
was rejected as `EXPIRED`, `forceload` returned, the client remained connected,
and a later job completed remotely. This verifies the safe fallback point even
when server ticks are temporarily unable to run.

## 15. Phase 3 transport and cache placement

Phase 3 does not change the Minecraft 26.2 worldgen target or the authoritative
application sequence established above:

```text
client-owned NoiseChunk samples fullNoiseDensity
        |
        v
exact IEEE-754 bytes -> RAW or DEFLATE envelope
        |
        v
server claims identity -> bounded CAWG-RemoteDecode
        |
        v
validate exact shape/values -> optional LRU store
        |
        v
RemoteDensityTarget.install
        |
        v
original NoiseBasedChunkGenerator.doFill
```

The server cache sits before installation and stores only a defensive copy of
the mathematical density field. Its key includes cache generation, dimension,
chunk coordinates, context fingerprint, keyed noise settings, and exact
height/cell geometry. It never stores or shares `NoiseChunk`, `RandomState`,
`ChunkAccess`, `Blender`, `Beardifier`, aquifer state, or block output. Hits use
a fresh server-issued identity and the same target geometry checks and original
vanilla fill as network results.

Start, datapack reload, and shutdown clear the cache and advance its generation.
The generation is captured in every key, so a pre-reload remote decode that
finishes later cannot repopulate the new context. Decompression similarly
cannot mutate the target: invalid/truncated/trailing/over-expanding data fails
before installation and resumes the untouched local operation.

The 2026-09-03 runtime fixture transported 21 full-height fields through
DEFLATE; seven remotely completed chunks overlapping the independent local
baseline matched the complete NOISE-stage digest exactly (`7/7`). This verifies
that Phase 3 remains outside the generated-source/Mixin boundary documented in
sections 4, 5, and 13.

## 16. Phase 4 prediction placement

Phase 4 does not move the authoritative NOISE boundary. It prepares only the
same immutable full-density array before a future chunk demand:

```text
sole worker player's server-side motion
        |
        v
valid in-border candidate beyond effective view distance
        |
        v
owner-bound remote density calculation (no server chunk requested)
        |
        v
Phase 3 context-keyed LRU / exact in-flight future
        |
        v
real ChunkStatusTasks.generateNoise demand
        |
        v
fresh live eligibility checks -> existing density install -> vanilla doFill
```

Generated Minecraft 26.2 source verifies that `ServerPlayer` exposes
`chunkPosition()` and `requestedViewDistance()`, `PlayerList` exposes the server
view distance and UUID lookup, `WorldBorder` accepts a `ChunkPos`, and
`ServerChunkCache.hasChunk(x,z)` checks already-loaded `FULL` presence. The
effective distance matches `ChunkMap.getPlayerViewDistance`:
`clamp(requestedViewDistance, 2, serverViewDistance)`. `ChunkPos.isValid`
provides the protocol coordinate bound.

The tick scheduler does not invoke `getChunk`, `scheduleChunkGeneration`, or any
other stage-advancing API. It skips a `FULL` candidate and scans at most eight
chunks farther in the same normalized direction. Prediction assumes empty
blender/beardifier only for the mathematical calculation; real demand repeats
the direct checks for retrogen, old noise, live blender, and exact
`Beardifier.EMPTY` before using a cached or joined result. Therefore all chunk
mutation, aquifers, ores, heightmaps, post-processing, persistence, and later
stages remain in the pipeline described above.

The 2026-09-03 runtime fixture consumed three completed predictions through the
real NOISE boundary. All three canonical outputs matched independent local-only
generation (`3/3`), with no new Mixin target.

## 17. Phase 5 sampled validation placement

Phase 5 validates the density intermediate before it can reach the existing
installation redirect:

```text
fixed decoded client density
        |
        v
server SecureRandom selects unique interpolation cells
        |
        v
separate authoritative NoiseChunk recreates selected cells
        |
        v
bit-exact comparison of every value in each cell
       / \
   match   mismatch
     |        |
cache/apply   evict + quarantine owner + untouched local fallback
```

Generated Minecraft 26.2 source confirms the public `NoiseChunk` constructor
and interpolation methods used here. The project-owned validation subclass
only exposes the protected density read. It uses authoritative server
`RandomState`, the exact selected `NoiseGeneratorSettings` and clamped
`NoiseSettings`, `Beardifier.EMPTY`, and `Blender.empty()`. It is a separate
object, so validation cannot disturb the cached live chunk later consumed by
`NoiseBasedChunkGenerator.doFill`.

Selection occurs after the result is fixed and covers whole cells because the
vanilla cache fill and remote payload share that natural boundary. Standard
Overworld geometry contains 768 cells; each selected cell contributes 128
densities. Direct results validate before cache/application. Speculative
results validate before entering the Phase 3 cache, so joined and completed
cache paths consume an already validated immutable copy. A mismatch never
installs `RemoteDensityField`; the original supplier captured at
`ChunkStatusTasks.generateNoise` remains the only mutation path.

## 18. Seed-confidentiality source audit

The generated Minecraft 26.2 `RandomState` source proves that the current
client reconstruction cannot drop its seed input: the constructor derives the
root positional random factory, uses it for keyed `NormalNoise` instances and
`BlendedNoise`, and wires the resulting objects through `NoiseRouter` before
`NoiseChunk` wraps `finalDensity`. `NormalNoise` creates two `PerlinNoise`
instances, whose active octaves retain `ImprovedNoise` offsets and 256-byte
permutation tables.

Therefore the existing boundary has two honest states: explicitly trusted raw-
seed execution, or local fallback. Sending the initialized samplers merely
moves seed-equivalent arbitrary-coordinate capability across the boundary and
is not confidential. The implemented `DENY` configuration keeps the pipeline
on untouched local generation and rejects worker registration; it adds no Mixin
target.

The server-local recorder/replayer boundary is now implemented and remains
outside networking. Minimal verified hooks surround `NormalNoise.getValue` and
`BlendedNoise.compute`. A thread-confined session records leaf ID, input bits,
and output bits; replay checks the exact sequence before replacing those calls.
No active session leaves vanilla values unchanged.

The initial `SeedDependencyAnalyzer` inventory is implemented without a Mixin
or sampler-state extraction. For the wired vanilla Overworld `finalDensity`
graph it records 25 unique keyed noise IDs, one `BlendedNoise` node, and 1,116
expanded noise-holder references; the exact 26.2 inventory is locked by a
Fabric JUnit regression test.

The replay fixture constructs a second `RandomState` from an unrelated public
dummy seed. With the authoritative transcript active, its `NoiseChunk` matches
every interpolated density bit for a 16-block slice and for one complete
384-block negative-coordinate chunk. The fixtures use 2,548 and 17,972 bounded
leaf entries respectively. Changed input bits, a one-entry recording limit, and an unconsumed
trailing entry all fail closed.

Both deterministic fixtures now serialize and decode the transcript before
dummy-seed replay. The codec uses a canonical first-use leaf-ID dictionary and
rejects unknown versions/kinds, duplicate or unused dictionary entries,
non-canonical first use, excessive counts/bytes, invalid indices, and every
trailing byte or truncation of the test fixture. `SeededLeafJob` wraps that transcript with a
server-issued UUID, server-random opaque context ID, fixed versioned 26.2 graph
ID, and exact Overworld geometry; its separate codec is also bounded and
truncation-tested. A server-only random 256-bit key authenticates the canonical
semantic job, including every transcript input/output bit, with HMAC-SHA-256.
The tag comparison is constant-time and the authorization envelope has its own
bounded, versioned, truncation-tested codec.

This proves a serializable calculation boundary, not a deployable confidential
protocol. None of these codecs is registered or sent to a client. The separate
server authority nevertheless exercises the intended control plane: it issues
the opaque context and HMAC under a lifecycle-owned key, retains the full job,
binds it to one owner, and consumes a fixed-size exact claim once. Reload rotates
context/key and cancels pending jobs; disconnect cancellation and other failures
do not refund the per-owner entry budget.
At most 100,000 transcript entries can remain live across all pending draft
jobs. Terminal transitions release the transcript and retain only the fixed-
size claim tombstone needed to classify replay/cancel/expiry.
Before any authorization is emitted, the authority also charges a 100,000-entry
world-local global ledger. Its 72-byte counter record is replaced atomically in
the world `data/worldgen_assist` directory. Corruption, pending-write ambiguity,
maximum mismatch, or I/O/atomic-move failure makes issuance unavailable rather
than resetting the budget. A fixed adjacent initialization marker makes a
missing ledger after partial world-data loss fail closed.

The matching unregistered result path now carries that 81-byte claim plus a
bounded final-density array. Its strict envelope uses exact big-endian double
bits and either RAW or zlib DEFLATE, with at most 98,304 values and 786,545
total standalone codec bytes. The server gate performs the operations in this
order:

1. match owner, opaque context, and HMAC tag and consume the one-shot claim;
2. recover the server-retained job and compare its sample count with the
   declared result count before decompression;
3. expand exactly `count * 8` bytes with no dictionary, overflow, truncation,
   or trailing compressed input;
4. reject non-finite or absolute density values above 1,000,000; and
5. emit only job geometry plus values, without retaining the transcript.

The output is named `ACCEPTED_FOR_AUTHORITATIVE_VALIDATION`: the gate itself has
not sampled vanilla. A new overload then feeds that projection into the same
separate authoritative `NoiseChunk` sampler described in section 17. It checks
`minY`, height, `getCellWidth()`, and `getCellHeight()` against the server-owned
clamped `NoiseSettings`, selects whole cells only after the result is fixed, and
compares every selected value bit-exactly using server-owned `RandomState`.
A 16-block fixture checks all 32 cells/4,096 values and rejects a one-ULP
mutation. The future transport must schedule bounded decompression and sampling
away from the networking and main server threads before application.

That scheduling primitive is now implemented but remains unregistered.
`SeededLeafResultValidationExecutor` consumes the claim synchronously, then
performs bounded decode and server-owned cell validation on one daemon worker.
Reload advances an epoch before cancellation; disconnect disables the owner
before cancellation; successful application data is suppressed if either
boundary is crossed. Timeout/cancel completes the response future promptly but
keeps capacity occupied until the underlying invocation exits.

The server can now create a draft request with
`SeededLeafJobSpecRecorder.record(...)`: it runs the exact public `NoiseChunk`
interpolation traversal under recording, requires a registry-backed
`NoiseGeneratorSettings.OVERWORLD` holder, checks generator/clamped-noise
geometry, and returns the transcript plus sample count/timing. Generated 26.2
source confirms `NoiseGeneratorSettings.noiseSettings()` and
`NoiseSettings.clampToHeightAccessor(...)`; a clamped range may be smaller, but
must retain the configured horizontal/vertical noise sizes and remain within
the configured Y interval. The unregistered client
computer builds an unrelated fixed-public-dummy-seed `RandomState`, replays the
transcript through the shared sampler, and returns only claim/density/timing.
Its exact-capacity worker accounts a cancelled attempt until execution exits.
After server validation only, `RemoteDensityField.fromValidated(outcome, authority)` converts
the successful outcome into the same geometry/value carrier consumed by
`NoiseChunkRemoteDensityMixin`; it rechecks current authority generation/context
and no protocol-v2 fingerprint is synthesized.

The per-owner budget limits one owner to 100,000 transcript entries per running
server lifetime and survives datapack reload. The world-global budget also
survives process restart. These bound accidental cumulative exposure but are not
a leakage proof: related accounts are not aggregated and no safe transcript
count has been established cryptanalytically. Those questions and the absent
live transport/scheduler/application orchestration remain gates before protocol
version 3.

The transport-free orchestration and generation continuation are now
implemented, without a caller in the live pipeline. Recording/issuance runs on
one owned worker, decode/validation on its bounded worker, and the original
vanilla continuation on an explicitly supplied generation executor. A ready
offer is rechecked for connection/generation/deadline and one-shot use at
installation, and the installed field is cleared before downstream completion.
The same vanilla operation is called once whether the attempt supplies a field
or falls back. No `NoiseChunk` or `ChunkStatusTasks` target was changed.

Source recheck on 2026-09-05 confirmed that generated `NoiseSettings` is a record
whose direct constructor does not apply its codec guards; `create` checks the Y
range/alignment but not every remote geometry invariant. Consequently the
recorder now calls the canonical `SeededLeafJob.validateGeometry` before opening
a trace session or constructing a `NoiseChunk`. This rejects misaligned or
non-divisible geometry before any leaf traversal, while retaining exact valid
clamped slices. See `SEEDED_LEAF_ORCHESTRATION.md` for integration contracts.

## 19. Client result transmission thread

The trusted raw-seed client computes and encodes a result on its single bounded
worker, then returns to the render thread before calling Fabric's client play
networking API. Initial resource synchronization and large teleports can delay
that handoff even after density calculation has finished, so runtime evidence
must distinguish client compute/encode time from end-to-end RTT.

The implementation retains Fabric's render-thread handoff. Earlier failed
fixtures also tried worker-thread transmission, but their logs do not establish
where execution stalled; they are not proof that this API blocks the worker.
The
validation harness requires one successful result from each installed client
in a separate warm-up region before it opens a measured generation region. It
does not hide later render-thread delay, which remains part of RTT and
reliability.

## 20. Trusted-raw synchronous chunk waits

Generated 26.2 `ServerChunkCache.getChunk` and `getChunkFuture` invoke the
chunk cache's `MainThreadExecutor.managedBlock`. That executor pumps chunk
generation tasks, not the ordinary server play-payload handler queue. Waiting
there for a remote density while its result needs the server thread forms a
dependency cycle, broken previously only by the watchdog timeout.

The existing `ServerChunkCacheFixtureWaitMixin` now brackets both routes.
Trusted-raw admission is suspended under the same monitor as job registration;
pending jobs are cancelled into vanilla fallback without quarantining workers.
Callbacks execute outside the coordinator monitor. A nesting counter and
`finally` restore admission even when a nested vanilla wait throws. The public
fixture keeps its existing independent suspension. The 2026-09-20 complete
batch executed all Overworld trusted-raw scenarios successfully; cross-dimension
application exposed the separate owner-epoch defect described below. A final
all-dimension verification after corrections is still pending.

## 21. Dimension-change owner epoch

The accepted connection survives a vanilla dimension change, so invalidating its
cached results must rotate its application epoch, not remove it permanently.
The 2026-09-20 Nether evidence reached successful density validation but rejected
installation because the removed owner epoch could never match a new job key.
`invalidateOwner(owner, true)` now issues a new epoch only when one already
exists, removes that owner's cached/predicted work and demand, and leaves other
owners untouched. Disconnect/quarantine still remove the epoch. A focused
regression checks repeated transitions, the other owner, and no resurrection
after disconnect. Runtime verification after this fix remains pending.

The next batch (`validation-matrix-20260920-230807-000`) passed 264 tests in
58 suites and executed all performance cases in all three dimensions. Eight
correctness scenarios still lacked the required successful measured owner
application. Several completed their generation while demand retained a prior
position, or cancelled the only attempt during a synchronous chunk wait.
The resolved Fabric lifecycle source injects `START_SERVER_TICK` immediately
before `MinecraftServer.tickChildren`, and END at `tickServer`'s tail. Owner
demand is now refreshed at both boundaries, before level/chunk ticks and after
them, retaining immutable snapshots for background generation. This scheduling
change was subsequently covered by the selected runtime evidence recorded in
`TEST_RESULTS_LATEST.md`; local fallback remains intentional.

For the correctness harness, generated 26.2 `ForceLoadCommand` confirms the
`forceload add <from> <to>` column range and 256-chunk limit. The post-assistance
comparison completion uses 441 chunks per owner in four commands below that
limit; it does not alter performance
windows or permit another player to supply their computation.

The generated client `Options.processOptions` serializes bindings as `key_`
plus the key mapping's name, and `InputConstants` maps `key.keyboard.unknown`
to the unbound key. The scenario runner unbinds movement, jump, sneak, sprint,
attack and use in its newly created test profiles to isolate stationary
measurements from desktop input. User profiles and production defaults remain
untouched; scenario relocation is still performed by server commands.
`Options.dataFix` defaults a missing file version to zero. Modern key names
then enter the legacy integer-key migration and fail parsing. These generated
profiles therefore include `version:4903`, verified from the pinned 26.2 client
JAR's `version.json` (`world_version`); `Options.save` writes this data version.

## 22. Minecraft 26.3 synchronous wait and focused runtime comparison

Generated 26.3 `ServerChunkCache.getChunk` and `getChunkFuture` retain the two
`MainThreadExecutor.managedBlock(BooleanSupplier)` calls. The first 26.3
installed-client assisted run reached a server-issued job and client-side
computation/encoding of 98,304 density values, then timed out after 30 seconds
while a synchronous chunk request held the main thread. The 26.2 fixture wait
Mixin had been excluded from the 26.3 artifact with its unported public
transcript code, so trusted-raw admission was no longer suspended there.

`ServerChunkCacheRemoteWaitMixin263` now wraps both source-verified calls and
uses `RemoteWorldgenManager.duringSynchronousChunkWait` to cancel outstanding
attempts into local fallback before the wait. A 2026-09-24 Overworld
installed-client pair then completed with one required remote-applied chunk
matching vanilla and 962/962 shared NOISE digests matching. The assisted run
recorded 1,122 digests and the vanilla run 962; the full matrix comparator
reports the pair PASS and overall INCOMPLETE only because this deliberately
selected pair has no full `matrix-plan.json`. This does not verify Nether, End,
two owners, another loader, or performance. The 26.3 fixture profile uses
`version:5023`, read from its original client JAR `version.json`.

Forge `26.3-66.0.3` and NeoForge `26.3.0.13-beta` official MDK builds also
generated patched 26.3 source on 2026-09-24. Their `buildTerrain` and
`doFill` still sample final density into a `ScopedDensityBuffer`, and their
server chunk caches still synchronously `managedBlock` in the two retrieval
routes. Forge and NeoForge include other chunk patches around these calls;
the Fabric runtime comparison does not validate either loader's scheduling,
injection, networking, or final chunk output.
# 26.3 development scheduler note (2026-09-27)

No Minecraft internals or Mixin target changed in the parallel-worker update.
Generated 26.3 `RandomState` uses concurrent maps for noise/sampler lookup and
a lock for density-buffer pool access; `DensityFunctionCompiler` serializes
sampler compilation with `compileLock`. `SamplerContext.EMPTY_UNCACHED` has no
mutable cache cells and its global arena supplies per-call scoped buffers.
At the existing NOISE interception, direct player demand can use additional
owner-bound client slots after successful results, while prediction keeps one
slot free for direct demand. The global limit, server density installation,
vanilla completion, and local fallback path remain the same. The server result
decoder uses at most two bounded workers. See `REMOTE_PROTOCOL.md` for the
admission rule and `TEST_RESULTS_LATEST.md` for measured evidence.
Fabric's 26.3 `ClientChunkEvents.CHUNK_LOAD` reports a chunk already present in
`ClientLevel`; the benchmark-only listener records that receipt on the client
clock after a measured BEGIN chat message. It is an observation of delivery,
not a change to the server's NOISE stage or chunk installation.
## 2026-10-03 physical-server timing experiment

P uses the unchanged O/protocol9 fill path with ready-at-executor-start timing:
FULL/receipt medians improved2.75%/2.78%, but serverCPU increased4.42%.
Q configures the existing GenerationPrefetchQueue.ordered(..., lookahead32)
rotation: skip the nearest32 observed candidates per owner initially, then
retain those candidates at the end. Short queues keep at least four entries
before rotation. It does not create tickets or new world generation; dispatch
still obeys actual demand, owner epochs, deadlines and16/32 job windows.
Q completed1,802 matching terrain digests and a view32 pair: FULL-4.15%,
receipt-4.46%, CPU+4.02%. Limited improvement, no beta evidence.
