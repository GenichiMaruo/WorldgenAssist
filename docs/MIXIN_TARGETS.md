# Mixin Targets

Beta.2-dev.2 reuses the existing complete-terrain application hook on 26.3.
The Rust call sits in `CompleteTerrainSectionStates.prepare`, before section
preflight and application. The generated `Strategy` uses x, z, y in increasing
bit significance for a block index. `SimpleBitStorage` stores floor(64 / bits)
indices per long, starting at its low bits. The Rust parity test compares both
palette insertion order and every used long at the 4/5/6-bit transitions.

## Beta.1 two-client stability observations

The two unshipped client input hooks were used for the exploratory flight.
For each loader, the saved evidence covers 60 one-minute samples, same-world
restart and the subsequent saved-block and lighting reads. Beta.1's class and
Mixin entries matched the tested alpha.9 distribution on all three loaders.
[Beta.1 verification](releases/v0.1.0-beta.1+mc26.3-verification.md).

## Unshipped beta stability observations (updated 2026-11-10)

During the failed NeoForge return in 030617-533, the original client chunk
packet handler's completion markers placed both critical chunk receipts
401 ms after the player's survival mode message. The stand and target lie on
opposite sides of a chunk boundary. The unshipped probe can check each using
the existing client tick hook before ending creative flight.

ClientLevel.hasChunk itself always returns true in generated 26.2 and exact
26.3. Query the client chunk source instead: ChunkSource.hasChunk dispatches
getChunk(FULL,false), and ClientChunkCache returns null for an absent or
mismatched chunk. Only the corrected cache query measures live residency.

Both test clients recorded vanilla PauseScreen during Forge flight at minute
44 in run 014119-334. The test driver uses the original Screen.onClose on this
screen (generated 26.2 line 202, exact 26.3 line 208). These methods call
Minecraft.gui.setScreen(null). No new injection target is required.

BETA_STABILITY.md records primary26.2/exact26.3 source references. Test-only
Minecraft.tick TAIL / LocalPlayer.aiStep HEAD each require1. Hold Options.keyUp
before original input.tick; no physics cancellation or routing change. Original
abilities packet enables creative flight. Original survival bytes unchanged;
no production Mixin changes, no shipped probe. The first complete Fabric
run passed. In generated 26.2 Minecraft.pauseIfInactive (1441) and exact
26.3 (1454), an unfocused window can open a pause menu. Disable automatic
pausing for the two owned test clients; native in-game key mappings depend
on the active input context. See BETA_STABILITY.md for the Forge observation.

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

Dev2 adds native CLIENT-only NativeClientRequestConnectionMixin263 observation
at Connection.channelRead0 genericsFtw (only respawn suspend), channelInactive
HEAD/setupInboundProtocol HEAD revoke, and NativeClientRespawnRequestMixin263
at ClientPacketListener.handleRespawn TAIL. All require1, no cancellation or
counter changes; Forge packetLogger stays original. Primary26.2/exact26.3/both
native targets verified in native-ingress-source-review-20261009/findings.json.
Forge's existing client config and Neo's separate native_client config load
these; Fabric does not. Original generation/server result Mixins unchanged.
Dev2 build/runtime still UNRUN; completed batch checks actual client load and
post-measurement End/Overworld suspend/resume plus reconnect replacement for
both actors. No generation target change. See NATIVE_CLIENT_REQUEST_INGRESS.md.
Unshipped native receipt observer also observes handleRespawn TAIL/require1,
gated by WORLDGEN_ASSIST_NATIVE_LIFETIME_PROBE. Both actual client End callbacks
are acknowledged before returning. Original three shared input class bytes stay
equal to the successful Fabric probe; it is not a shipped Mixin.

Native batching033001-492 passes both native ALL25 gameplay/own-saved-light
gates on alpha9-dev1/native6 without generation/Mixin target changes. FULL paired
Forge+2.8553%/Neo+0.1877% is not a speedup. Primary26.2 then exact26.3/Forge/Neo
Connection.channelRead0 verifies shouldHandleMessage before genericsFtw;
channelInactive/setupInboundProtocol are lifetime boundaries. Forge's extra
packetLogger and original routing/counters must remain. Native custom payload
APIs dispatch before vanilla PacketUtils MAIN handoff. No new hook implemented
or verified yet; entry hashes in native-ingress-source-review-20261009/findings.json.
Publicalpha8 immutable; beta/full goal active.

Native batch031155 builds pass; Forge boots and completes3 measured regions,
then test-only dry-ground scan fails at location4. Repair stock post-measurement
teleport/receipt wait/interaction location only; native probe bytecode and all
game/Mixin targets unchanged. Observer retains repeat3 after END, so return to
disjoint location2 requires new receipts. Followup UNRUN; full scope in
NATIVE_REQUEST_BATCHING.md. No failed gameplay/speed proof reuse.

Native alpha.9-dev.1 request batching changes ONLY loader registration/senders/
client adapters, not game Mixins or targets. Pinned Forge addMain and Neo MAIN
payload APIs are recorded in NATIVE_REQUEST_BATCHING.md. Channel6/shared14;
same per-job worker handler and bounded shared codec. New runtime UNRUN.

Native input/receipt probe hooks now run successfully in BOTH Forge003009-312
and Neo022233-731 ordinary gameplay/saved-light pairs. Production targets/JARs
unchanged; packet receipt still does not prove rendering completion. Next
request-batching candidate changes loader transport,not generation Mixins;
see [native evidence](NATIVE_REQUEST_BATCHING.md).

Neo021910-947 stops at remote library extraction before any game/Mixin launch.
The new Neo-only directory-label repair changes no target or game class;
corrected runtime still UNRUN. Full failure/scope in TEST_RESULTS_LATEST.

## Native probe runtime checkpoint (2026-10-09)

Separate JAVA_21 native probe6B65D7D6... now passes Forge003009-312 all25
ordinary gameplay/saved-light steps; production hooks and publicalpha8 remain
unchanged. Neo004450-007 is interrupted before runtime; fresh remaining pair
UNRUN. Source-verified targets below are unchanged; see TEST_RESULTS_LATEST.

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


## Dev22 harness timing correction (followup UNRUN)

No production/Mixin change after183616-904:3builds pass,2publication tests exact
reuse;physical original premature safetycommand refuses before fixturecompletion.
Move command AFTER full Complete-CorrectnessRegion,not quiet NOISE prefix.
Next exact22source/current+retainedJAR/buildstep reuse,0build/JUnit reruns,
freshall3loader strict882/player checks and weakE/view32 comparison UNRUN.
See FIXTURE_PLAYER_FALL_DIAGNOSIS.md. Do not call timing failure a flight pass.

## Dev22 fixture player flight correction (verification UNRUN)

No additional Mixin target. Original26.2/26.3 ServerPlayer.onUpdateAbilities
sends original flying packet;Entity.setDeltaMovement public. Existing fixture
tick/movement suspension is server-only while clientphysics runs,likely cause
of saved deepY in BOTH original/assisted21worlds. Flying=true before original
teleport plus console-only postphase xyz/fullhealth/flying proof. Publication
Mixin/queue/dispatcher/test inputs unchanged,exact2test XML/hashreuse only;
fresh3builds/all3loader strict882+player checks UNRUN. See
FIXTURE_PLAYER_FALL_DIAGNOSIS.md;no ordinaryphysics/terrain change/newbeta claim.

## Dev.21 new original publication target (verification UNRUN)

ChunkStepPublicationMixin263 wraps exact descriptor
apply(Lnet/minecraft/world/level/chunk/status/WorldGenContext;Lnet/minecraft/util/StaticCache2D;Lnet/minecraft/world/level/chunk/ChunkAccess;)Ljava/util/concurrent/CompletableFuture;
Primary26.2 and exact Fabric/Forge/Neo26.3 sources all verify task.doWork before
status/profiler thenApply;26.3 Zone retained. Shared required defaultRequire1.
Only nonOFF exactNoiseBased Overworld FEATURES/INITIALIZE_LIGHT bind local
identity token/capture footprint;full ORIGINAL applied future signals release
after body completed. Cancellation-protected observercopy,nested/error restoration,
no duplicatedstatus/profiler. Otherstages/worlds/OFF original. See
STAGE_PUBLICATION_GUARD.md for source hashes,affected2methods/3builds/fresh3loader
strict882 pairs and SAME-JAR assistedoff/parallel speed comparison. ALL UNRUN.

## Dev.20 verification complete; next publication gap verified

Batch171927-610 succeeds:2methods,3builds,physical/both native ALL882 four-stage
fixtures equal. One worker is slower (paired FULL+12.6514%/receipt+12.5380%).
No new game target in dev20. Primary26.2 and exact Fabric/Forge/Neo26.3
ChunkStep.apply all call task.doWork THEN install completeChunkGeneration
thenApply. Queue body can finish before that installation;current synchronous
completion alone cannot guarantee persisted-status publication. Future fix must
retain original callback/profiler and ownership until original applied future,
including fixture replay. See GUARDED_FEATURE_EXPERIMENT.md. UNRUN below history.

## Dev.20 guarded worker (UNRUN; no new game target)

FeatureStageConfig.GUARDED uses one original-body worker and exactly the existing
parallel stock R8 FEATURES/point INITIALIZE_LIGHT predicate. Dispatcher hooks/
task bodies/futures/status-publication/owned async lifecycle remain unchanged.
All loader branches share common code;existing fixture targets/Neo selector
unchanged. TWO affected methods/three builds/fresh physical/native strict882
pairs plus same-JAR2-versus1-worker performance are UNRUN. See experiment doc.

## Saved lighting source diagnosis completed (no new Mixin)

Primary26.2/target26.3 ChunkSkyLightSources.fillFrom uses original dampening/
occlusion edges for direct vertical source height. SkyLightEngine propagation
uses LightEngine.getOpacity=max(1,dampening); only vertical sources may be15.
Offline metadata counts saved15 below original source height,retains raw-array
presence/own blocks/six neighbors. Original propagation/reader unchanged; no
production target added.164020-135 retains original20SKY failure;12 saved15
below source83/other heights are real own-block inconsistencies,not proven
historical source timing. Both old candidate0. Current-dev19 performance-only
off/parallel164636-518 completes,uses existing original FEATURES/INIT hooks and
R8/point footprints unchanged:FULL-4.9954%/receipt-4.8922% (3/3faster),CPU+
1.7530%/tickp95+5.0281%(3/3higher),allactualfootprintconflicts0. Offline89698
JFR/coverage completes;no clear coverage gain. No new live light/native parity
proof. See diagnosis document. WorldGenRegion.getBlockEntity may materialize/
install a block entity and getHeight may prime an absent heightmap;nominal
read/read overlap alone does NOT justify reducing R8. Shared StructureStart
pieces/afterPlace are mutable too. Nextone-worker regional option unimplemented.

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


## Dev.18 BIOMES wrapper (verified source; runtime UNRUN)

ChunkStatusTasks.generateBiomes(WorldGenContext,ChunkStep,StaticCache2D,
ChunkAccess):CompletableFuture<ChunkAccess> is newly wrapped for optional
ready-only validated center reuse. Generated primary26.2/Fabric26.3 and exact
Forge66.0.3/Neo26.3.0.13-beta confirm this descriptor and original delegation.
Exact26.3 ChunkGenerator.createBiomes uses original background createBiomes
executor. ChunkAccess.fillBiomesFromNoise(BiomeResolver) visits generation-height
sections; LevelChunkSection.fillBiomesFromNoise(BiomeResolver,int,int,int)
recreates original biome container,loops x/y/z,replaces only biomes. Primary26.2
requires Climate.Sampler and is not copied into26.3. Original NoiseBased
decorateBiomeResolver applies Blender/retrogen; new path excludes both.
PalettedContainer.forEachInPalette includes unused entries,recreate uses entry0.
Use stock fresh PLAINS target/private ALL-section preflight/original live filler,
not imported containers/copied generation. Original ChunkStep publishes status
after future completion. All runtime/7+1 methods/3builds/performance UNRUN;
see EARLY_BIOMES_EXPERIMENT.md. Protocol13,defaultOFF,publicalpha7 unchanged.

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

Additional verified source26.2/26.3: ProtoChunk.getNoiseBiome overrides inherited
getter,throws before generated BIOMES then delegates to ChunkAccess. Exact-class
fast path ALSO requires status>=BIOMES; otherwise original getter. Initial gate
204952-833 failed the new fixture's missing status,not production runtime. Same
method now sets status and verifies EMPTY rejection; repaired batch pending.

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

## Dev.13 authoritative peer-biome choice (no game target change), UNRUN

Existing terrain wrapper still calls RemoteDensityField.prepareCompleteTerrain
before any mutation and falls back only on preflight rejection. Internal
CompleteTerrainApplicator now receives original TerrainDensityResult,selects
one exact original peer payload by existing authoritative3x3 biome hash before
writes. No game descriptors/new Mixins/threads/generator change; original
section locks/heightmaps/postprocessing and no postwrite retry remain. Local
alternatives require equal terrain and both current epochs,never decode from
wire. Two affected tests/3builds/Fabric correctness/view32 pair all UNRUN.

## Interleaved probe194623-235 result / recovery proposal

All4 original-code cache/carver history probes match; no cause witness. Proposed
peer-biome alternative uses existing prewrite server3x3 biome hash validation,
not a new game target. Keep both exact payloads locally,choose matching digest,
otherwise reject before writes; no normalized digest/new wire authority or
relaxed original game ownership. Candidate not implemented or verified.

## Dev.12 diagnostic verification193053-041

One affected method/Fabric build/ordinary runtime and offline7822 capture/3574
server-pair comparisons passed; no mismatch reproduction or generation fix.
New analysis-only cache-carvers profile combines the existing original
ChunkGenerator.doCreateBiomes reflection with BiomeSource.createUncachedResolver
and source-verified dx-outer/dz-inner17x17 quartY0 query order between81 jobs.
Actual carving/surface and all Mixins unchanged. Profile UNRUN; no β proof.

## Dev.12 diagnostic overload (no new game target)

PrivateTerrainComputer adds optional client probe at immutable result extraction
while all private9-chunk biome inputs are still owned. Existing server entry
point invokes unchanged original methods with null probe. No Mixin,descriptor,
thread handoff or biome selection change. Public-region fixture writes only on
existing client compute workers,defaultfalse,bounded4096pairs/512MiB. Exact
offline digest/voxel/pair inspector added; actual runtime mismatch unexplained.
180713 original-code new-coordinate biome/carver history probe found no witness.
Dev.12 targeted runtime/build/probe test pending.

## Dev.11 ordinary mismatch checkpoint

174932-834 confirms biome-digest-only peer disagreement at-2051,3027; all
actual terrain blocks/WG heights/ordered offsets equal. No new Mixin or
generation change. Analysis-only existing reflection target remains original
ChunkGenerator.doCreateBiomes(Blender,RandomState,ChunkAccess)V, now selectable
at either known public failure coordinate. Runtime cause remains unproved.

## Dev.11 diagnostic capture (UNRUN; no game target change)

174130-580 original failed-window biome and17x17carver input histories all equal.
No relevant tie witness. New default-off PublicPeerProbe called only after
private complete compute,on existing client worker,exact public seed/coordinate,
bounded16 original result/request pairs. No Mixin/algorithm/source-target change.
One new method/Fabric build/single public32 capture batch unrun. Native unbuilt.

## Biome-history source probe173832-248 / carver extension

Original synthetic tie reproduced; real9-chunk failed-window voxels/digest match
all4 histories. No cause witness. Helper extension follows original target26.3
NoiseBasedChunkGenerator.generateCarvers dx/dz=-8..8 and helper biome query
quart(minBlockX),quartY0,quart(minBlockZ); public ChunkGenerator.
getBiomeGenerationSettings returns the original ordered carver holders. UNRUN;
no Mixin or production change and no copied carver generation.

## Dev.10 diagnostic result and narrow original biome-history helper

172225-719 passes modified1method/Fabric build/same ordinary32 reproduction;
quarantine/difference0,not reproduction or generation fix. New analysis-only
helper reflects exact ChunkGenerator.doCreateBiomes(Blender,RandomState,
ChunkAccess)V,verified target26.3 private implementation used by existing
PrivateBiomeInvoker263; retains original createResolverForChunk/bulk sampler/
fillBiomesFromNoise and buffer-pool lifecycle. No new Mixin. Four warm/order
histories compare exact9-chunk failed-coordinate biome window; UNRUN.

## Dev.10 failure diagnosis (UNRUN; no Mixin change)

Actual dev.9 ordinary peer mismatch170117-117 at-2012,3041 quarantines both,
blocks further performance conditions. Failure-only component logging added,
same exact comparison/domain checks/quarantine. One existing method/Fabric
build/single32 reproduction unrun. No new targets or biome-selection changes.
Primary26.2/target26.3 Climate.RTree.lastResult is ThreadLocal; search initializes
candidate from previous leaf and SubTree.search uses strict minDistance greater
than child/leaf distances,retaining ties. Lookup-history dependence is a source
fact,not proof it caused this failure. Feature indirect light reads exist in
MushroomBlock/CropBlock.canSurvive through WorldGenRegion's level light engine;
direct feature-call scan alone cannot justify reduced conflict footprints.

## Ordinary offline checkpoint165556-107 (not a runtime target change)

Reader method passes; parallel/assisted each match every10,649,600 light value
on50interior chunks/162halo. Original20SKY differences/Y80..82,two adjacent
chunks,BLOCK0 keep overall gate failed. No new Mixins/JAR/production change.
Reverse-order performance coordinator implemented,UNRUN; includes existing
original+remote path. Ordinary differences/native/repro gaps remain explicit.

## Offline ordinary lighting inspection (implemented, UNTESTED)

165307-729 passed reader1 but all ordinary checks failed SKY due to omitted
allocated zero-layer semantics. Original SerializableChunkData.copyOf excludes
isEmpty layers. Saved reader now restores zero only at originally allocated
geometry nodes,using recomputed storage's node presence,never values. Present
raw bytes override those zero layers. Existing test adds omission coverage;
new batch pending. This corrects analysis only,not production or saved evidence.

No new Mixin/production target. Primary26.2 and target26.3 original protected
SkyLightSectionStorage.getLightValue/onNodeAdded and BlockLightSectionStorage.
getLightValue read raw cloned saved DataLayers with original missing-section
semantics; original LayerLightSectionStorage.swapSectionMap publishes the view
without propagation or repair. Sky top metadata is built by original onNodeAdded.
Private ProtoChunks decode original PalettedContainer block-state codecs and
original LevelChunkSection counts; original initializeLightSources and
LevelLightEngine updateSectionStatus/setLightEnabled/propagateLightSources/
runLightUpdates reconstruct expected light only. One unconditional update pass
publishes original sky-filled layers even if hasLightWork is initially false.
Two chunks of halo isolate the50 interior targets; unknown exterior original
LightEngine uses BEDROCK. This narrow offline invariant is untested and does not
replace strict882 fixture comparisons/native ordinary gameplay evidence.

## AH dev.9 runtime checkpoint COMPLETE (not beta)

Gate155345-461 exited0 with exact dev.9 JARs/production inputs from142412-768.
Ten affected methods/three builds and physical/Forge strict882 four-stage parity
retain original identity. Fresh Neo assisted passes every882 noise/decoration/
structures/light, actual100/100/200 canonical hook and1254 nonconflicting pairs.
All three ordinary view32 modes complete without fixtures,Mixin errors or failed
tasks/timeouts. Combined paired FULL-16.33%/receipt-15.35%/CPU-20.63%;parallel
alone slower. No source/target change for coordinator weight fix. Ordinary
mixed-stage final lighting and reverse-order/source-identical remote-on off-
feature control remain beta gaps; controlled fixture is not that proof.

## Historical dev.9 partial target verification (superseded)

Gate142412-768 passes10methods/3builds, physical/Forge strict882 four-stage
parity and Neo original runtime. Actual Neo hook marker shows100/100/200,
matching pinned loader datamap JSON. Coordinator's1/1/2 expectation failed;
only coordinator changed for restricted exact-input/JAR resume. Native Neo
assisted/parity and ordinary performance still pending; no new Mixin target.

Neo-only MonsterRoomFixtureMixin263 targets
net.neoforged.neoforge.common.MonsterRoomHooks.getRandomMonsterRoomMob
(Lnet/minecraft/util/RandomSource;)Lnet/minecraft/world/entity/EntityType; with
WrapMethod; class remap=false (loader-owned symbol), private static shadow
monsterRoomMobs. Registered separate worldgen_assist.neoforge.mixins.json in
Neo mods.toml, defaultRequire1. Absent from Fabric/Forge artifacts.
Installed Neo API source MonsterRoomHooks25..28 builds original list directly
from registry datamap entrySet,37..38 selects using supplied RNG. Generated Neo
MonsterRoomFeature.randomEntityId130..131 delegates hook; primary26.2 129..130,
Fabric26.3 128..129 use fixed MOBS array; Forge130..131 delegates DungeonHooks,
whose default WeightedList builder16 has explicit order (selection81).
Generated WeightedList.getRandom
one nextInt(totalWeight),unwrap preserves Weighted entries. Dev.9 fixture-only
sorted-id helper preserves original entries/weights and selector/random calls.
ThreadLocal current scoped feature level exists only during original invocation,
cleared in finally; original hook outside active public-seed fixture. Cached
ordering invalidates on original list identity replacement/reload. Actual marker
and10 affected methods/native parity require gate; completed scope above.
Dev.8 Neo real spawner-id10 differences remain failed evidence, not normalized.

## Historical dev.8 implementation-time targets (superseded)

## AH dev.8 ownership/fixture changes (implemented, UNTESTED)

No new Mixin targets. Retain dev.7 initializeLight wrapper and optional native
Entity.setPosRaw call wrapper. Existing buildTerrain wrapper coordinates its
already-original body future through explicit fixture-only terrain barrier
before original NOISE diagnostic/status callbacks. All1682 demanded terrain
bodies finish before1458 FEATURES; scoped initialization delegates only after
all1458 feature futures finish. Original methods/futures remain, performance
forbids fixture controls. Expected counts verified from dev.7 actual logs and
stock target ChunkPyramid FULL terrain accumulatedradius2/FORCED FULLradius2.
Production queue now separates executing permits<=2 from bounded async owned
footprints<=128. Completion publication-before-release retained. Nine affected
methods only; all dev.8 runtime/build proof UNRUN.
Dev.7 strict light25/intermediate decoration2 differences remain failed. Saved
block/final-heightmaps all882 equal is narrower proof, not light normalization.

## Historical dev.7 implementation-time targets (superseded)

## AH dev.7 native fixture load and light initialization (implemented, UNTESTED)

NativeEntityFeatureFixtureMixin263 wraps Entity.setPosRaw(DDD)V's invocation
Level.getChunk(II)LevelChunk, discarded return, only active named fixture
ServerPlayers. Generated Forge3963..3993 (call3991),Neo3958..3987(call3985)
add this synchronous FULL side effect even on unchanged positions. Primary26.2
3794..3819/Fabric26.3 3917..3942 lack it; require0 intentionally permits absence.
Root/Forge registration,Neo usesroot. Guard entire active fixture,including
connection-tick absSnapTo, not just first teleport. Ordinary entities/movement
and default fixturefalse call original. Dev.6 Forge crash retained at
test-artifacts/port26.3-forge-installed/server/crash-reports/crash-2026-10-05_12.56.19-server.txt.

ChunkStatusTasksMixin additionally WrapMethod initializeLight with same
WorldGenContext/ChunkStep/StaticCache2D/ChunkAccess arguments and CF return as
generateFeatures. Source:primary26.2 142(scan146/engine147),Fabric26.3
146(scan150/engine151),Forge/Neo157(scan161/engine162). Both generation and
loading pyramids call it:primary38/52,target loaders30/42. Original body/future
unchanged; original ThreadedLevelLightEngine PRE/POST scheduling retained.
Owned queue coordinates point initialization withR8 feature footprint through
async completion and stage callbacks. Both stock layers radius1 require18
reservation. Unexpected geometry globalserial. No runtime proof for dev.7yet.
Dev.6 nine methods/builds/four physical fixtures and882 parity passed; native
failed on positioning before arm, performance unrun. Light parity is new/unrun.

## Historical dev.6 implementation-time targets (superseded)

## AH dev.6 shared position/collision helper (implemented, UNTESTED)

ServerMoveFeatureFixtureMixin263 now targets
ServerGamePacketListenerImpl.handlePlayerPositionChange(DDDFFZZ)V HEAD instead
of public handleMovePlayer. Verified helper Fabric1102,Forge1116,Neo1136;
callers movement Fabric1087/Forge1101/Neo1121 and teleport acknowledgement
Fabric562/Forge570/Neo590. Both callers already perform original PacketUtils
thread checks and invalid-value/id checks;do not cancel the acknowledgement or
its thread handoff. This private helper itself is synchronous on server thread.
Primary26.2 acknowledgement527 lacks this helper/position flow; do not backport
target assumptions. Dev.5 first public-only guard missed ack collision wait:
original complete but main tick27,980ms,only one pause marker;strict gate failed.
Dev.6 helper and retained ServerPlayer.tick/doTick targets require fresh runtime
on all loaders. Default fixturefalse,exact named two/publicseed/stock geometry
scope and completion/failure/close release remain. No extra test methods,9 total.

## AH dev.5 explicit fixture player pause (implemented, UNTESTED)

ServerPlayerFeatureFixtureMixin263 injects tick/doTick HEAD,cancellable only for
the two named public-seed fixture participants while1250 SPAWN completions await.
Verified primary26.2 574/641,Fabric26.3 581/651,Forge588/658,Neo598/668.
ServerMoveFeatureFixtureMixin263 injects handleMovePlayer(ServerboundMovePlayerPacket)
HEAD;original PacketUtils.ensureRunningOnSameThread(packet,this,player.level())
retained before cancellation,so no fixture map/world access on network thread.
Verified handler primary1050,Fabric1062,Forge1076,Neo1096;public player field
primary239,all targets242. Original GamePacketListener.tick and keepConnectionAlive
not canceled:primary293/300/318(player.doTick),all targets301/308/327.
TickRateManager.isEntityFrozen excludes Player;ordinary world freeze alone does
not prevent player collision FULL waits. Registration root/Forge (Neo usesroot).
No player pause with default startup fixture flagfalse or after completion/failure/
close;performance forbids fixture controls. Nine affected methods include pause
lifetime in existing fixture tests. All new targets runtime/build UNRUN.
Dev.4 serial strict882 noise/decoration/saved structures passed;parallel fixture
main tick blocked31,247ms and clients timed out,so that runner failed. No native
or AH speed evidence. Historical source/runtime identities below remain original.

## AH dev.4 completion and fixture placement source findings (UNTESTED)

No additional Mixin targets. Original ChunkStep.apply thenApply and persisted
status update: primary26.2 lines24/32,Fabric26.3 29/38,Forge31/40,Neo31/40.
ProtoChunk.setBlockState selects getPersistedStatus().heightmapsAfter():
primary147,all target146. Owned queue must publish original completion callbacks
before allowing a conflicting feature body to observe stage-dependent state.
Original async body ownership/no retry/defaultoff unchanged.
ServerPlayer.teleportTo(ServerLevel,double,double,double,Set<Relative>,float,
float,boolean) and setGameMode(GameType):primary1675/1730,Fabric1727/1782,
Forge1769/1824,Neo1824/1870. PlayerList.getPlayers primary814,Fabric818,
Forge841,Neo849;Entity.getScoreboardName primary3256,Fabric3370,Forge3405,
Neo3407. Original /tp's extra victim.setOnGround(true):primary239,Fabric235,
Forge256,Neo261. Supporting-block collision reads can reach original FULL
ServerChunkCache.getChunk/managedBlock (Fabric162/163). Explicit fixture uses
original player teleport operation with exact named two-owner/public-seed scope,
actual coordinate/creative checks before882 existing test tickets. Ordinary
teleport command/gameplay unchanged. All dev.4 runtime/build findings UNRUN.
Dev.3 fresh physical constructor/wrappers ran; strict parallel882 parity passed
once,serial2 intermediate height/terrain differences and assisted harness failed.
Native targets and ordinary performance remain unverified.

## AH dev.3 diagnostic fixture targets (implemented, UNTESTED)

CommandsFeatureFixtureMixin263 injects Commands constructor TAIL,registering
only when explicit fixture flag is set. Constructor is
(Commands.CommandSelection,CommandBuildContext);getDispatcher() returns the
public original brigadier dispatcher. Primary26.2 lines190/458;26.3 Fabric192/
462,Forge192/477,Neo192/475. CommandSourceStack.getEntity/getServer verified:
primary390/422,Fabric399/431,Forge398/430,Neo388/420. Nonentity source plus
original owner permission required. No ordinary client command registration.
ChunkMap scheduler wrapper now captures original OFF scheduler only for fixture;
enabled replacement retains production behavior. ChunkStatusTasksMixin wraps
original generateSpawn (same arguments/future on all26.3 loaders),holding the
fixture scoped original operation until all snapshot coverage is ready. Existing
HEAD diagnostics skip only snapshots already captured by that fixture. No
copied generation body. Fabric/Forge/Neo stopped callbacks close fixture state.

Original ServerChunkCache.updateChunkForced delegates TicketStorage without
synchronous FULL wait: primary514,targetFabric504/Forge509/Neo509.
TicketStorage.updateChunkForced primary383/Fabric383/Forge383/Neo393 uses
ChunkMap.FORCED_TICKET_LEVEL (all126),ENTITY_TICKING level31. ServerLevel
setChunkForced synchronously calls getChunk after ticket update and cannot arm
the multi-chunk barrier. ServerTickRateManager.setFrozen all28 calls original
tick state publication. Actual fixture checks isFrozen,not configuration alone.
Default fixture off,seed8675309/exact stockOverworld/geometry gates; no production
extra tickets. Native source/Mixin runtime and dev.3 fixture are UNRUN.

## AH dev.2 runtime outcome

All four physical constructors/wrappers ran; strict decoration parity failed
even serial (284/882). Other components and saved structures matched. Generated
source checks/builds are insufficient proof;native/runtime/performance remain
unproved. Historical UNRUN text below was the preexecution checkpoint.

## AH feature scheduling targets (alpha.8-dev.2/protocol12; enabled runtime UNRUN)

ChunkMapFeatureSchedulerMixin263 wraps NEW ChunkTaskDispatcher in ChunkMap's
constructor,whose source-verified args are TaskScheduler and Executor:
`(Lnet/minecraft/util/thread/TaskScheduler;Ljava/util/concurrent/Executor;)V`.
Capture constructor's unique ServerLevel and ChunkGenerator arguments via
Local(argsOnly=true),verified all three source constructors. Replace only
scheduler.name()==worldgen for exact Overworld noise generators,close the still-empty original queue;
light remains on its original executor. Registered root/Forge lists (Neo uses
root). ChunkStatusTasksMixin wraps source-verified generateFeatures and injects
at generateSpawn HEAD for optional final-decoration diagnostics. Both have the
same WorldGenContext/ChunkStep/StaticCache2D/ChunkAccess arguments and future
return on all three generated26.3 loaders. Original task bodies are retained.
Dev.1 three builds and original/off runtime passed,but constructor replacement
and changed enabled runtime ordering are UNTESTED;
source verification alone is not Mixin/runtime proof. Existing AG tests do not
cover these targets. Harness is complete; run the single affected feature gate.

Read primary26.2 ChunkMap190 and ChunkStatusTasks126 as baseline; target26.3
wrapping retains the actual version's body (including26.2/26.3 heightmap
priming difference). Fabric lifecycle4.1.9 MinecraftServerMixin72/74 injects
SERVER_STOPPED at stopServer TAIL. Native generated MinecraftServer invokes
handleServerStopped after stopServer: Forge796/NeoForge793,in finally. Saved
structure diagnostics additionally require clean exit/nonempty completion and
all required coordinates; an event alone does not prove successful saving.

## Pre-AH candidate FEATURES boundary (2026-10-05; then not registered)

All three generated26.3 sources contain static
ChunkStatusTasks.generateFeatures(WorldGenContext,ChunkStep,StaticCache2D,
ChunkAccess):CompletableFuture,erased descriptor
`(Lnet/minecraft/world/level/chunk/status/WorldGenContext;Lnet/minecraft/world/level/chunk/status/ChunkStep;Lnet/minecraft/util/StaticCache2D;Lnet/minecraft/world/level/chunk/ChunkAccess;)Ljava/util/concurrent/CompletableFuture;`.
Fabric source line133,Forge/NeoForge144. Original body constructs WorldGenRegion,
calls original decoration synchronously,then border ticks and completedFuture.
ChunkMap189/192 and ChunkTaskDispatcher88-92 confirm its consecutive dispatcher.
This is a source-verified candidate only; no Mixin is registered for this change.
Any future wrapper must retain original task body,completion/failure/dependency
semantics and coordinated fallback. Native hooks/custom decoration cannot be
assumed safe. Neighbor write radius1 is not the whole shared-state footprint.
See WORLDGEN_PIPELINE.md and FEATURE_PIPELINE_EXPERIMENT.md before implementing.

## AG shaping accessor verified (dev.16/protocol12)

Seven affected methods/three builds/Fabric gate225828-933 and fresh native
gate232706-494 completed. Actual shaped terrain applied and matched vanilla:
Fabric96 shared-region applications,Forge15/NeoForge13 in-workload applications.
Accessor field descriptors work on all three runtimes; generated target-version
source remains primary authority,including NeoForge's actual modified rigids.
No subclass/custom-generator compatibility is implied. See TEST_RESULTS_LATEST
for source/JAR identities. Following unrun notes retain implementation chronology.

## AG shaping accessor implementation-time findings

AG dev.16/protocol12 registers TerrainBeardifierAccessor263 in root/Forge lists
(NeoForge consumes root). Targets pieces:Ljava/util/List;,junctions:Ljava/util/List;,
affectedBox:Lnet/minecraft/world/level/levelgen/structure/BoundingBox;.
Fabric/Forge private fields and NeoForge protected pieces/junctions share these
descriptors. Source is in generated26.3 jars,inspected under
.gradle/source-inspect-26.3/{fabric,forge,neoforge}. Capture actual output,
including NeoForge PieceBeardifierModifier traversal; no copied traversal or
sampler math. Reconstructed original Beardifier(List,List,BoundingBox) consumes
ordered Rigid box/adjustment/ground delta and JigsawJunction sourceXYZ only;
deltaY/projection do not affect its sampled values. Final applicator compares
fresh actual shaping before any write. All AG gates are UNRUN; AF is the last
verified code. Older proposed/unimplemented paragraphs describe earlier states.

AF dev.15/protocol11 three builds/Fabric1,824 matching digests completed,using
the unchanged original private invokers/locks. No native complete/peer runtime
yet. Proposed structure-shape support is NOT registered or implemented:
generated Fabric/Forge26.3 Beardifier private pieces:List,junctions:List,
affectedBox:BoundingBox;NeoForge pieces/junctions protected,same descriptors.
All three have public(List,List,BoundingBox) constructor and consume ordered
rigids/junctions and exact affected bounds. NeoForge traversal includes its
PieceBeardifierModifier hook; capture original output rather than copy traversal.
Any future accessor/transport/private sampler/applicator change requires fresh
affected validation. Current AF performance is modest,not beta.

## AF peer verification (dev.15/protocol11; unrun)

No new Minecraft symbol, descriptor, Mixin or executor. Existing generated26.3
private biome/fill/surface/carver invokers and original buildTerrain section
locks remain. Only server orchestration adds distinct secondary assignments,
whole immutable comparison and process-local dual-epoch approval. Cache/field
and final applicator preflight reject stale approvals before writing. Default
server audits remain1/8; explicit peer verification has separate1/64 full-audit
policy plus two-owner whole agreement. New tests/builds/runtime are unrun.


AE three builds and Fabric1,803 matching format2 digests completed. No new
Minecraft target; native complete runtime remains unverified. Same-region
physical speed did not improve reliably. Current evidence is TEST_RESULTS_LATEST.

## AE preparation scheduling (dev.14/protocol11; unverified)

No Minecraft symbol, Mixin target or game threading change. Only constant
unaudited validators bypass the CPU preparation executor; original biome/terrain
invokers remain on owned computing workers, including independent server audits.
AD three builds/Fabric1,813 matching format2 digests passed. Fresh AE builds/
runtime and native complete runtime are unrun. Earlier unrun headings below
describe implementation-time checkpoints; current evidence is TEST_RESULTS_LATEST.

## AE preparation scheduling (dev.14/protocol11; unverified)

No Minecraft symbol, Mixin target or game threading change. Only constant
unaudited validators bypass the CPU preparation executor; original biome/terrain
invokers remain on owned computing workers, including independent server audits.
AD three builds/Fabric1,813 matching format2 digests passed. Fresh AE builds/
runtime and native complete runtime are unrun. Earlier unrun headings below
describe implementation-time checkpoints; current evidence is TEST_RESULTS_LATEST.

## AD private cache capacity (dev.13/protocol11; unverified)

No new game call/Mixin/thread assumption. Same source-verified original
biome invoker and LevelChunkSection.copy(); only private LRU capacity64->512.
AC six affected methods/three builds/Fabric1,792 matching format2 digests
passed. AD fresh builds/runtime pending; native complete runtime is unrun.

## AC private biome reuse (dev.12/protocol11; unverified)

No new Mixin or game executor. Generated26.3 Fabric/Forge/NeoForge
LevelChunkSection.copy()->LevelChunkSection copies counts and both states.copy()
and biomes.copy(). Private BIOMES-only canonical chunks stay inside a bounded
owned cache; a fresh private ProtoChunk receives copied center sections before
original fill/surface/carver invocations. Neighbor private biome inputs stay
read-only. Geometry and generator/RandomState identity invalidate private cache.
Server audit computers are reused only on its existing single owned validation
executor; authority/cache context keys and lifecycle cleanup remain. AC builds/
runtime have not run, and native complete runtime remains unverified.

## AA complete-terrain prototype (registered, not tested)

New PrivateBiomeInvoker263 targets ChunkGenerator's private doCreateBiomes
(Blender,RandomState,ChunkAccess)->void, calling original bulk climate sampling.
New PrivateTerrainInvoker263 targets NoiseBasedChunkGenerator private doFill
(NoiseChunk,ChunkAccess)->void; buildSurface(ChunkAccess,NoiseChunk,RandomState,
BiomeManager,Set<Holder<Biome>>,MaterialRule)->void; generateCarvers(ChunkAccess,
Blender,NoiseChunk,RandomState,BiomeManager,WorldGenRegion,MaterialRule)->void.
Fabric generated26.3 and generated Forge/NeoForge NoiseBasedChunkGenerator
signatures/bodies were inspected; no external task/executor used by invokers.
ChunkGenerator's inherited biome invoker was also verified against Forge's
injected sources and NeoForge mergeWithSources_82bbfb7209337ea68495df6c834fa0741881eac3.
Both root/Forge Mixin lists register these interfaces; NeoForge consumes root.
NoiseBasedChunkGenerator is final: interface checks go through Object before
Mixin transformation. Invoker mixins contain only abstract annotated methods.
Existing buildTerrain supplyAsync wrapper now runs a guarded complete applicator
inside the existing execution-time remote scope. Eligibility/allocations precede
writes; application exceptions propagate, never retry partially modified chunks.
AA alpha.7-dev.10/protocol10 passed three builds and fresh Fabric parity1,802
shared format2 digests/zero mismatch with actual complete applications. No fresh
native complete runtime. AB dev.11 changes only manager branch selection for
explicit overlap: existing bounded asynchronous awaiting followed by the same
source-verified original buildTerrain/executor/scope. No new game target or
thread assumption. AB five wait methods/three builds/1,802 matching Fabric
digests and physical batch passed; no native complete runtime. Z/AA evidence
stays separate.

## Z capacity-aware refill (alpha.7-dev.9/protocol9)

No new or changed game symbol, Mixin target, packet or execution thread.
Only server manager/coordinator/worker metadata capacity hints change. The
same source-verified schedule/wrapRunnable dispatcher and original buildTerrain
locks/runnable remain. X targeted native parity retains its exact artifact
identity; Z tests/builds/physical parity/performance pending.

## V existing task claims (alpha.7-dev.7/protocol9)

ChunkGenerationTaskHintsMixin263 implements a read-only visitor using verified
26.3 ChunkGenerationTask fields: private final ChunkPos pos, private final
StaticCache2D<GenerationChunkHolder> cache, public final ChunkStatus targetStatus,
private volatile boolean markedForCancellation. Same fields in Fabric generated
source, Forge injected-sources and NeoForge mergeWithSources. No method is
cancelled/wrapped. The existing ChunkMap RETURN hook calls the visitor; it reads
only cache.get within the same GENERATION_PYRAMID accumulated TERRAIN radius
that scheduleLayer uses. ChunkStep returns0 for its own status; FULL accumulates
radius2 via FEATURES/LIGHT requirements. StaticCache2D.get reads its preclaimed
array without acquiring/loading. Cancellation and persisted/owner gates exclude
ineligible hints. Root and Forge Mixin lists include the new implementation;
NeoForge consumes root list. All three builds passed; Fabric runtime verified
actual dependency-origin dispatch and1,802 matching terrain digests. Native
runtime completed targeted two-owner Overworld parity with actual dependency
dispatch: Forge1,971/NeoForge1,954 shared digests,zero mismatch. Forge runtime
reused with original input/JAR identity and fresh marker-scoped comparison;
NeoForge runtime fresh. No broad native matrix or native performance claim.

## T early task observation (alpha.7-dev.6/protocol9)

Generated26.3 ChunkMap.scheduleGenerationTask at Fabric646 / Forge656 /
NeoForge656 has descriptor
`(Lnet/minecraft/world/level/chunk/status/ChunkStatus;Lnet/minecraft/world/level/ChunkPos;)Lnet/minecraft/server/level/ChunkGenerationTask;`.
It creates the task, appends it to pendingGenerationTasks and returns; runGenerationTasks
dispatches it later. The existing ChunkMapLoadOpportunityMixin263 adds RETURN
observation only, without cancellation or return replacement. worldGenContext
is the same final field in all three sources. getCenter returns the already
claimed center holder; its getPersistedStatus only reads the completed EMPTY
future and returns null before load completes. No new load/ticket/wait is added.
Known TERRAIN is excluded; final actual-stage eligibility remains authoritative.
Forge injected-sources and NeoForge mergeWithSources extraction verified the
same method and semantics. Three builds passed; Fabric runtime exercised actual
task-hint dispatch and1,802 matching terrain digests. Native runtime unverified.

## S scheduling entry (alpha.7-dev.5/protocol9)

Same verified26.3 buildTerrain supplyAsync(Supplier,Executor) WrapOperation in
all three loaders; only the server-owned executor gets an availability callback.
No game method/field target added. Existing ChunkAccessRemoteDensityMixin's
own synchronized opportunity field adds a non-consuming getter. Selection is
metadata; original runnable and dependency/section locks stay untouched. Context
and geometry are still checked by original execution-time claim before writes.
COOPERATIVE alone enables bounded READY/LOCAL/PENDING priority and max8 bypasses;
LOCAL mode preserves FIFO. Three builds passed; actual Fabric runtime exercised
385 reorderings and1,792 matching terrain digests. Native runtime unverified.

## R preserves O's targets (alpha.7-dev.4, protocol9)

No new Mixin target. Server fill helper uses generated26.3 Heightmap.update's
firstAvailable-2 early-out; cache threshold per column and refresh only after a
successful update. AIR decisions are never written or postprocessed by vanilla
doFill. R skips those iterations while retaining original non-AIR section writes
and counts. Private result storage changes no game symbol. Validation/build and
actual two-owner terrain digest comparison are pending for the new exact JAR.

## Candidate O: one guarded fill entry (alpha.7-dev.3, protocol9)

Generated26.3 Fabric doFill at391 and Forge at407 / NeoForge at403 have the
same descriptor `(NoiseChunk,ChunkAccess)V` and the same z/x/descending-y loop.
NoiseBasedChunkGeneratorMixin shadows the final Holder<NoiseGeneratorSettings>
and wraps doFill once. Only the explicitly allowed verified decision kind can
call TerrainDecisionFiller; contextMatched from the constructor sampler hook
proves exact RandomState/settings/volume, empty beardifier/blender. Complete
geometry and debug compatibility are checked before writes. Rejection clears
the field and calls vanilla. Exceptions after writes are not retried as a local
fill. The outer buildTerrain still acquires/releases sections and runs surface
and carvers. The helper reproduces section writes, both WG heightmaps and fluid
postprocessing; DEBUG_AQUIFERS is excluded so its debug helper is identity.
Decision codes are held in private bytes; server-known outcomes are preselected.
Removed both per-block Aquifer WrapOperations and decision sampleVolume copy.
The sampleVolume hook still handles old DENSITY/full-density control. No world
threading/dependency changes. Native source comparison complete; new runtime
gate block-density-gate-20261003-223904-155 passed13 units,2 Forge fragment
units, three builds and1,813 matching Fabric terrain digests. Native runtime is
unverified. O's overlap view32 pair remained slower. Historical N's two
operation hooks below describe its exact JAR.

## Candidate N: doFill-only aquifer decisions (alpha.7-dev.2)

Generated target26.3 Fabric/Forge/NeoForge doFill all have one
Aquifer.computeSubstance(IIID)BlockState call and one
Aquifer.shouldScheduleFluidUpdate()Z call after the exact full-volume density
sample. Two WrapOperations map a verified TERRAIN_DECISIONS_AND_SURFACE field's
code to limited server-known outcomes/flag. Ordinary density/grid/full controls
call the original aquifer. copyVolume validates the entire assigned volume
before copying codes; construction checks every code. No coordinates from the
client expand the assigned volume. Buffer rejection clears the field and samples
vanilla before either operation is reached. Section writes/heightmaps/debug
preliminary surface/fluid postprocessing remain vanilla. These hooks target
doFill only: applyCarvingMask's density0 aquifer call is unmodified.

Generated InterpolatedFunction.Sampler.fillCell resets v_0_/valueStep per cell;
whole aligned4x8x4 samples have y0=0 and identical repeated float additions.
Independent whole-volume versus every-cell bits will be tested; shifted point
sampling is not substituted. Source descriptors verified in all three loader
source trees; native/runtime application remains pending the single affected gate.

## Candidate M: full density replacement restricted to doFill (2026-10-03)

Verified target26.3 generated source: NoiseBasedChunkGenerator.doFill gets the
chunk's exact DensityVolume, calls finalDensity.sampleVolume once, and reads
each float only as Aquifer.computeSubstance's density argument. A null result
selects settings.defaultBlock; server section writes, heightmaps and fluid
postprocessing remain intact. NoiseBasedAquifer.computeSubstance starts with
`density > 0.0`, returning null and clearing shouldScheduleFluidUpdate.
Therefore positive magnitude can be canonicalized in this one use only.

The existing doFill WrapOperation admits BLOCK_DENSITY_AND_SURFACE as well as
DENSITY. Geometry mismatch closes the scoped buffer, clears the field and invokes
the original sampler. No new target/descriptors or executor/threading changes.
RemoteDensityField wraps the two surface samplers only for this work kind;
MaterialRuleContext and carvers' finalDensity sampler remains original. Native
and installed Fabric validation are pending the affected batch, not yet verified.

## Candidate L application timing experiment (unchanged dev.12 JAR)

No new target or Mixin. RemoteWorldgenManager.generate's existing asynchronous
awaitDemand/thenCompose path is explicitly selected by the overlap fixture
profile; AdaptiveDemandWait bounds the future to100–200ms and invokes local
fallback on failure. It does not block a thread or change ChunkStep dependency
order. Fresh Fabric gate remote-overlap-gate-20261003-094940-125 completed:
1,813 matching shared chunks, both owners' actual wait/grid use, view10 FULL
-6.66%, receipt -7.20%, CPU -9.65%. Exact-JAR view32 pair
csb-20261003-100930-620 completed: FULL -1.88%, receipt -1.44%, CPU -6.62%,
tick p95 +3.64%. Completion/receipt improved two of three repeats, CPU all
three; fixed-order descriptive evidence, no general speed claim. No new
Mixin/code change or repeated build/unit/correctness suite for this larger run.

Generated26.3 ChunkMap.runGenerationTask resumes via future.thenRun;
ChunkTaskDispatcher completes each short message before polling another task.
ChunkGenerationTask.waitForScheduledLayer uses getNow, returning an incomplete
future. This supports independent-task overlap without reordering that task's
dependencies. No scheduling Mixin was added for this source finding.

## Candidate K wider bounded window (dev.12, view10 Fabric verified)

Fresh recovery gate remote-window-gate-20261003-083305-914 COMPLETE:1,803
shared / zero mismatch, both clients' network admission and sixteen-job
negotiation, clean separate disconnects. View10 matching cooperative pair
FULL -2.97%, receipt -3.03%, CPU -5.57%; only two of three FULL repeats faster.
No generalized speed claim; unchanged JAR's matching view32 pair completed
slower (FULL +8.42%, receipt +7.48%, CPU +8.18%; csb-20261003-085104-175).

The first gate saved both owners' required applied digests but assisted runtime
failed to stop cleanly, so no speed pair was run. Generated 26.3 PlayerList
removeAll iterates the mutable players list by increasing index; listener
disconnect invokes executeBlocking(handleDisconnection), onDisconnect removes
the player. A synchronous removal can skip the next player. Diagnostic logs
showed only owner A disconnected and tickets remained with zero generation
tasks. This supports, but does not alone prove, that shutdown explanation.
The fixture now kicks its two owned clients individually and observes both
disconnect logs after all measurements, before save/stop. No production Mixin
or JAR change. Failed evidence remains failed; fresh matching runtime cases
reuse only the successful exact-JAR unit/build evidence.

No new Minecraft symbols or Mixins. Explicit owner/client windows can exceed
four while global, negotiated and adaptive per-owner reservations remain
authoritative. Queue capacity includes bounded post-result handoff slack.
Default lookahead returns to zero after unsuccessful dev.11 measurements.
Completed dev.11 JVM/affinity1 pair had FULL +1.07%, receipt -0.23%; no speed
claim. Existing Fabric admission/respawn targets retain their verified sources.

## Candidate J future demand ordering (dev.11, Fabric verified)

generation-lookahead-gate-20261003-024234-087 completed two affected tests,
three builds and Fabric correctness (1,813 shared / zero mismatch). The
matching-backend view10 pair completed all three repeats: FULL +2.93%, receipt
+2.04%, CPU +3.36%, actual grids 444/347/388 from 661/605/543 requests. More
consumption did not produce speedup. The same exact JAR's single-logical/JVM-CPU
measurement completed: FULL +1.07%, receipt -0.23%. This changes resource
conditions, not Mixins.

No new Mixin or generated Minecraft symbol. GenerationPrefetchQueue rotates
each owner's existing distance-sorted observations by at most sixteen positions
(bounded setting 0..64, zero restores nearest-first), keeping at least four
future candidates in a short queue. All candidates remain retained, unique,
owner-interleaved and subject to the original expiry/demand/generation fences.
Server stage dependencies and task order are unchanged. The hypothesis is
that the server can process its immediate queue while client results for later
observed demand travel, increasing ready result consumption without waiting.

## Candidate I direct client admission (dev.10, Fabric verified)

Gate client-request-gate-20261003-022053-441 passed four affected tests, three
builds and Fabric correctness: 1,792 shared / zero mismatch, both owners using
the direct network request path. Matching cooperative view10 backend pair
completed: FULL +1.37%, receipt +1.53%, CPU -0.90%. No isolated speed gain.

FabricClientRequestConnectionMixin263 uses the generated 26.3 Connection
channelRead0(ChannelHandlerContext,Packet)V genericsFtw injection already used
by server ingress. The enclosing vanilla shouldHandleMessage check is retained;
handled packets increment receivedPackets exactly once. Only complete request,
batch (max four) and cancel payloads use the captured connection/dimension
snapshot. The event thread performs bounded admission, never world access or
terrain computation. Fabric's pinned ClientCommonNetworkAddon.schedule uses
client.execute; this candidate bypasses that frame-turn delay after acceptance.
channelInactive and setupInboundProtocol HEAD revoke that exact connection.
ClientboundRespawnPacket suspends admission before normal packet handling.
Generated ClientPacketListener.handleRespawn first calls PacketUtils, updates
the level/player on the main thread, and only its TAIL resumes/publishes the
new context through FabricClientRespawnRequestMixin263. Unknown contexts retain
the original receiver. Both Mixins are Fabric client-only entries. Native
loaders retain their original main-thread request route; protocol stays 6.

## Cooperative terrain scheduling (2026-10-02, dev.9 Fabric verified)

No new Mixin descriptor. NoiseBasedChunkGeneratorMixin's existing verified
26.3 buildTerrain supplyAsync interception also selects the local bounded
executor for the explicit cooperative mode. The vanilla supplier and its
generation-thread RemoteDensitySamplingScope are retained. Generated Fabric
Util.java verifies maxAllowedExecutorThreads = clamp(availableProcessors-1,
1,maxThreads); two JVM CPUs mean one normal background worker. Native builds
verified shared selector/configuration compilation, not native runtime
parallel behavior. The completed gate cooperative-terrain-gate-20261002-233308-926
proved real local_peak_task_active >=2, both-owner grid use and matching
required/shared terrain digests (1,803 shared / zero mismatch). View10 improved
FULL/receipt with higher CPU and tick time. Recovered view32 also improved
FULL/receipt by 9.26%/9.15%, with higher CPU/tick costs. That combines the
scheduler and remote assistance. The completed same-backend view32 ablation
found assistance slower: FULL +4.24%, receipt +4.53%, CPU +4.84%.

## Earlier completed-load opportunity (2026-10-02, candidate G)

ChunkMapLoadOpportunityMixin263 shadows final worldGenContext and injects
RETURN into private scheduleChunkLoad(ChunkPos)CompletableFuture. Generated
26.3 Fabric source and patched Forge 66.0.3 / NeoForge 26.3.0.13-beta source
JARs verify both names and the mainThreadExecutor completion path. It wraps
the existing load future with a nonblocking observation, returns the same
ChunkAccess, skips persisted TERRAIN or later and catches optional-observer
runtime failures. No extra load/generation or tickets are introduced.
The common/Forge Mixin lists include it. Native builds alone do not verify
runtime injection. Dev.8's Fabric two-owner gate verified early-load observations
and actual grid application with matching required/shared terrain digests.
Slow-shutdown diagnostics now retain the captured stopping
server identity so a newly started integrated server is not inspected.

## Slow-shutdown inspection (2026-10-02, local dev.7)

No new Mixin target. A diagnostics-only delayed task reads ChunkMap's
updatingChunkMap, pendingUnloads, toDrop, unloadQueue, pendingGenerationTasks
and dispatchers on the server thread, plus GenerationChunkHolder's
generationRefCount/task and public getAllFutures. These names were inspected
in generated 26.3 source. Reflection failures are logged without changing
shutdown behavior; this is investigation, not a claimed shutdown fix.

## Existing-terrain admission (2026-10-02, candidate F Fabric verified)

ServerChunkCacheRemoteWaitMixin263 adds an invoker for the private
`ServerChunkCache.getVisibleChunkIfPresent(J)ChunkHolder`, verified in
generated 26.3 Fabric, Forge and NeoForge sources. ReadyTerrainLookup runs
only during server-thread dispatch and reads
`holder.getChunkIfPresentUnchecked(ChunkStatus.TERRAIN)`; its source calls
future.getNow, without scheduling generation, tickets or blocking waits.
The lighting getter was not used: its parent status is FEATURES, later
than TERRAIN. The dev.7 two-owner Fabric correctness and performance gate
passed with this invoker. Builds alone do not establish native runtime behavior.

## Terrain-grid sampler template (2026-10-02, candidate E Fabric verified)

No new Mixin target. The verified NoiseChunk constructor sampler-set hook
also wraps finalDensity for GRID_AND_SURFACE only under the same exact
state/settings/volume and empty Beardifier/Blender gate. Generated 26.3
InterpolatedFunction.compileSampler still compiles and executes the original
float interpolation algorithm. Only its input is replaced by a transient
sampler that reads the assigned grid and delegates out-of-range queries.
DfRewriteRule traversal stops at the five outer interpolators; their input
graphs remain authoritative fallbacks. DensityFunctionCompiler caches one
reused template per state/settings, never a distinct graph for each job.
Affected tests must verify full-volume raw bits, secret validation and
fallback; Fabric runtime must prove both owners consumed actual grid samples.

## Queued surface opportunity (2026-10-02, candidate D verified)

No new invocation or injection target. ChunkAccessRemoteDensityMixin now carries
one synchronized single-use opportunity in addition to its volatile field.
The existing buildTerrain supplier scope takes the opportunity at execution,
uses only validated ready data and restores/clears state in finally. This scope
does not touch an asynchronous response after vanilla computation has started.
Standalone scope tests cover nested restoration, missing/revoked data, failure
and one-shot claims. Fabric runtime must also prove both owners consume queued
surface output; native builds alone do not verify native runtime behavior.

## Terrain dependency ownership (2026-10-02, candidate C pending)

No new injection target. Generated 26.3 DistanceManager player-loading tickets
use ChunkLevel.byStatus(ENTITY_TICKING)=31. FULL is 33; the generated FULL
pyramid accumulates TERRAIN at radius two, yielding terrain ticket level 35.
Observed terrain can therefore belong to a player out to viewDistance+4 in a
square, even when outside the circular delivery view. Candidate C derives this
margin from the public ChunkLevel APIs instead of hardcoding four. It changes
owner selection for observed/demanded terrain only, never adds Minecraft tickets
or requests generation. Prediction retains its separate bounded rule.

## Surface-field constructor interception (2026-10-02, Fabric gate passed)

Generated 26.3 NoiseChunk constructor binds RandomState.samplersWithContext
before constructing the aquifer. NoiseChunkSurfaceSamplerMixin263 wraps that
invocation with descriptor `(SamplerContext)DensitySamplerSet`. The full
constructor arguments are RandomState, nullable Beardifier, NoiseGeneratorSettings,
Aquifer.FluidPicker, Blender and DensityVolume. The existing buildTerrain
supplyAsync wrap enters a finally-restored thread scope when the task executes.
Both shared/Fabric and Forge mixin lists include the new constructor hook.
The wrapper requires exact state/settings/volume and empty beardifier/blending.
Native builds alone do not verify native runtime injection or final output.

## Validation-cost candidate (2026-10-02, focused gate passed)

No Mixin target or descriptor changes. Generated 26.3
`NoiseChunk` creates a private `SamplerContext` with `enableCaches()` and a
`RandomState.acquireDensityBufferPool()` pool, released when generation ends.
The candidate validator follows the same invocation-local cache/pool ownership.
`SamplerContext.sampleVolumeCached` reuses only exactly equal volumes.
`InterpolatedFunction.Sampler.fillCell` adds a float step repeatedly along Y;
single-point sampling uses a different lerp expression. Validation therefore
retains each column's original minimum Y and clips only above its last selected
sample. This needs exact-volume tests before any runtime/performance claim.


## 26.3 view-distance benchmark references (2026-10-02)

No new Mixins are used. Generated `ChunkTrackingView.isWithinDistance` with
`includeNeighbors=false` subtracts one from each absolute coordinate delta,
clamps to zero and requires squared distance strictly below viewDistance².
At distance 32 this gives 3,461 measured coordinates per owner. Generated
client `GraphicsPreset.FANCY.apply` sets render distance to 16; the benchmark
uses serialized `graphicsPreset:"custom"` to preserve distance 32 on startup.
Both references were inspected in the pinned generated 26.3 sources.

## Alpha.5 packaging

The verified candidate targets below are included in alpha.5. Final JARs
match the latest saved candidates except version metadata; no Mixin descriptor
or implementation changed during packaging. Latest runtime evidence is Fabric
Overworld; latest native hooks were built but not rerun in Minecraft. See
`releases/v0.1.0-alpha.5+mc26.3-verification.md` for exact hashes and limits.

## Fabric result ingress candidate (2026-09-29)

Generated 26.3 `Connection.channelRead0(ChannelHandlerContext, Packet): void`
checks channel openness and `PacketListener.shouldHandleMessage` before calling
private static `genericsFtw(Packet, PacketListener): void`. The Fabric-only
`FabricRemoteResultConnectionMixin263` intercepts that invocation for fully
decoded `ServerboundCustomPayloadPacket(TerrainJobResultPayload)` only and
preserves the received-packet counter. Cached Fabric networking 6.3.8
`ConnectionMixin` installs `FabricPacketMerger` after `decoder`; its merger
decodes the complete custom packet before `Connection.channelRead0` sees it.
The existing splitting/size checks are therefore retained.

HEAD hooks on `Connection.channelInactive(ChannelHandlerContext): void` and
`setupInboundProtocol(ProtocolInfo, PacketListener): void` revoke the captured
connection. Only `fabric.mod.json` loads `worldgen_assist.fabric.mixins.json`;
native loaders retain their original result ingress. No world-generation
Mixin descriptor changes. The focused gate
`network-dispatch-gate-20260929-215751-919` verified actual Fabric network
ingress, ten batch packets and both owners' matching applied chunks; all 1,802
shared NOISE digests matched. Native transport builds passed; native ingress
runtime is outside this gate.

## Adaptive wait candidate (2026-09-29)

No Mixin target or descriptor changes. The existing structure-start observer
now requests a coalesced server task. Generated `MinecraftServer.wrapRunnable`
is public and returns a `TickTask`; inherited `BlockableEventLoop.schedule`
queues it and unparks the server thread. Generated `execute` can run inline,
so the candidate uses explicit scheduling. `shouldRun` still applies. See
`WORLDGEN_PIPELINE.md` for lifecycle checks and focused verification scope.
The final focused Fabric gate passed the two-owner Overworld pair with
overlapping successful assistance and 1,822 shared NOISE digests equal to
vanilla. The following two-logical-CPU performance pair found slower assisted
region completion and client receipt; native-loader runtime remains unverified.

## Pipelined 26.3 candidate targets (2026-09-29)

Generated `ChunkStatusTasks.java` and `ChunkPyramid.java` verify two new hooks
in the existing `ChunkStatusTasksMixin`:

- HEAD of static `generateStructureStarts(WorldGenContext, ChunkStep,
  StaticCache2D, ChunkAccess): CompletableFuture`: queue metadata for already
  scheduled generation; do not alter its future or advance stages. Loading
  uses the separate `loadStructureStarts` method.
- Wrap static `full` with the same parameters/return type: add a diagnostic
  completion observer only when diagnostics are enabled. Keep vanilla's
  main-thread conversion and exceptional result.

Existing `buildTerrain` and `doFill` density replacement targets are unchanged.
26.3 surface and carvers execute inside `buildTerrain`. Source verification
does not establish runtime injection or speedup. The 2026-09-29 local gate
passed all three loader builds. The subsequent installed Fabric two-owner
correctness pair completed with both required applied chunks and all 1,814
shared NOISE digests equal. This verifies the selected Overworld runtime;
new-hook runtime verification on Forge/NeoForge remains outside this gate.

The deadline investigation additionally verified generated `MinecraftServer`:
its `PacketProcessor` runs on `serverThread` and is drained before `tickServer`.
No Mixin target changed. The TERRAIN wait watchdog is independent of that
packet queue; see `WORLDGEN_PIPELINE.md` for the handler-timestamp limitation.

## 26.3 development candidate: unchanged injection target

The generated 26.3 `ChunkStatusTasks.buildTerrain` still calls the selected
generator's `buildTerrain`. The generated
`NoiseBasedChunkGenerator.buildTerrain` creates the scoped noise chunk, and
private `doFill(NoiseChunk, ChunkAccess)` calls
`DensitySampler.Bound.sampleVolume(DensityVolume)` for `finalDensity`.
Dimension ID is not part of either call target. The candidate changes only
admission and result encoding; it retains the existing `ChunkStatusTasks`
WrapMethod and `doFill` WrapOperation descriptors. Custom generator wrappers
must enter the same vanilla delegate `doFill`; unrelated density pipelines
have no application hook and remain local. No new Mixin is introduced. The
selected Fabric protocol-4 custom-dimension and Overworld pairs each applied
one remote result with matching vanilla NOISE digests (841 and 941 shared);
native Forge/NeoForge custom-dimension Mixin application remains unchecked.

## 26.3 port finding (2026-09-24; three loader builds)

Generated 26.3 `NoiseChunk` no longer owns interpolation cells or exposes
`advanceCellX`, `selectCellYZ`, or `DensityFunction.fillArray`. The published
26.2 `NoiseChunkRemoteDensityMixin` and its `NoiseChunkCacheAllInCellAccessor`
therefore have no valid 26.3 target. `NoiseBasedChunkGenerator.buildTerrain`
creates a scoped `NoiseChunk`; its private `doFill(NoiseChunk,ChunkAccess)` calls
`DensitySampler.Bound.sampleVolume(DensityVolume)` for `finalDensity` before
server-side aquifer/block writes. The Fabric candidate uses
`ChunkStatusTasks.buildTerrain` for admission, a `ChunkAccess`-scoped remote
field, and a `doFill` `sampleVolume` WrapOperation to substitute a bounded
float buffer. The field is cleared when generation completes. A default-off
Fabric dedicated-server smoke reached 25 spawn NOISE chunks without a Mixin
error. A 2026-09-24 installed-client Overworld assisted/vanilla pair now passed
one required applied-chunk digest and 962 shared NOISE digests. Nether, End
and simultaneous-owner 26.3 runtime remain unverified; the native loader
Overworld results follow below.
After the loader split, a selected installed Fabric 26.3 Overworld pair on
the rebuilt JAR matched 951 shared digests and one remotely applied chunk.

Generated 26.3 `ServerChunkCache.getChunk` and `getChunkFuture` still call
`MainThreadExecutor.managedBlock(BooleanSupplier)` at lines 163 and 216.
The new `ServerChunkCacheRemoteWaitMixin263` wraps both calls (`require = 2`)
and enters `RemoteWorldgenManager.duringSynchronousChunkWait`. Without this
hook, an installed client computed and encoded a 98,304-value result, but the
server remained in the synchronous wait until the 30-second watchdog fired.
The 26.3 Mixin cancels pending remote work into local fallback before that
wait, while asynchronous owner work can still complete remotely. The
26.2-only `ServerChunkCacheFixtureWaitMixin` remains excluded because the
public transcript fixture has not been ported.
See `PORT_26_3.md`.

The official Forge `26.3-66.0.3` injected source and NeoForge
`26.3.0.13-beta` patched source were generated from successful isolated MDK
builds on 2026-09-24. Forge keeps the two managed waits at lines 163/221;
NeoForge keeps them at 169/223. Both retain
`ChunkStatusTasks.buildTerrain` and the `doFill` `sampleVolume` call returning
`ScopedDensityBuffer`. Native dedicated-server launches applied the shared
chunk Mixins and generated at least 25 spawn NOISE chunks on each loader.
Subsequent client/server runs applied 17 NeoForge and 18 Forge remote results
with eight sampled validation cells per job. Separate same-seed Overworld
development comparisons then matched 812 shared NOISE digests per loader,
including all 17 NeoForge and 14 Forge remotely applied chunks. See
`PORT_26_3.md`. A further NeoForge transition run matched all 2,573 shared
Overworld/Nether/End digests and 53 remotely applied chunks. Installed-artifact
and Forge/Fabric other-dimension checks remain.

Generated Fabric, Forge and NeoForge 26.3 `MinecraftServer.reloadResources`
sources all expose the same reload entry method. `MinecraftServerReloadMixin263`
invalidates pending jobs at HEAD, before datapack registry replacement. Its
target compiled on all loaders; a live reload cancellation case remains.

Forge's generated 26.3 `ClientPacketListener.handleLogin(ClientboundLoginPacket)`
sets up the client level and player before returning. The Forge-specific
`ForgeClientPacketListenerMixin` notifies the worker at TAIL because the native
client event did not deliver the hello in the first connected runs.
`Minecraft.disconnect(Screen,boolean,boolean)` is the verified teardown path;
`ForgeMinecraftDisconnectMixin` cancels worker attempts at HEAD. These two
Mixins are listed only in the Forge client section of its own Mixin config.
The subsequent native Forge run sent a hello and applied 18 results without a
packet decoder disconnect. Reconnect and disconnect lifecycle still need a
targeted runtime check.

## Alpha.3 source checks (2026-09-15, runtime pending)

The settings menu uses resolved Fabric screen-api 5.1.0 `ScreenEvents.AFTER_INIT`
and `Screens.getWidgets`, with generated 26.2 `OptionsScreen`, `Screen`,
`Button.builder` and `StringWidget`. Screen changes use `Minecraft.gui.setScreen`.
No GUI Mixin is needed. The generated `Screen.init(int,int)`/resize lifecycle
rebuilds widgets, and the settings screen uses the same lifecycle.

The generated `WorldGenContext` record supplies the authoritative `ServerLevel`
to the existing `ChunkStatusTasks.generateNoise` wrapper. Geometry findings for
Nether and End are recorded in `WORLDGEN_PIPELINE.md`; the injection descriptor
does not need to change for dimension support.

2026-09-13 disconnect-thread recheck adds no Mixin or descriptor. Generated
26.2 `Connection` and `ServerCommonPacketListenerImpl.disconnect` and Fabric
API 6.3.3 `ServerPlayNetworkAddon.invokeDisconnectEvent` show that Fabric's
disconnect notification can originate on a Netty NIO thread. Both route
managers therefore submit owner-map mutation, cancellation, and replacement
handling through `MinecraftServer.execute`; no worldgen or manager state is
mutated from the callback. The raw route ignores an old disconnect notification
when the UUID now belongs to a different connected player instance. A-D
`20260913-231321-924` passes with 246 tests / 52 suites and zero failures,
errors, or skips; its manifests have no difference. The disconnect runtime
`two-client-fixture-disconnect-20260913-231502-332` passes: its owner-disconnect
log runs on the server thread, owner B applies after owner A cancellation,
and both client JVMs exit naturally with code 0. Digest comparison is recorded
in `TEST_RESULTS_LATEST.md`.

2026-09-12 multiplayer work adds no Mixin or descriptor. Rechecked generated
26.2 `ChunkMap.getPlayerViewDistance` (line 813) and
`ChunkTrackingView.isInViewDistance(int,int,int,int,int)` (line 69): owner demand
uses the vanilla rounded view test without neighbor padding, rather than a
square. `ServerPlayer.isSpectator`, `isChangingDimension`, `chunkPosition`,
`requestedViewDistance` and `level` are sampled only on the server tick thread;
generation uses immutable `PlayerChunkDemand` values. `getGameProfile().name()`
is also verified in generated `PlayerList` for owner-name test diagnostics.
The existing synchronous-wait Mixin now cancels all active fixture attempts
through the shared orchestrator. Runtime verification must cover this change.

2026-09-10 installed-client verification adds no Mixin. Generated client
`Minecraft.runTick` / `stop` / `exitWorldAndClose` and `Window.shouldClose` were
read to interpret the owned-window-close test; the `Stopping!` marker and a
natural JVM exit 0 are required. No shutdown hook was injected into production.

2026-09-09 follow-up: no new Mixin or descriptor changes. Selected-leaf
interruption tests use a count-only observer inside `SeededLeafTrace`; the
verified NormalNoise/BlendedNoise targets remain unchanged. Player-count
suspension belongs to the fixture manager's server-tick lifecycle, not a Mixin.

## Public-fixture adapter update (2026-09-05)

Runtime follow-up: tick-drained fixture traffic cannot progress while
`ServerChunkCache` waits synchronously in its private `MainThreadExecutor`.
Generated `ServerChunkCache.java` lines 166/219 and `javap -c -p` confirm both
`getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;`
and `getChunkFuture(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Ljava/util/concurrent/CompletableFuture;`
invoke `ServerChunkCache$MainThreadExecutor.managedBlock(Ljava/util/function/BooleanSupplier;)V`.
A narrow WrapOperation now brackets those calls only when the future is not done:
suspend fixture admission/cancel its pending attempt, run the original wait, and
resume in finally. This avoids waiting for client/tick traffic during vanilla's
synchronous load. No Fabric event brackets these internal waits. Off/default mode
and already-complete futures call the original unchanged. Runtime must be rerun
after this new target; earlier compilation evidence does not verify this Mixin.
That rerun is now recorded in `TEST_RESULTS_LATEST.md`: the actual synchronous
fallback hook was logged, four subsequent remote installs succeeded, and all
four NOISE digests matched an independent local world. No Mixin apply failure
occurred in the assisted, local-only or wrong-seed runtime.

Before the synchronous-wait fix, no new Mixin descriptor was needed. The existing `RemoteWorldgenManager.generateNoiseOrFallback`
entry now checks the opt-in fixture adapter first. Reverified generated 26.2
`ChunkStatusTasks.generateNoise`: the captured supplier still invokes the original
`fillFromNoise` and retrogen continuation. `ChunkAccess.getOrCreateNoiseChunk` and
the existing generator invoker supply the same cached target used by vanilla.
Only `Util.backgroundExecutor().forName("seeded_leaf_apply")` installs/continues
the validated field; network handlers never mutate it. The existing geometry-first
install and job-ID cleanup contracts are unchanged. The fixture is constrained to
the fixed public seed, not a general activation of draft transport.

The following transport-free paragraph records the earlier baseline. Current
runtime evidence is in `TEST_RESULTS_LATEST.md`; do not infer runtime success from
JUnit alone.

The 2026-09-05 transport-free orchestration/continuation batch adds no Mixin
target or live chunk-pipeline invocation. Reinspection of generated
`NoiseSettings.java` confirmed its direct record constructor can bypass codec
guards, so recorder input now passes shared protocol geometry validation before
session/sampler creation. The existing `NoiseChunkRemoteDensityMixin` still
checks all target geometry before assigning its volatile installation field and
clears only the matching job ID. The new inactive continuation relies on that
ordering; no runtime behavior is inferred from its local tests. Integration
contracts are in `SEEDED_LEAF_ORCHESTRATION.md`.

## Rule

This file is a **verification ledger**.

Do not write a Mixin from AI memory, an old Yarn tutorial, or a 1.21.x source snippet.

All active targets must be verified against the current generated Minecraft 26.2 source.

---

## 1. Verification procedure

Run:

```powershell
.\gradlew.bat genSources
```

Then for every candidate target:

1. Open class definition in VS Code.
2. Find exact method.
3. Copy exact parameter types.
4. Copy exact return type.
5. Check overloads.
6. Check whether method is synthetic/private/static.
7. Inspect callers.
8. Inspect downstream completion behavior.
9. Record descriptor when necessary.
10. Only then implement the Mixin.

After adding a Mixin:

```powershell
.\gradlew.bat build
```

Then launch the actual dev runtime and inspect:

```text
run\logs\latest.log
```

Mixin failures are often runtime failures, not compile failures.

---

## 2. Candidate target: chunk status wiring

Status: `VERIFIED` — Minecraft 26.2 generated source, Loom 1.17.20 (2026-09-01)

Candidate class:

```text
ChunkStatus
```

Purpose:

Determine the exact 26.2 stage responsible for base-terrain/noise generation and the function that invokes the generator.

Questions:

```text
What is the exact status name?
What earlier statuses does it depend on?
What method/function is called?
Which executor/thread handles its future?
How is completion passed to the next stage?
```

Verified findings:

```text
Status sequence:
  EMPTY -> STRUCTURE_STARTS -> STRUCTURE_REFERENCES -> BIOMES -> NOISE
  -> SURFACE -> CARVERS -> FEATURES -> INITIALIZE_LIGHT -> LIGHT -> SPAWN -> FULL

Wiring class:
  net.minecraft.world.level.chunk.status.ChunkPyramid

Relevant step:
  ChunkStatus.NOISE

Task:
  ChunkStatusTasks::generateNoise

Direct requirements:
  STRUCTURE_STARTS radius 8
  BIOMES radius 1

Block-state write radius:
  0

Task method:
  public static CompletableFuture<ChunkAccess> generateNoise(
      WorldGenContext,
      ChunkStep,
      StaticCache2D<GenerationChunkHolder>,
      ChunkAccess)

Task descriptor:
  (Lnet/minecraft/world/level/chunk/status/WorldGenContext;
   Lnet/minecraft/world/level/chunk/status/ChunkStep;
   Lnet/minecraft/util/StaticCache2D;
   Lnet/minecraft/world/level/chunk/ChunkAccess;)
  Ljava/util/concurrent/CompletableFuture;
```

`generateNoise` creates a `WorldGenRegion`, constructs a `Blender` for that
region, obtains the level's `RandomState` and a region-scoped
`StructureManager`, and invokes `ChunkGenerator.fillFromNoise`. Its synchronous
`thenApply` performs below-zero retrogen bedrock replacement/masking when
needed.

`ChunkStep.apply` waits on the task future with `thenApply`, then advances the
persisted chunk status. The noise task therefore completes before the status is
marked `NOISE` and before the next step may consume it.

### Active Phase 0 instrumentation

Status: `IMPLEMENTED AND TEST-LOADED`

Fabric exposes no event that brackets this internal stage's asynchronous
future, so a minimal Mixin is necessary. `ChunkStatusTasksMixin` uses
MixinExtras 0.5.4 `@WrapMethod` on the exact `generateNoise` descriptor above.
The wrapper:

1. records the start time and caller thread,
2. calls the chained original operation exactly once with unchanged arguments,
3. attaches a completion observer to the returned future,
4. returns that same future instance unchanged in normal metrics mode.

It neither mutates the chunk nor replaces the vanilla future in normal metrics
mode. Measuring the whole task also includes below-zero retrogen work and
failures in the task's continuation, rather than only the inner
`fillFromNoise` future.

When the explicit deterministic-digest flag is enabled, the wrapper returns a
derived future that first records the vanilla stage timing and then calculates
the canonical digest. This intentionally holds the stage boundary until the
read-only digest finishes, preventing `SURFACE` or another downstream stage
from racing the snapshot. Digest mode is test instrumentation and must remain
disabled during performance benchmarks.

---

## 3. Candidate target: Overworld noise generator

Status: `VERIFIED` — Minecraft 26.2 generated source, Loom 1.17.20 (2026-09-01)

Candidate class:

```text
NoiseBasedChunkGenerator
```

Reason:

Likely central implementation for base terrain.

Do not assume the old method name `fillFromNoise` is still the exact 26.2 target until source confirms it.

Record:

```text
Exact class FQCN:
Exact method:
Descriptor:
Return type:
Visibility:
Overloads:
Call sites:
Mutation performed:
```

Verified findings:

```text
Exact class FQCN:
  net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator

Superclass:
  net.minecraft.world.level.chunk.ChunkGenerator

Exact method:
  public CompletableFuture<ChunkAccess> fillFromNoise(
      Blender,
      RandomState,
      StructureManager,
      ChunkAccess)

Descriptor:
  (Lnet/minecraft/world/level/levelgen/blending/Blender;
   Lnet/minecraft/world/level/levelgen/RandomState;
   Lnet/minecraft/world/level/StructureManager;
   Lnet/minecraft/world/level/chunk/ChunkAccess;)
  Ljava/util/concurrent/CompletableFuture;

Overloads:
  none

Call site used by generation:
  ChunkStatusTasks.generateNoise

Execution:
  CompletableFuture.supplyAsync(...,
      Util.backgroundExecutor().forName("wgen_fill_noise"))
```

The asynchronous body acquires every affected `LevelChunkSection`, calls the
private `doFill` method, and releases all acquired sections in `finally`.
`doFill` mutates the chunk's section block states, `OCEAN_FLOOR_WG` and
`WORLD_SURFACE_WG` heightmaps, and post-processing positions for selected
fluids. Completion and non-async dependent stages normally run on the
`wgen_fill_noise` worker that completes the future (or inline if already
complete).

### Active Phase 1 executor backends

Status: `IMPLEMENTED, TEST-LOADED, AND RUNTIME-VERIFIED`

Generated source line 359 invokes this exact operation inside
`fillFromNoise`; matching bytecode was verified with `javap`:

```text
java.util.concurrent.CompletableFuture.supplyAsync(
    java.util.function.Supplier,
    java.util.concurrent.Executor)

Descriptor:
  (Ljava/util/function/Supplier;
   Ljava/util/concurrent/Executor;)
  Ljava/util/concurrent/CompletableFuture;

Vanilla executor argument:
  Util.backgroundExecutor().forName("wgen_fill_noise")
```

`NoiseBasedChunkGeneratorMixin` uses MixinExtras `@WrapOperation` on that
single invocation. Vanilla mode calls the chained original operation with both
arguments unchanged when benchmark timing is disabled. Opt-in `delegate` mode
crosses the project backend abstraction and calls it with the exact captured
vanilla executor object. It does not wrap that executor, resubmit the task, or
construct another future. Opt-in `local` mode instead calls it once with the
unchanged vanilla supplier and a `LocalWorldgenTaskBackend` executor. All paths
preserve the original future construction and compatibility with other chained
operation wrappers.

An independent benchmark flag may wrap the supplier immediately before that
same call. The wrapper records scheduling, start, and completion timestamps
using `System.nanoTime()`, calls the vanilla supplier exactly once, and
records current worker-thread CPU time through `ThreadMXBean` when supported.
It calls the vanilla supplier exactly once and rethrows the original unchecked
failure. It does not run during normal or digest-only operation; when disabled,
the exact original supplier reference is passed through. Its task compute
interval covers section acquisition, `doFill`, and section release. The outer
`generateNoise` stage metric also includes future completion/continuation
overhead and below-zero retrogen.

Task logs also record the actual execution route independently of the requested
backend: `vanilla`, `vanilla_delegate`, `local_pool`, or `vanilla_fallback`.
The route is scoped to the executing command and restored afterward, so local-
mode fallbacks are not misclassified as project-pool work.

The backend uses a project-owned asynchronous-mode `ForkJoinPool` whose workers
are named `CAWG-LocalWorldgen-*`. A non-blocking semaphore bounds admission to
`workers * (1 + queued-tasks-per-worker)` commands. The waiting ratio defaults
to one and accepts `0..16`, so the default waiting capacity equals the worker
count. If admission is full, or the local pool rejects the command before it
begins, the executor adapter submits the same command to the captured vanilla
executor. It does not attempt a second call to `supplyAsync` and cannot leave a
partially applied local task before fallback. Warnings are limited to the first
and every 64th fallback; exact counters are preserved.

The captured supplier still owns live `Blender`, `RandomState`,
`StructureManager`, and `ChunkAccess` references. This is a local-only
execution substrate, not the immutable context-extraction boundary required
for Phase 2.

`Util.makeExecutor("Main")` was also verified in the generated source. On this
20-logical-processor host, vanilla used 19 workers in a `ForkJoinPool` created
with asynchronous mode enabled. `TracingExecutor.forName("wgen_fill_noise")`
delegates into that shared pool. The revised Phase 1 local backend also uses
asynchronous fork/join scheduling, but in a dedicated pool. Its workers consume
the same host CPUs while upstream work continues on vanilla's shared pool, so
equal worker counts still do not imply equivalent scheduling or resource use.

Runtime verification used fresh Overworlds with seed `8675309`. The initial
one-worker fixture completed all 331 observed noise tasks on
`CAWG-LocalWorldgen-1` and reopened its saved world successfully. After the
scheduler revision, a fresh 19-worker run again completed all 331 tasks on
`CAWG-LocalWorldgen-*`, with zero stage failures and zero executor fallbacks.
Canonical format-1 digests matched the independent vanilla baseline for all 331
coordinates in both local fixtures.

A fresh `delegate` fixture also matched the vanilla baseline at all 331
coordinates and digests, with zero failures or mode-only coordinates. Unit and
runtime evidence agree that its scheduler is
`minecraft_shared_fork_join_async` and its selected executor has object identity
equal to the captured vanilla executor.

The opt-in server-tick benchmark deliberately adds no Worldgen Assist Mixin.
Inspection of Fabric API 0.156.0+26.2's local source verified its
`MinecraftServerMixin`: `START_SERVER_TICK` is injected immediately before
`MinecraftServer.tickChildren(BooleanSupplier)`, and `END_SERVER_TICK` is
injected at the tail of `tickServer`. The logger registers those public events
and combines their interval with NOISE counters and local-backend saturation.
Consequently this instrumentation does not add another Minecraft method target
to the project ledger.

The repeated tick/CPU fixture used three fresh 648-task pairs and did not alter
either verified project Mixin target. All 3,888 measured tasks completed with
zero failures/fallbacks. Local stage latency averaged 50.83 ms versus 23.69 ms
for vanilla, dominated by queue wait, and conditional tick-health summaries
were also worse. The target remains technically valid, but the current
dedicated-pool policy fails Gate 2's performance/tick criterion.

The later worker-proportional admission redesign likewise changed no Mixin
target or descriptor. Its final routed 19-worker/ratio-1 screen capped the
interval peak at 38 admitted commands and completed 648 tasks with zero
failures, but 62 tasks used the vanilla fallback route. Aggregate stage latency
was 40.66 ms versus 22.93 ms for vanilla. The safer admission bound is runtime
verified; the executor policy still fails Gate 2.

The exact-executor delegate baseline likewise changed no target or descriptor.
Three fresh order-balanced vanilla/delegate pairs completed 1,944 tasks per
mode without failure; every delegate task recorded
`execution=vanilla_delegate`. Queue wait, workload span, throughput, and
NOISE-active/over-budget tick counts were equivalent at the fixture's
resolution, and the three per-run stage deltas changed sign. Gate 2 therefore
passes for the backend-selection seam while remaining failed for the dedicated
local-pool policy.

---

## 4. Candidate target: `NoiseChunk`

Status: `VERIFIED` — Minecraft 26.2 generated source, Loom 1.17.20 (2026-09-01)

Candidate class:

```text
NoiseChunk
```

Purpose:

Understand whether remote calculation can reuse vanilla's internal density/noise machinery without reimplementing it.

Record:

```text
Factory/constructor:
Required ChunkAccess:
RandomState use:
Blender use:
Structure/terrain adjustment use:
Aquifer use:
Internal caches:
Thread-safety notes:
```

Verified findings:

```text
Factory:
  NoiseChunk.forChunk(
      ChunkAccess,
      RandomState,
      DensityFunctions.BeardifierOrMarker,
      NoiseGeneratorSettings,
      Aquifer.FluidPicker,
      Blender)

Owner/cache:
  ChunkAccess.getOrCreateNoiseChunk(...)

Important mutable state:
  interpolation position/counters
  density-function wrappers and caches
  preliminary-surface cache
  aquifer caches and fluid-update flag
```

`NoiseBasedChunkGenerator.createNoiseChunk` supplies a structure-derived
`Beardifier`, generator settings, the generator's global fluid picker, the
level `RandomState`, and the current `Blender`.

`NoiseChunk` is stateful for one chunk calculation. Its interpolation and
aquifer state is mutated throughout `doFill`; it must not be shared between
independent jobs or assumed thread-safe. The `NoiseChunk` itself computes
intermediate values, while `NoiseBasedChunkGenerator.doFill` performs the
authoritative chunk mutation.

Security-relevant finding: when ore veins are enabled, the material rule list
inside `NoiseChunk` contains `OreVeinifier`. It can emit copper ore, raw copper
blocks, deepslate iron ore, and raw iron blocks during the `NOISE` stage. A
future remote implementation must not accept the full stage's block states
from an untrusted client without separately protecting this output.

---

## 5. Candidate target: context extraction

Status: `IMPLEMENTED, TEST-LOADED, AND RUNTIME-VERIFIED` — trusted-client
interpolated-density PoC with Phase 3 transport/cache (2026-09-03)

Goal:

Find the smallest safe point where server state can be converted into an immutable `TerrainComputeJob`.

Desired properties:

- no live mutable chunk crosses network boundary
- no main-thread-only object is used by client worker
- enough data exists for deterministic computation
- extraction is cheaper than the work being offloaded

Candidate source areas:

```text
chunk generation task
chunk generator
random/noise state
structure manager
blender
```

Verified findings:

The immediate call boundary consumes `Blender`, `RandomState`, a region-scoped
`StructureManager`, and the live mutable `ChunkAccess`. `RandomState` is built
from noise settings, registered noise parameters, and the seed. It owns a
`NoiseRouter`, climate sampler, surface system, positional random factories,
and concurrent caches for noise instances and named random factories.

These live objects are not a network DTO. `TerrainDensityJob` now carries only
the server-issued identity, seed, structure flag, keyed noise-settings ID, and
bounded cell/height geometry. For the fresh-world PoC, `Blender.isEmpty()` is a
required eligibility condition; non-empty blending forces local generation.

Further generated-source inspection confirmed that `NoiseChunk` maps the
seed-wired `RandomState.router()`, substitutes `Beardifier` at its marker,
constructs aquifer state from six router functions plus preliminary-surface
queries, and optionally appends `OreVeinifier`. `Beardifier.forStructuresInChunk`
returns its public `EMPTY` singleton when no relevant terrain-adjusting
structure contribution exists. `RemoteWorldgenEligibility` requires that exact
singleton, so structure-adjusted chunks remain local. It also rejects Nether,
End, retrogen, old-noise state, unkeyed settings, and invalid geometry.

Phase 2 adds immutable `TerrainDensityJob`/`TerrainDensityResult` values and
explicit bounded `StreamCodec` payloads around the existing identity metadata.
The coordinator binds IDs to owners, applies capacity/deadline/cancellation/
replay state, and captures no live Minecraft worldgen object in a packet.

Generated Minecraft 26.2 source also verifies the canonical context inputs:
`ChunkMap` creates `RandomState` from concrete generator settings, the `NOISE`
registry, and the level seed; `RegistryDataLoader` uses the direct codecs for
noise settings, density functions, and noise parameters. The implemented
format-1 factory hashes those settings, complete density/noise registries,
version/dimension/seed/height/configuration values, and relevant debug flags
with deterministic field and registry ordering. Its opt-in lifecycle logger
produced stable, distinct fingerprints for all three vanilla dimensions across
two server starts. The client repeats the same factory over
`VanillaRegistries.createLookup()`; unsupported custom datapack context fails
the equality check and returns to local generation.

### Active Phase 2/3 density-application hooks

The first networked PoC returns one finite `double` density for each block in a
16x16 Overworld column. It does not return block states. Generated source
inspection identifies the following minimal application hooks:

```text
ChunkAccess.noiseChunk
  protected @Nullable NoiseChunk
  read-only accessor used after ensuring the cached NoiseChunk exists

NoiseBasedChunkGenerator.createNoiseChunk(
    ChunkAccess, StructureManager, Blender, RandomState)
  private exact vanilla factory exposed by an @Invoker
  descriptor:
    (Lnet/minecraft/world/level/chunk/ChunkAccess;
     Lnet/minecraft/world/level/StructureManager;
     Lnet/minecraft/world/level/levelgen/blending/Blender;
     Lnet/minecraft/world/level/levelgen/RandomState;)
    Lnet/minecraft/world/level/levelgen/NoiseChunk;

NoiseChunk.advanceCellX(int)
  HEAD injection records the current vanilla cell-X index

NoiseChunk.selectCellYZ(int cellYIndex, int cellZIndex)
  redirects the single DensityFunction.fillArray(double[], ContextProvider)
  invocation used to populate each CacheAllInCell

NoiseChunk$CacheAllInCell.noiseFiller
  read-only accessor identifies which fill belongs to fullNoiseDensity
```

Only the `noiseFiller` owned by `NoiseChunk.fullNoiseDensity` is replaced. The
remote field is copied into the exact vanilla `CacheAllInCell` order (Y
descending, then X, then Z). Other caches remain local, so aquifer barrier/
floodedness/spread/lava functions and ore-vein functions still execute on the
server. `NoiseBasedChunkGenerator.doFill` remains responsible for block writes,
heightmaps, and fluid post-processing.

The server calls `ChunkAccess.getOrCreateNoiseChunk` before submission. The
verified private-factory invoker is necessary because a persisted partial chunk
can reach NOISE without an in-memory `NoiseChunk`, even though fresh BIOMES work
normally creates one. The field is installed only when cached geometry matches
the server-issued job and is cleared when the vanilla fill future completes.
With no installed field the redirect calls the original density function
unchanged.

Fabric JUnit loaded all four Phase 2/3 accessor/invoker/application targets. A
real dedicated server/client run then applied multiple 98,304-sample results
without a Mixin error. Seven remotely applied chunks matched independent
local-only canonical NOISE-stage digests exactly (`7/7`).

Phase 3 adds no Minecraft target or redirect. Compression happens after the
client-owned `NoiseChunk` has produced the canonical array, and decompression/
cache lookup completes before `RemoteDensityTarget.install` reaches these same
application hooks. The LRU stores only defensively copied density arrays, not a
Minecraft `NoiseChunk` or any live server object. A second compressed runtime
comparison matched the independent local baseline for all seven overlapping
remote-completed coordinates (`7/7`), confirming the transport/cache layer did
not change the verified Mixin boundary.

Phase 4 likewise adds no Minecraft target or redirect. Prediction uses Fabric
server-tick and connection lifecycle events plus public Minecraft 26.2 APIs:
`ServerPlayer.chunkPosition()`, `ServerPlayer.requestedViewDistance()`,
`PlayerList.getViewDistance()`, `WorldBorder.isWithinBounds(ChunkPos)`, and
`ServerChunkCache.hasChunk(...)`. Generated source confirms effective player
view distance is `clamp(requestedViewDistance, 2, serverViewDistance)`. The
predictor never creates or advances a chunk; completed values enter the same
Phase 3 cache and the same previously verified density-installation redirect.
Three actually consumed predicted fields matched independent local canonical
NOISE digests (`3/3`).

Phase 5 adds no Mixin target. Generated Minecraft 26.2 `NoiseChunk` source was
rechecked before implementation. The validator constructs a separate
server-owned instance through its public constructor and uses the public
interpolation sequence `initializeForFirstCellX`, `advanceCellX`,
`selectCellYZ`, `updateForY`, `updateForX`, `updateForZ`, `swapSlices`, and
`stopInterpolation`; its protected `getInterpolatedDensity` is exposed only by
a project-owned subclass. The live chunk's cached `NoiseChunk` is not mutated
by validation. Honest and deliberately corrupted client runtime fixtures both
reached the existing application/fallback boundary without a new Mixin error.

---

## 6. Candidate target: result application

Status: `IMPLEMENTED AND RUNTIME-VERIFIED` — density-only substitution keeps
all authoritative mutations in vanilla server code (2026-09-02)

Goal:

Identify where a returned intermediate result can be applied while preserving all downstream vanilla assumptions.

Questions:

```text
Which block states are expected to exist?
Which heightmaps must be updated?
Which post-processing lists must be populated?
Are light-source markers needed?
Does the stage lock chunk sections?
Which thread must perform application?
```

Verified findings:

`NoiseBasedChunkGenerator.doFill` currently performs all of the following
while the relevant sections are acquired:

```text
LevelChunkSection.setBlockState(..., false)
Heightmap.Types.OCEAN_FLOOR_WG update
Heightmap.Types.WORLD_SURFACE_WG update
ChunkAccess.markPosForPostProcessing(...) for selected fluids
```

It also reuses the resulting `NoiseChunk` in later surface and carver work via
`ChunkAccess.getOrCreateNoiseChunk`. Phase 2 therefore preserves that exact
object and supplies only its `fullNoiseDensity` cache cells. The original
`fillFromNoise` future still acquires/releases sections and performs all writes;
the remote handler never writes a block directly. The field is cleared at
future completion, leaving the normal downstream `NoiseChunk` lifecycle intact.

---

## 7. Preferred Mixin shape

Keep hooks small.

Preferred:

```text
@Inject / WrapMethod / WrapOperation / Redirect
     |
     v
Project-owned service
```

Avoid:

```text
Huge copied vanilla method inside Mixin
```

A Mixin should ideally:

1. extract inputs
2. delegate to `RemoteWorldgenManager`
3. return/bridge a future
4. preserve vanilla fallback

---

### Seed-confidentiality recorder/replayer hooks

Status: `IMPLEMENTED, TEST-LOADED, AND SERVER-LOADED` — Minecraft 26.2
generated source, Loom 1.17.20 (2026-09-03)

Fabric and vanilla expose no event around individual seeded density leaves.
Most concrete density-function records are also non-public, while copying the
complete graph evaluator would duplicate a large vanilla implementation. Two
minimal research hooks are therefore used:

```text
net.minecraft.world.level.levelgen.synth.NormalNoise
public double getValue(double x, double y, double z)
descriptor: (DDD)D

net.minecraft.world.level.levelgen.synth.BlendedNoise
public double compute(DensityFunction.FunctionContext context)
descriptor:
  (Lnet/minecraft/world/level/levelgen/DensityFunction$FunctionContext;)D
```

`NormalNoiseSeedTraceMixin` and `BlendedNoiseSeedTraceMixin` inspect only a
project-owned `ThreadLocal` session. With no session, they do not cancel or
alter vanilla return values. Recording captures the registered leaf ID, exact
input bits, and exact output bits at return. Replay validates kind, ID, call
order, and inputs at method entry before supplying the recorded value.

The trace implementation is bounded, thread-confined, rejects nesting and
unregistered/unwired leaves, and requires complete consumption. Start/close
logs expose only bounds and entry counts. It does not log a seed or any leaf
values. Its project-owned transcript and unregistered job draft now have
bounded binary codecs. The server-only HMAC job binding and authorization
envelope are also project-owned; these add no Minecraft hook and no Fabric
payload is registered.

The owner-bound seeded-leaf authority uses Fabric server lifecycle, connection,
and end-tick events for context/key rotation, cancellation, and expiry. It does
not introduce or alter a Minecraft Mixin target. Logs contain generation and
counts only, never context IDs, tags, keys, transcript values, or a seed.
Its world-global disclosure ledger resolves the path from source-verified
`MinecraftServer.getWorldPath(LevelResource.DATA)` and stores counters only.
Reload/disconnect admission epochs and bounded off-thread result validation are
project-owned concurrency code and add no injection.

The seed-free result DTO, bounded RAW/DEFLATE codec, and one-shot server result
gate are also project-owned code. They add no Minecraft Mixin and remain
unregistered with Fabric. Its transcript-free geometry/value projection can be
checked by the existing separate `NoiseChunk` validator, whose seeded-leaf
overload adds no target or injection. No live seeded-leaf path invokes the
validator or installation Mixin yet. `SeededLeafJobSpecRecorder` and the client
computer reuse the same public `NoiseChunk` constructor/traversal methods already
verified for the protocol-v2 sampler. `RemoteDensityField` now carries generic
seed-free geometry so a `VALIDATED` seeded-leaf result can eventually reuse the
existing `NoiseChunkRemoteDensityMixin`; the target method and descriptor are
unchanged. The original hook/descriptor has prior runtime evidence, but the
generic field refactor itself awaits the delegated compile, regression suite,
and single-PC runtime smoke described in `TEST_RESULTS_LATEST.md`.

Fabric JUnit proves that a trace recorded from seed `8675309` reproduces all
interpolated density bits with an unrelated dummy seed for both a 16-block
slice and a standard 384-block negative-coordinate chunk. A real remote-disabled
dedicated server generated its 25 spawn NOISE chunks and shut down cleanly with
no Mixin error.

---

## 8. Fallback design constraint

Do not design an injection that destroys access to the original behavior before the remote result is known to be usable.

The fallback must be able to execute the equivalent vanilla path.

Potential patterns should be evaluated after seeing the exact 26.2 call graph.

---

## 9. Runtime verification checklist

For every new worldgen Mixin:

- [ ] clean build
- [ ] client/server starts
- [ ] no Mixin apply error
- [ ] hook log appears
- [ ] correct chunk coordinate logged
- [ ] expected thread name logged
- [ ] vanilla path still works when remote disabled
- [ ] forced timeout uses fallback
- [ ] test world can be reopened
- [ ] no obvious chunk corruption

Phase 1 local-backend run on 2026-09-01:

- [x] clean build
- [x] dedicated server starts
- [x] no Mixin apply error
- [x] local backend enable log appears
- [x] correct chunk coordinates logged
- [x] completion threads are project-owned `CAWG-LocalWorldgen-*` workers
- [x] vanilla mode remains the default
- [x] executor rejection unit test uses vanilla fallback
- [x] generated local test world reopened after shutdown
- [x] 331/331 NOISE-stage canonical digests match vanilla
- [x] benchmark wrapper emits matched queue/compute/CPU records only when enabled
- [x] three 648-task vanilla/local benchmark pairs complete without failures
- [x] revised async ForkJoin scheduler also matches 331/331 vanilla digests
- [x] tick-health logging uses verified Fabric events without a new project Mixin
- [x] one-pair tick smoke captures 19 active / 61 admitted local interval peaks
- [x] three-pair tick/CPU fixture completes 3,888 tasks without failures
- [x] worker-proportional admission caps the 19-worker default-ratio peak at 38
- [x] benchmark records distinguish 586 local-pool and 62 vanilla-fallback tasks
- [x] fallback warnings are rate-limited while exact counters remain available
- [x] current dedicated-pool policy is recorded as failing Gate 2 performance/tick
- [x] delegate backend returns the exact captured vanilla executor object
- [x] delegate runtime route is `vanilla_delegate` on the vanilla scheduler
- [x] delegate mode matches 331/331 vanilla canonical digests
- [x] three 648-task vanilla/delegate pairs complete without failures
- [x] backend-selection seam passes Gate 2; dedicated local pool remains rejected

Phase 2 trusted-client run on 2026-09-02:

- [x] clean build and Fabric JUnit Mixin loading
- [x] dedicated server and real client start without Mixin application errors
- [x] worker handshake, request, 98,304-sample result, apply, and completion logs
- [x] heavy client computation runs on `CAWG-RemoteWorldgen-1`
- [x] remote-disabled server uses the vanilla/local path
- [x] forced 500 ms watchdog timeout completes local fallback
- [x] late result is rejected as `EXPIRED`
- [x] client remains connected and completes later remote work after fallback
- [x] generated worlds save and reopen cleanly
- [x] seven remote-applied NOISE digests match independent local results (`7/7`)
- [x] server retains aquifer, ore, block-write, heightmap, and post-process logic

Phase 3 compressed transport/cache run on 2026-09-03:

- [x] no additional Minecraft Mixin target is introduced
- [x] DEFLATE decoding completes before the existing density installation hook
- [x] cache entries contain only immutable density values and context-rich keys
- [x] seven compressed remote-applied digests match local output (`7/7`)

Phase 4 player-owned prediction run on 2026-09-03:

- [x] no additional Minecraft Mixin target is introduced
- [x] generated public APIs and effective-view clamp are source-verified
- [x] prediction does not request or advance Minecraft chunk stages
- [x] three consumed predicted-cache digests match local output (`3/3`)

Phase 5 sampled validation run on 2026-09-03:

- [x] no additional Minecraft Mixin target is introduced
- [x] validator API sequence is verified against generated 26.2 source
- [x] four honest results pass bit-exact sampled recomputation
- [x] one deliberately corrupted result is rejected before installation
- [x] rejected target completes through the original local NOISE path

Seed-confidentiality hardening:

- [x] no additional Minecraft Mixin target is introduced by the fail-closed policy
- [x] generated `RandomState`, `NormalNoise`, `PerlinNoise`, and `ImprovedNoise` seed dependencies are documented
- [x] `DENY` mode remains entirely on the existing local fallback path
- [x] Overworld `finalDensity` seed-leaf inventory is implemented without a Mixin
- [x] `NormalNoise.getValue(DDD)D` and `BlendedNoise.compute(FunctionContext)D` are source-verified
- [x] recorder/replayer hooks apply in Fabric JUnit and a real dedicated server
- [x] remote-disabled spawn generation completes 25/25 NOISE stages with no active trace
- [x] transcript/job/authentication codecs add no Minecraft Mixin target or runtime registration
- [x] seeded-leaf authority lifecycle uses Fabric events without a new Mixin
- [x] seeded-leaf result codec/admission gate adds no Mixin or runtime payload registration
- [x] lifecycle logs start/stop around a graceful dedicated-server run with 25/25 spawn NOISE completions
- [ ] client/runtime networking must not be added before the transcript security gate

---

## 10. Version-change policy

2026-09-20: the existing `ServerChunkCacheFixtureWaitMixin` wraps trusted-raw
admission as well as fixture admission. The two `MainThreadExecutor.managedBlock`
targets and descriptors are unchanged and were rechecked in generated 26.2
source. Pending raw jobs fall back without timeout quarantine, and nested waits
restore admission in `finally`. See WORLDGEN_PIPELINE section 20. Runtime
verification of the added route is pending.

When updating Minecraft:

1. Set all target statuses to `UNVERIFIED`.
2. Regenerate sources.
3. Re-check every target.
4. Update descriptors and findings.
5. Re-run deterministic tests.

Never assume a Mixin target survived a Minecraft update unchanged.
## 2026-10-03 timing-only experiment

P and Q reuse alpha.7-dev.3/protocol9's verified Minecraft26.3 targets and exact
O artifacts. No new game target or Mixin is introduced. Q exposes the existing
bounded GenerationPrefetchQueue lookahead rotation through the physical test
harness. Q completed1,802 matching digests and limited FULL/receipt improvement,
with CPU increasing. It is not a beta readiness result.

## X actual-stage admission (alpha.7-dev.8, 2026-10-04)

No new or changed Mixin descriptor/target. The original actual TERRAIN wrapper
captures already evaluated context; registration uses the existing coalesced
server dispatcher. Verified generated26.3 BlockableEventLoop.schedule at92
enqueues/unparks without waiting, execute at98 may run inline; MinecraftServer
wrapRunnable at866 returns TickTask. X retains explicit schedule/wrapRunnable
and original section/executor ownership; it does not send from Worker-Main.
X5 focused methods/three builds and Fabric1,813 matching terrain digests passed.
Native X gate142525-576 also passed four fresh runtimes: Forge1,987/NeoForge1,971
shared digests,zero mismatch, both-owner full applications and the new actual-stage
route used after the workload marker (8/28 new-lane full applications). No native
performance/modpack claim. V evidence retains its historical identity.
