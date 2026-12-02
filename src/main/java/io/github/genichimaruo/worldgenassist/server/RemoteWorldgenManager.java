package io.github.genichimaruo.worldgenassist.server;

import java.security.SecureRandom;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Supplier;
import java.util.function.Consumer;

import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import net.minecraft.world.level.levelgen.NoiseSettings;

import io.github.genichimaruo.worldgenassist.WorldgenAssist;
import io.github.genichimaruo.worldgenassist.common.TerrainDensityJob;
import io.github.genichimaruo.worldgenassist.common.TerrainDensityResult;
import io.github.genichimaruo.worldgenassist.common.TerrainDensityResultEnvelope;
import io.github.genichimaruo.worldgenassist.common.TerrainJobIdentity;
import io.github.genichimaruo.worldgenassist.common.WorldgenContextFingerprint;
import io.github.genichimaruo.worldgenassist.common.WorldgenProtocolVersion;
import io.github.genichimaruo.worldgenassist.network.TerrainJobFailurePayload;
import io.github.genichimaruo.worldgenassist.network.TerrainJobResultPayload;
import io.github.genichimaruo.worldgenassist.network.WorkerAcceptedPayload;
import io.github.genichimaruo.worldgenassist.network.WorkerHelloPayload;

public final class RemoteWorldgenManager {
	private static RemoteWorldgenManager instance;

	private final RemoteWorldgenConfig config;
	private final RemoteJobCoordinator coordinator;
	private final ScheduledExecutorService timeoutWatchdog;
	private final AdaptiveDemandWait demandWait;
	private final java.util.concurrent.atomic.AtomicReference<PrefetchDispatch> prefetchDispatchQueued = new java.util.concurrent.atomic.AtomicReference<>();
	private final ThreadPoolExecutor resultDecoder;
	private final ThreadPoolExecutor validationExecutor;
	private final BoundedRemotePreparation<RemoteDensityValidator.Prepared, TerrainDensityResult> preparation;
	private final RemotePipelineOptions pipelineOptions = RemotePipelineOptions.current();
	private final boolean placementEnabled = RemotePipelineOptions.terrainPlacement() && !pipelineOptions.readySurfaceOnly();
	private final Map<CompleteAuditContext, TerrainPlacement> placements = new java.util.HashMap<>();
	private final java.util.concurrent.atomic.AtomicInteger localTerrainInFlight = new java.util.concurrent.atomic.AtomicInteger();
	private final int prefetchLookahead = RemotePipelineOptions.prefetchLookahead();
	private final int ownerWindow = RemotePipelineOptions.ownerWindow();
	private final GenerationPrefetchQueue generationCandidates;
	private final long prefetchHintRetentionNanos;
	private final QueuedTerrainAdmission<RemoteDensityResultCache.Key, RemoteWorldgenEligibility.SpeculativeContext> queuedTerrain;
	private final Set<RemoteDensityResultCache.Key> dispatching = ConcurrentHashMap.newKeySet();
	private final RemoteDensityResultCache resultCache;
	private final PlayerOwnedChunkPredictor predictor = new PlayerOwnedChunkPredictor();
	private final Map<ResourceKey<Level>, WorldgenContextFingerprint> contextFingerprints = new ConcurrentHashMap<>();
	private final Set<ResourceKey<Level>> fingerprintPreparation = ConcurrentHashMap.newKeySet();
	private final Map<UUID, ResultTransferMetrics> transferMetrics = new ConcurrentHashMap<>();
	private final Map<RemoteDensityResultCache.Key, PredictionAttempt> predictedJobs = new ConcurrentHashMap<>();
	private final AtomicLong cacheGeneration = new AtomicLong();
	private final Object resultStateLock = new Object();
	private final StartedTerrain<RemoteDensityResultCache.Key> startedTerrain;
	private final SecureRandom validationRandom = new SecureRandom();
	private final CompleteTerrainAuditPolicy<CompleteAuditContext> completeAudits;
	private final boolean peerVerification = CompleteTerrainVerificationMode.peerRequested();
	private final boolean earlyBiomes;
	private final boolean authoritativeBiomeInputs = Boolean.parseBoolean(System.getProperty(
		"worldgen_assist.remote.authoritative_biomes",System.getenv("WORLDGEN_ASSIST_REMOTE_AUTHORITATIVE_BIOMES")));
	private final EarlyBiomePairs<RemoteDensityResultCache.Key> earlyBiomePairs;
	private final boolean prepareSectionsOnDecoder = Boolean.parseBoolean(System.getProperty(
		"worldgen_assist.remote.prepare_sections", System.getenv("WORLDGEN_ASSIST_REMOTE_PREPARE_SECTIONS")));
	/** Only the owned validation executor computes; lifecycle mutations use resultStateLock. */
	private final Map<CompleteAuditContext, io.github.genichimaruo.worldgenassist.common.PrivateTerrainComputer> completeAuditComputers = new java.util.HashMap<>();
	private long predictionTicks;
	private volatile List<PlayerChunkDemand> demands = List.of();
	private final Map<UUID, Long> ownerGenerations = new ConcurrentHashMap<>();
	private final AtomicLong nextOwnerGeneration = new AtomicLong();
	private final boolean diagnostics = Boolean.getBoolean("worldgen_assist.remote.diagnostics");
	private final boolean traceJobs = Boolean.parseBoolean(System.getProperty("worldgen_assist.remote.trace_jobs", Boolean.toString(diagnostics)));
	private final LongAdder loadHints = new LongAdder();
	private final LongAdder taskHints = new LongAdder();
	private final LongAdder dependencyHints = new LongAdder();
	private final LongAdder capacityLimitedRefills = new LongAdder();
	private void trace(String format,Object... arguments) {
		if(traceJobs)WorldgenAssist.LOGGER.info(format,arguments);
	}
	private final LongAdder noOwnerFallbacks = new LongAdder();
	private final LongAdder ineligibleFallbacks = new LongAdder();
	private final LongAdder noCapacityFallbacks = new LongAdder();
	private final LongAdder submittedJobs = new LongAdder();
	private long diagnosticTicks;
	private final LongAdder prefetchSent = new LongAdder();
	private final LongAdder prefetchUsed = new LongAdder();
	private final LongAdder demandWaitExpired = new LongAdder();
	private final LongAdder lateResultsDiscarded = new LongAdder();
	private volatile MinecraftServer server;

	private RemoteWorldgenManager(RemoteWorldgenConfig config, RemoteJobSender sender) {
		this.config = config;
		this.earlyBiomes = config.remoteExecutionEnabled() && peerVerification && Boolean.parseBoolean(System.getProperty(
			"worldgen_assist.remote.allow_remote_biomes", System.getenv("WORLDGEN_ASSIST_REMOTE_ALLOW_REMOTE_BIOMES")));
		this.earlyBiomePairs = new EarlyBiomePairs<>(Math.max(2, config.maxInFlightJobs()));
		WorldgenAssist.LOGGER.info("[CAWG] biome.policy early={} consumption=ready_only", earlyBiomes);
		WorldgenAssist.LOGGER.info("[CAWG] biome_inputs.policy demand={} speculative=private",authoritativeBiomeInputs);
		this.coordinator = new RemoteJobCoordinator(config, sender);
		this.resultCache = new RemoteDensityResultCache(config.cacheEntries(), config.jobTimeout().toNanos());
		this.startedTerrain = new StartedTerrain<>(16_384, config.jobTimeout().toNanos());
		this.generationCandidates = new GenerationPrefetchQueue(RemotePipelineOptions.prefetchCapacity(config.maxInFlightJobs()),
			placementEnabled && io.github.genichimaruo.worldgenassist.common.CompleteTerrainMode.requested());
		this.prefetchHintRetentionNanos = RemotePipelineOptions.prefetchHintNanos(config.jobTimeout());
		this.queuedTerrain = new QueuedTerrainAdmission<>(config.maxInFlightJobs());
		WorldgenAssist.LOGGER.info("[CAWG] prefetch.policy lookahead={} capacity={} hint_retention_ms={} dispatch_limit={}", prefetchLookahead,
			RemotePipelineOptions.prefetchCapacity(config.maxInFlightJobs()), prefetchHintRetentionNanos / 1_000_000L,
			config.maxInFlightJobs() * 4);
		WorldgenAssist.LOGGER.info("[CAWG] pipeline.window owner={} total={} refill_watermark={}", ownerWindow, config.maxInFlightJobs(), RemotePipelineOptions.refillWatermark(config.maxInFlightJobs(), ownerWindow));
		this.validationExecutor = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
			new ArrayBlockingQueue<>(config.maxInFlightJobs()), task -> {
				Thread thread = new Thread(task, "CAWG-RemoteValidation"); thread.setDaemon(true); return thread;
			}, new ThreadPoolExecutor.AbortPolicy());
		this.preparation = new BoundedRemotePreparation<>(config.maxInFlightJobs(), validationExecutor);
		this.completeAudits = new CompleteTerrainAuditPolicy<>(config.maxInFlightJobs(), (int bound) -> validationRandom.nextInt(bound));
		WorldgenAssist.LOGGER.info("[CAWG] complete.verification mode={} initial_audits=2 server_denominator=8 peer_denominator=64",
			peerVerification ? "peer" : "server");
		this.timeoutWatchdog = Executors.newSingleThreadScheduledExecutor(task -> {
			Thread thread = new Thread(task, "CAWG-RemoteTimeout");
			thread.setDaemon(true);
			return thread;
		});
		this.demandWait = new AdaptiveDemandWait(timeoutWatchdog, System::nanoTime);
		this.resultDecoder = new ThreadPoolExecutor(
			Math.min(2, config.maxInFlightJobs()),
			Math.min(2, config.maxInFlightJobs()),
			0L,
			TimeUnit.MILLISECONDS,
			new ArrayBlockingQueue<>(config.maxInFlightJobs()),
			task -> {
				Thread thread = new Thread(task, "CAWG-RemoteDecode");
				thread.setDaemon(true);
				return thread;
			},
			new ThreadPoolExecutor.AbortPolicy()
		);
	}

	public static synchronized void register(RemoteWorldgenConfig config, RemoteJobSender sender, Consumer<RemoteWorldgenManager> hooks) {
		if (instance != null) {
			throw new IllegalStateException("RemoteWorldgenManager is already registered");
		}
		RemoteWorldgenManager manager = new RemoteWorldgenManager(config, sender);
		instance = manager;
		hooks.accept(manager);
		manager.startTimeoutWatchdog();
	}

	public static CompletableFuture<ChunkAccess> generateNoiseOrFallback(
		WorldGenContext context,
		ChunkStep step,
		StaticCache2D<GenerationChunkHolder> chunks,
		ChunkAccess chunk,
		Supplier<CompletableFuture<ChunkAccess>> localFallback
	) {
		RemoteWorldgenManager manager = instance;
		if (manager == null) return invokeFallback(localFallback);
		long generation=manager.cacheGeneration.get();
		var result=manager.earlyBiomes
			? manager.coordinator.withJobBatchResult(() -> manager.generate(context,step,chunks,chunk,localFallback))
			: manager.generate(context,step,chunks,chunk,localFallback);
		if (!manager.config.remoteExecutionEnabled()) return result;
		return result.whenComplete((generated,error)->{
			if (generation!=manager.cacheGeneration.get()) return;
			manager.discardAhead(context.level().dimension().identifier(),chunk.getPos(),generation);
			manager.requestPrefetchDispatch();
		});
	}
	/** Ready-only first-phase reuse; no new job, ticket, or response wait at BIOMES. */
	public static CompletableFuture<ChunkAccess> generateBiomesOrFallback(WorldGenContext context, ChunkStep step,
		StaticCache2D<GenerationChunkHolder> chunks, ChunkAccess chunk, Supplier<CompletableFuture<ChunkAccess>> local) {
		RemoteWorldgenManager manager = instance;
		if (manager == null || !manager.earlyBiomes || context.level().getServer() != manager.server) return invokeFallback(local);
		BiomeCandidate candidate;
		try { candidate = manager.biomeCandidate(context, step, chunks, chunk); }
		catch (RuntimeException rejected) { return invokeFallback(local); }
		if (candidate == null) return invokeFallback(local);
		return CompletableFuture.supplyAsync(() -> {
			long started = System.nanoTime(); EarlyBiomeApplicator.Prepared prepared;
			try {
				prepared = EarlyBiomeApplicator.prepare(candidate.data(), chunk,
					(net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator)context.generator(), context.level().registryAccess(), candidate.authority());
			} catch (java.util.concurrent.CancellationException unavailable) {
				manager.trace("[CAWG] biome.apply_unavailable id={} reason=obsolete_authority", candidate.jobId());
				return invokeFallback(local);
			} catch (RuntimeException rejected) {
				manager.trace("[CAWG] biome.apply_rejected id={} chunk={},{} reason={}", candidate.jobId(), chunk.getPos().x(), chunk.getPos().z(), rejected.getClass().getSimpleName());
				return invokeFallback(local);
			}
			// Never invoke vanilla after the first live write, even if an unexpected original hook fails.
			if (!prepared.apply()) return invokeFallback(local);
			WorldgenAssist.LOGGER.info("[CAWG] biome.applied id={} chunk={},{} source={} apply_ms={}", candidate.jobId(),
				chunk.getPos().x(), chunk.getPos().z(), candidate.source(), (System.nanoTime() - started) / 1_000_000.0);
			return CompletableFuture.completedFuture(chunk);
		}, net.minecraft.util.Util.backgroundExecutor().forName("createBiomes")).thenCompose(future -> future);
	}
	private BiomeCandidate biomeCandidate(WorldGenContext context, ChunkStep step, StaticCache2D<GenerationChunkHolder> chunks, ChunkAccess chunk) {
		if (context.generator().getClass() != net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator.class
			|| chunk.isOldNoiseGeneration() || chunk.getBelowZeroRetrogen() != null) return null;
		var eligible = RemoteWorldgenEligibility.evaluatePrediction(context.level());
		if (eligible.isEmpty() || !net.minecraft.world.level.levelgen.blending.Blender.of(
			new net.minecraft.server.level.WorldGenRegion(context.level(), chunks, step, chunk)).isEmpty()) return null;
		var demand = PlayerChunkDemand.selectGeneration(demands, context.level().dimension().identifier(), chunk.getPos().x(), chunk.getPos().z()).orElse(null);
		if (demand == null) return null;
		var spec = eligible.orElseThrow();
		var fingerprint = contextFingerprints.computeIfAbsent(context.level().dimension(),
			ignored -> WorldgenContextFingerprintFactory.create(spec.level(), spec.generator()));
		var key = createCacheKey(demand.ownerId(), spec.level(), chunk.getPos(), fingerprint,
			spec.settings().unwrapKey().orElseThrow().identifier(), spec.noise(), io.github.genichimaruo.worldgenassist.common.TerrainWorkKind.COMPLETE_TERRAIN,
			io.github.genichimaruo.worldgenassist.common.TerrainBeardifierData.EMPTY);
		if (!currentCacheKey(key)) return null;
		var cached = resultCache.peekResult(key);
		if (cached.isPresent()) {
			var result = cached.orElseThrow(); var data = result.completeTerrain().centerBiomes();
			if (data != null && result.hasVerifiedCenterBiomes()) {
				return new BiomeCandidate(result.identity().jobId(), data, "complete_cache", () -> {
					if (!currentCacheKey(key)) throw new java.util.concurrent.CancellationException("Cached biome context expired");
					if (resultCache.peekResult(key).orElse(null) != result) throw new java.util.concurrent.CancellationException("Cached biome TTL or entry expired");
					result.requireCurrentAuthority();
				});
			}
		}
		var pair = earlyBiomePairs.get(key).orElse(null);
		if (pair == null) return null;
		var data = pair.ready().orElse(null);
		return data == null ? null : new BiomeCandidate(pair.primaryId(), data, "early_peer", () -> {
			if (!currentCacheKey(key)) throw new java.util.concurrent.CancellationException("Early biome context expired");
			pair.requireCurrent();
		});
	}
	private record BiomeCandidate(UUID jobId, io.github.genichimaruo.worldgenassist.common.CompleteBiomeData data,
		String source, Runnable authority) { }

	public static void observeGeneration(WorldGenContext context, ChunkAccess chunk) {
		observeCandidate(context,chunk,false);
	}
	public static boolean observesChunkLoads() {
		RemoteWorldgenManager manager=instance;
		return manager!=null && manager.config.remoteExecutionEnabled() && manager.pipelineOptions.prefetch()
			&& manager.config.cacheEntries()>0;
	}
	public static void observeChunkLoaded(WorldGenContext context,ChunkAccess chunk) {
		if(chunk.getPersistedStatus().isBefore(net.minecraft.world.level.chunk.status.ChunkStatus.TERRAIN))
			observeCandidate(context,chunk,true);
	}
	public static void observeTerrainRequested(WorldGenContext context,
		net.minecraft.world.level.chunk.status.ChunkStatus target,net.minecraft.server.level.ChunkGenerationTask task) {
		RemoteWorldgenManager manager=instance;
		if(manager==null || !observesChunkLoads() || context.level().getServer()!=manager.server
			|| context.generator().getClass()!=net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator.class) return;
		if (target.isBefore(net.minecraft.world.level.chunk.status.ChunkStatus.TERRAIN)) return;
		var center = task.getCenter().getPos();
		boolean[] added = {false};
		java.util.function.Consumer<GenerationChunkHolder> observe = holder -> {
			if (!GenerationPrefetchQueue.targetsUnfinishedTerrain(target, holder.getPersistedStatus())) return;
			ChunkPos pos = holder.getPos();
			PlayerChunkDemand.selectGeneration(manager.demands, context.level().dimension().identifier(), pos.x(), pos.z())
				.ifPresent(demand -> {
					manager.taskHints.increment();
					if (!pos.equals(center)) manager.dependencyHints.increment();
					added[0] |= manager.generationCandidates.offer(demand, pos.x(), pos.z(), manager.cacheGeneration.get(),
						manager.ownerGenerations.getOrDefault(demand.ownerId(), -1L),
						System.nanoTime() + manager.prefetchHintRetentionNanos, true, !pos.equals(center));
				});
		};
		if (task instanceof TerrainTaskHintSource source) source.worldgenAssist$visitTerrainCandidates(observe);
		else observe.accept(task.getCenter());
		if (added[0]) manager.requestPrefetchDispatch();
	}
	private static void observeCandidate(WorldGenContext context,ChunkAccess chunk,boolean fromLoad) {
		RemoteWorldgenManager manager = instance;
		if (manager == null || !manager.config.remoteExecutionEnabled() || !manager.pipelineOptions.prefetch()
			|| context.level().getServer()!=manager.server
			|| manager.config.cacheEntries() == 0 || chunk.isOldNoiseGeneration() || chunk.getBelowZeroRetrogen() != null
			|| context.generator().getClass() != net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator.class) return;
		ChunkPos pos = chunk.getPos();
		PlayerChunkDemand.selectGeneration(manager.demands, context.level().dimension().identifier(), pos.x(), pos.z())
			.ifPresent(demand -> {
				if(fromLoad)manager.loadHints.increment();
				manager.generationCandidates.offer(demand, pos.x(), pos.z(),
					manager.cacheGeneration.get(), manager.ownerGenerations.getOrDefault(demand.ownerId(), -1L),
					System.nanoTime() + manager.prefetchHintRetentionNanos);
				manager.requestPrefetchDispatch();
			});
	}

	public static void duringSynchronousChunkWait(Runnable wait) {
		RemoteWorldgenManager manager = instance;
		MinecraftServer current = manager == null ? null : manager.server;
		if (current == null || !current.isSameThread()) { wait.run(); return; }
		manager.coordinator.duringSynchronousChunkWait(() -> {
			manager.preparation.cancelAll();
			wait.run();
		});
	}

	public static MinecraftServer activeServer() {
		RemoteWorldgenManager manager = instance;
		return manager == null ? null : manager.server;
	}

	public static void onReloadStart() {
		RemoteWorldgenManager manager = instance;
		if (manager != null) manager.onDatapackReload();
	}

	public WorkerAcceptedPayload handleHello(UUID ownerId, WorkerHelloPayload payload) {
			WorkerAcceptedPayload response = coordinator.handleHello(ownerId, payload);
			if (response.accepted()) {
				ownerGenerations.computeIfAbsent(ownerId, ignored -> nextOwnerGeneration.incrementAndGet());
			} else { invalidateOwner(ownerId); }
			WorldgenAssist.LOGGER.info(
				"[CAWG] worker.register owner={} status={} requested_parallel={} version={}",
				ownerId,
				response.status(),
				payload.maxParallelJobs(),
				payload.implementationVersion()
			);
			return response;
	}

	public void handleResult(UUID ownerId, TerrainJobResultPayload payload) {
		acceptResult(ownerId, payload, System.nanoTime(), () -> true, "main");
	}
	public void handleBiomeResult(UUID ownerId, io.github.genichimaruo.worldgenassist.network.TerrainBiomeResultPayload payload) {
		receiveBiomeResultFromNetwork(ownerId, payload, () -> true);
	}
	/** Small first-phase replies use the same bounded decoder, never a live-world/network mutation. */
	public void receiveBiomeResultFromNetwork(UUID ownerId, io.github.genichimaruo.worldgenassist.network.TerrainBiomeResultPayload payload,
		java.util.function.BooleanSupplier currentConnection) {
		if (!earlyBiomes || !currentConnection.getAsBoolean()) return;
		try { resultDecoder.execute(() -> {
			if (!currentConnection.getAsBoolean()) return;
			EarlyBiomePairs.Pair pair = null;
			try {
				pair = earlyBiomePairs.receive(ownerId, payload, currentConnection);
				if (!currentConnection.getAsBoolean()) { earlyBiomePairs.remove(pair); return; }
				if (pair != null) trace("[CAWG] biome.received id={} ready={} names={}", payload.identity().jobId(), pair.ready().isPresent(), payload.biomes().names().size());
			} catch (RemoteDensityValidator.RemoteDensityValidationException error) {
				// The admitted owner changed its own first/final reply, rather than two private histories disagreeing.
				quarantineWorker(ownerId, payload.identity().jobId(), "biomes", "changed_biome_reply");
			}
		}); } catch (RejectedExecutionException error) {
			trace("[CAWG] biome.ingress_rejected id={} reason=decoder_capacity", payload.identity().jobId());
		}
	}

	/** Netty ingress only offers to a bounded decoder; it never reads player/world state. */
	public void receiveResultFromNetwork(UUID ownerId, TerrainJobResultPayload payload, long receivedNanos,
		java.util.function.BooleanSupplier currentConnection) {
		try {
			resultDecoder.execute(() -> acceptResult(ownerId, payload, receivedNanos, currentConnection, "network"));
		} catch (RejectedExecutionException error) {
			WorldgenAssist.LOGGER.warn("[CAWG] job.ingress_rejected id={} reason=decoder_capacity", payload.result().identity().jobId());
		}
	}

	private void acceptResult(UUID ownerId, TerrainJobResultPayload payload, long receivedNanos,
		java.util.function.BooleanSupplier currentConnection, String path) {
			if (!currentConnection.getAsBoolean()) return;
			long handlerStarted = System.nanoTime();
			TerrainDensityResultEnvelope envelope = payload.result();
			PendingTerrainJobRegistry.ResponseStatus status = coordinator.beginResult(ownerId, envelope.identity());
			if (status != PendingTerrainJobRegistry.ResponseStatus.ACCEPTED) {
				WorldgenAssist.LOGGER.warn(
					"[CAWG] job.result_rejected id={} owner={} status={}",
					envelope.identity().jobId(),
					ownerId,
					status
				);
				return;
			}
			try {
				trace("[CAWG] job.result_ingress id={} path={} ingress_queue_ms={} claim_ms={}",
					envelope.identity().jobId(), path, (handlerStarted - receivedNanos) / 1_000_000.0,
					(System.nanoTime() - handlerStarted) / 1_000_000.0);
				if (path.equals("network")) decodeResult(ownerId, envelope, receivedNanos, currentConnection);
				else resultDecoder.execute(() -> decodeResult(ownerId, envelope, receivedNanos, currentConnection));
			} catch (RejectedExecutionException error) {
				PendingTerrainJobRegistry.ResponseStatus failureStatus = coordinator.failClaimedResult(
					ownerId,
					envelope.identity(),
					error
				);
				WorldgenAssist.LOGGER.warn(
					"[CAWG] job.decode_rejected id={} owner={} status={} queue_size={}",
					envelope.identity().jobId(),
					ownerId,
					failureStatus,
					resultDecoder.getQueue().size()
				);
			}
	}

	public boolean acceptsFragment(UUID ownerId, TerrainJobIdentity identity) {
		return config.remoteExecutionEnabled()
			&& coordinator.inspectResult(ownerId, identity) == PendingTerrainJobRegistry.ResponseStatus.ACCEPTED;
	}

	public void handleFailure(UUID ownerId, TerrainJobFailurePayload payload) {
			PendingTerrainJobRegistry.ResponseStatus status = coordinator.handleFailure(ownerId, payload);
			WorldgenAssist.LOGGER.info(
				"[CAWG] job.client_rejected id={} owner={} reason={} status={}",
				payload.identity().jobId(),
				ownerId,
				payload.reason(),
				status
			);
	}

	public void onDisconnect(MinecraftServer currentServer, ServerPlayer disconnected) {
			ServerPlayer connected = currentServer.getPlayerList().getPlayer(disconnected.getUUID());
			if (connected != null && connected != disconnected) { return; }
			invalidateOwner(disconnected.getUUID());
			int cancelled = coordinator.disconnect(disconnected.getUUID());
			predictor.remove(disconnected.getUUID());
			if (cancelled > 0) {
				WorldgenAssist.LOGGER.info("[CAWG] worker.disconnect owner={} cancelled_jobs={}", disconnected.getUUID(), cancelled);
			}
	}

	public void onDimensionChanged(ServerPlayer player, ResourceKey<Level> origin, ResourceKey<Level> destination) {
			invalidateOwner(player.getUUID(), true);
			predictor.remove(player.getUUID());
			int cancelled = coordinator.cancelForDimensionChange(player.getUUID());
			WorldgenAssist.LOGGER.info("[CAWG] worker.dimension_changed owner={} from={} to={} cancelled_jobs={}",
				player.getUUID(), origin.identifier(), destination.identifier(), cancelled);
	}

	public void onServerStarting(MinecraftServer currentServer) {
			if (diagnostics) WorldgenAssist.LOGGER.info("[CAWG] server.cpu_context available_processors={}",
				Runtime.getRuntime().availableProcessors());
			demands = List.of();
			ownerGenerations.clear();
			server = currentServer;
			contextFingerprints.clear();
			clearResultState("server_starting");
	}

	public void onDatapackReload() {
			demands = List.of();
			int cancelled = coordinator.cancelAllForReload();
			contextFingerprints.clear();
			clearResultState("datapack_reload");
			if (cancelled > 0) {
				WorldgenAssist.LOGGER.info("[CAWG] datapack_reload cancelled_jobs={}", cancelled);
			}
	}

	public void onServerStopping() {
			if (diagnostics) {
			MinecraftServer stopping=server;
			Thread dump = new Thread(() -> {
				try { Thread.sleep(15_000L); }
				catch (InterruptedException error) { Thread.currentThread().interrupt(); return; }
				if (stopping!=null && server == stopping) {
					stopping.schedule(stopping.wrapRunnable(() -> ShutdownWorkDiagnostic.record(stopping)));
					for (var thread : java.lang.management.ManagementFactory.getThreadMXBean().dumpAllThreads(true, true)) {
						WorldgenAssist.LOGGER.warn("[CAWG] shutdown.thread_dump thread={} state={} owner={} stack={}",
							thread.getThreadName(), thread.getThreadState(), thread.getLockOwnerName(),
							java.util.Arrays.toString(thread.getStackTrace()));
					}
				}
			}, "CAWG-ShutdownDiagnostic");
			dump.setDaemon(true); dump.start();
			}
			demands = List.of();
			ownerGenerations.clear();
			int cancelled = coordinator.shutdown();
			contextFingerprints.clear();
			clearResultState("server_stopping");
			if (cancelled > 0) {
				WorldgenAssist.LOGGER.info("[CAWG] server.shutdown cancelled_jobs={}", cancelled);
			}
	}

	public void onServerStopped() { server = null; }

	public void onStartServerTick(MinecraftServer currentServer) { refreshDemands(currentServer); dispatchGenerationCandidates(currentServer); }

	private void requestPrefetchDispatch() {
		MinecraftServer current = server;
		if (current == null || !config.remoteExecutionEnabled() || !pipelineOptions.prefetch()
			|| (generationCandidates.size() == 0 && queuedTerrain.size() == 0)) return;
		long generation = cacheGeneration.get();
		PrefetchDispatch previous = prefetchDispatchQueued.get();
		if (previous != null && previous.server() == current && previous.generation() == generation) return;
		PrefetchDispatch dispatch = new PrefetchDispatch(current, generation);
		if (!prefetchDispatchQueued.compareAndSet(previous, dispatch)) return;
		try {
			current.schedule(current.wrapRunnable(() -> {
				if (!prefetchDispatchQueued.compareAndSet(dispatch, null)) return;
				if (server != current || generation != cacheGeneration.get()) return;
				refreshDemands(current);
				dispatchGenerationCandidates(current);
			}));
		} catch (RejectedExecutionException error) { prefetchDispatchQueued.compareAndSet(dispatch, null); }
	}

	public void onEndServerTick(MinecraftServer currentServer) {
			refreshDemands(currentServer);
			int expired = coordinator.expireTimedOut();
			// Connection replacement and physical owner-state cleanup both run on
			// the server thread. Cache access independently rejects quarantine as
			// soon as the watchdog marks it, including between server ticks.
			for (UUID ownerId : ownerGenerations.keySet()) {
				if (coordinator.isQuarantined(ownerId)) { invalidateOwner(ownerId); }
			}
			if (expired > 0) {
				logTimeout(expired, "server_tick");
			}
			if (diagnostics && ++diagnosticTicks % 200L == 0L) {
				WorldgenAssist.LOGGER.info("[CAWG] scheduler.summary ticks=200 no_owner={} ineligible={} no_capacity={} submitted={} pending={} decoder_queue={} validation_queue={} pipeline_pending={} candidates={} prefetch_sent={} prefetch_used={} demand_wait_expired={} late_results_discarded={} load_hints={} task_hints={} dependency_hints={} capacity_skips={}",
					noOwnerFallbacks.sumThenReset(), ineligibleFallbacks.sumThenReset(),
					noCapacityFallbacks.sumThenReset(), submittedJobs.sumThenReset(),
					coordinator.pendingCount(), resultDecoder.getQueue().size(), validationExecutor.getQueue().size(),
					preparation.size(), generationCandidates.size(), prefetchSent.sumThenReset(),
						prefetchUsed.sumThenReset(), demandWaitExpired.sumThenReset(), lateResultsDiscarded.sumThenReset(),loadHints.sumThenReset(),taskHints.sumThenReset(),dependencyHints.sumThenReset(),capacityLimitedRefills.sumThenReset());
			}
			if (config.predictionEnabled() && ++predictionTicks % config.predictionIntervalTicks() == 0L) {
				for (PlayerChunkDemand demand : demands) { predictForWorker(currentServer, demand.ownerId()); }
			}
	}

	private void refreshDemands(MinecraftServer currentServer) {
		// Publish immutable owner positions before level/chunk ticks as well as
		// after them, so fresh movement does not spend a tick using the old view.
		demands = coordinator.workerOwners().stream().map(owner -> currentServer.getPlayerList().getPlayer(owner))
			.filter(player -> player != null && !player.isChangingDimension() && !player.isSpectator()).map(player -> new PlayerChunkDemand(
				player.getUUID(), player.level().dimension().identifier(), player.chunkPosition().x(), player.chunkPosition().z(),
				Math.clamp(player.requestedViewDistance(), 2, currentServer.getPlayerList().getViewDistance()))).toList();
		for (var entry : predictedJobs.entrySet()) {
			var key = entry.getKey();
			if (!currentCacheKey(key) || demands.stream().noneMatch(d -> d.ownerId().equals(key.ownerId())
				&& d.dimension().equals(key.dimension()) && (entry.getValue().source().equals("prediction")
					? Math.max(Math.abs((long)d.chunkX() - key.chunkX()), Math.abs((long)d.chunkZ() - key.chunkZ()))
						<= d.viewDistance() + config.predictionLeadChunks() + 8
					: d.includesGeneration(key.dimension(), key.chunkX(), key.chunkZ())))) cancelAhead(key, entry.getValue());
		}
		resultCache.removeMatching(key -> !currentCacheKey(key) || demands.stream().noneMatch(d ->
			d.ownerId().equals(key.ownerId()) && d.dimension().equals(key.dimension())
			&& Math.max(Math.abs((long)d.chunkX() - key.chunkX()), Math.abs((long)d.chunkZ() - key.chunkZ()))
				<= d.viewDistance() + config.predictionLeadChunks() + 8));
	}

	private void dispatchGenerationCandidates(MinecraftServer currentServer) {
		if (!config.remoteExecutionEnabled() || !pipelineOptions.prefetch() || config.cacheEntries() == 0) return;
		if (generationCandidates.size() == 0 && queuedTerrain.size() == 0) return;
		// Avoid sorting hundreds of hints and creating an empty request batch while
		// every owner/global/preparation slot is occupied. This grants no lease;
		// callbacks and the next tick retry, and submission rechecks all bounds.
		boolean ownerAvailable = false;
		if (coordinator.pendingCount() < config.maxInFlightJobs() && preparation.size() < config.maxInFlightJobs()) {
			for (PlayerChunkDemand demand : demands) if (coordinator.ownerHasCapacity(demand.ownerId())) {
				ownerAvailable = true; break;
			}
		}
		if (!ownerAvailable) { capacityLimitedRefills.increment(); return; }
		// A little queued work keeps remote workers supplied; existing reservations
		// still enforce global/per-owner capacity. Stop before server queues fill.
		int refillWatermark = RemotePipelineOptions.refillWatermark(config.maxInFlightJobs(), ownerWindow);
		if (resultDecoder.getQueue().size() >= refillWatermark || validationExecutor.getQueue().size() >= refillWatermark) return;
		coordinator.withJobBatch(() -> {
			dispatchQueuedTerrain(refillWatermark);
			dispatchCandidateBatch(currentServer, refillWatermark);
		});
	}

	private void dispatchQueuedTerrain(int refillWatermark) {
		Set<UUID> fullOwners = new java.util.HashSet<>();
		for (var entry : queuedTerrain.ordered(System.nanoTime())) {
			if (validationExecutor.getQueue().size() >= refillWatermark) break;
			if (!queuedTerrain.contains(entry)) continue;
			var key = entry.key();
			// The snapshot came from actual eligibility, but movement, disconnect,
			// reload and a local start may invalidate it before this server task.
			if (!currentCacheKey(key) || startedTerrain.contains(key, System.nanoTime())
				|| !PlayerChunkDemand.selectGeneration(demands, key.dimension(), key.chunkX(), key.chunkZ())
					.map(d -> d.ownerId().equals(key.ownerId())).orElse(false)) {
				queuedTerrain.remove(entry); continue;
			}
			if (fullOwners.contains(entry.owner())) continue;
			if (submitPreparedAhead(entry.context(), key, "prefetch", false, "terrain_stage", entry.observedNanos())) {
				queuedTerrain.remove(entry);
				generationCandidates.remove(new GenerationPrefetchQueue.Position(key.dimension(), key.chunkX(), key.chunkZ()));
			} else fullOwners.add(entry.owner());
		}
	}

	private void dispatchCandidateBatch(MinecraftServer currentServer, int refillWatermark) {
		Set<UUID> fullOwners = new java.util.HashSet<>();
		for (var candidate : generationCandidates.ordered(demands, System.nanoTime(), prefetchLookahead, config.maxInFlightJobs() * 4)) {
			if (validationExecutor.getQueue().size() >= refillWatermark) break;
			if (fullOwners.contains(candidate.owner()) || !generationCandidates.contains(candidate)) continue;
			var pos = candidate.position();
			if (candidate.generation() != cacheGeneration.get() || candidate.ownerGeneration() !=
				ownerGenerations.getOrDefault(candidate.owner(), -2L)) { generationCandidates.remove(pos); continue; }
			ServerLevel level = currentServer.getLevel(ResourceKey.create(Registries.DIMENSION, pos.dimension()));
			if (level == null || !level.getWorldBorder().isWithinBounds(new ChunkPos(pos.x(), pos.z()))) {
				generationCandidates.remove(pos); continue;
			}
			if (submitAhead(level, candidate.owner(), new ChunkPos(pos.x(), pos.z()), "prefetch", false,candidate)) {
				if (!generationCandidates.contains(candidate)) {
					for (var entry : predictedJobs.entrySet()) if (entry.getKey().dimension().equals(pos.dimension())
						&& entry.getKey().chunkX() == pos.x() && entry.getKey().chunkZ() == pos.z()) cancelAhead(entry.getKey(), entry.getValue());
				}
				generationCandidates.remove(pos);
			} else fullOwners.add(candidate.owner());
		}
	}

	private boolean submitAhead(ServerLevel level, UUID owner, ChunkPos pos, String source, boolean reserveForDemand) {
		return submitAhead(level,owner,pos,source,reserveForDemand,null);
	}
	private boolean submitAhead(ServerLevel level, UUID owner, ChunkPos pos, String source, boolean reserveForDemand,
		GenerationPrefetchQueue.Candidate candidate) {
		if (((ReadyTerrainLookup)level.getChunkSource()).worldgenAssist$terrainReady(pos.x(),pos.z())) return true;
		var eligible = RemoteWorldgenEligibility.evaluatePrediction(level);
		if (eligible.isEmpty()) return false;
		var context = eligible.get();
		var fingerprint = contextFingerprints.get(level.dimension());
		if (fingerprint == null) {
			long generation = cacheGeneration.get();
			if (fingerprintPreparation.add(level.dimension())) {
				try {
					validationExecutor.execute(() -> {
						try {
							var prepared = WorldgenContextFingerprintFactory.create(level, context.generator());
							synchronized (resultStateLock) {
								if (generation == cacheGeneration.get()) contextFingerprints.putIfAbsent(level.dimension(), prepared);
							}
						} finally { fingerprintPreparation.remove(level.dimension()); requestPrefetchDispatch(); }
					});
				} catch (RejectedExecutionException error) { fingerprintPreparation.remove(level.dimension()); }
			}
			return false;
		}
		var settings = context.settings().unwrapKey().orElseThrow().identifier();
		var key = createCacheKey(owner, level, pos, fingerprint, settings, context.noise(),
			io.github.genichimaruo.worldgenassist.common.SurfaceDensityData.selectedKind(settings, context.settings().value()), context.shaping());
		if (candidate != null) {
			var placement = placementFor(key);
			if (placement != null && !placement.shouldPrefetch(candidate.hintIndex(),
				(System.nanoTime() - candidate.observedNanos()) / 1_000_000.0, localTerrainInFlight.get())) return true;
		}
		return submitPreparedAhead(context, key, source, reserveForDemand,
			candidate == null ? "prediction" : candidate.dependencyTask() ? "task_dependency" : candidate.earlyTask() ? "task" : "loaded",
			candidate == null ? 0L : candidate.observedNanos());
	}

	/** Called only by the existing server dispatcher, with a captured eligible
	 * graph or a server-evaluated prediction. No live chunk lookup for actual work. */
	private boolean submitPreparedAhead(RemoteWorldgenEligibility.SpeculativeContext context,
		RemoteDensityResultCache.Key key, String source, boolean reserveForDemand, String hint, long observedNanos) {
		var level = context.level();
		var owner = key.ownerId();
		var pos = new ChunkPos(key.chunkX(), key.chunkZ());
		var fingerprint = key.contextFingerprint();
		var settings = key.noiseSettings();
		if (!currentCacheKey(key)) return false;
		if (startedTerrain.contains(key,System.nanoTime())) return true;
		if (hasCachedResult(key) || predictedJobs.containsKey(key)) return true;
		if (!hasCompleteAuditCapacity(key)) return false;
		if (resultCache.size() + predictedJobs.size() >= config.cacheEntries() || !dispatching.add(key)) return false;
		var ticket = preparation.reserve(owner, Math.max(1, coordinator.ownerJobLimit(owner)));
		if (ticket == null) { dispatching.remove(key); return false; }
		try {
			long started = System.nanoTime();
			var submission = reserveForDemand
				? coordinator.trySubmitPredictionForOwner(owner, key.dimension(), pos.x(), pos.z(), fingerprint,
					identity -> createPredictionJob(identity, context, settings))
				: coordinator.trySubmitForOwner(owner, key.dimension(), pos.x(), pos.z(), fingerprint,
					identity -> createPredictionJob(identity, context, settings));
			if (submission.isEmpty()) { ticket.cancel(); return false; }
			var remote = submission.get();
			var validated = prepareValidation(remote, key, level, context.settings().value(), context.noise(), ticket, source, started);
			var abandoned = new java.util.concurrent.atomic.AtomicBoolean();
			var completed = validated.thenApply(result -> completePrediction(owner, remote.job(), result, key, started, abandoned, source));
			var attempt = new PredictionAttempt(owner, remote.job(), completed, source, validated, abandoned, started);
			predictedJobs.put(key, attempt);
			completed.whenComplete((value, error) -> {
				predictedJobs.remove(key, attempt);
				if (error != null) { validated.cancel(false); transferMetrics.remove(remote.job().identity().jobId()); }
			});
			if (!currentCacheKey(key)) { cancelAhead(key, attempt); return false; }
			if (startedTerrain.contains(key,System.nanoTime())) { cancelAhead(key,attempt); return true; }
			if (source.equals("prefetch")) prefetchSent.increment();
			trace("[CAWG] {}.sent id={} owner={} chunk={},{} samples={}",
				source, remote.job().identity().jobId(), owner, pos.x(), pos.z(), remote.job().sampleCount());
			WorldgenAssist.LOGGER.info("[CAWG] job.sent id={} chunk={},{} samples={} timeout_ms={} owner={} source={} hint={} candidate_age_ms={}",
				remote.job().identity().jobId(), pos.x(), pos.z(), remote.job().sampleCount(), config.jobTimeout().toMillis(), owner, source,
				hint, observedNanos == 0L ? 0.0 : (started-observedNanos)/1_000_000.0);
			return true;
		} catch (RuntimeException error) { ticket.cancel(); return false; }
		finally { dispatching.remove(key); }
	}

	private void cancelAhead(RemoteDensityResultCache.Key key, PredictionAttempt attempt) {
		boolean removed;
		synchronized (resultStateLock) {
			attempt.abandoned().set(true);
			removed = predictedJobs.remove(key, attempt);
			resultCache.remove(key);
		}
		if (removed) {
			attempt.result().cancel(false);
			attempt.validation().cancel(false);
			coordinator.cancelJob(attempt.ownerId(), attempt.job().identity());
			resultCache.remove(key);
		}
	}

	private void discardAhead(net.minecraft.resources.Identifier dimension, ChunkPos pos) {
		discardAhead(dimension,pos,-1L);
	}
	private void discardAhead(net.minecraft.resources.Identifier dimension, ChunkPos pos, long expectedGeneration) {
		java.util.List<java.util.Map.Entry<RemoteDensityResultCache.Key,PredictionAttempt>> discarded=new java.util.ArrayList<>();
		synchronized(resultStateLock) {
			if(expectedGeneration>=0&&expectedGeneration!=cacheGeneration.get())return;
			generationCandidates.remove(new GenerationPrefetchQueue.Position(dimension,pos.x(),pos.z()));
			for (var entry:predictedJobs.entrySet()) {
				var key=entry.getKey();
				if (key.dimension().equals(dimension)&&key.chunkX()==pos.x()&&key.chunkZ()==pos.z()) {
					entry.getValue().abandoned().set(true);
					if(predictedJobs.remove(key,entry.getValue()))discarded.add(entry);
				}
			}
			resultCache.removeMatching(key -> key.dimension().equals(dimension) && key.chunkX() == pos.x() && key.chunkZ() == pos.z());
		}
		for(var entry:discarded) {
			var attempt=entry.getValue();attempt.result().cancel(false);attempt.validation().cancel(false);
			coordinator.cancelJob(attempt.ownerId(),attempt.job().identity());
		}
	}

	/** An early EMPTY assumption must not occupy capacity once actual shaping is known. */
	private void discardIncompatibleShaping(RemoteDensityResultCache.Key actual) {
		var discarded = new java.util.ArrayList<java.util.Map.Entry<RemoteDensityResultCache.Key, PredictionAttempt>>();
		synchronized (resultStateLock) {
			if (!currentCacheKey(actual)) return;
			for (var entry : predictedJobs.entrySet()) {
				var key = entry.getKey();
				if (samePosition(key, actual) && !key.shaping().equals(actual.shaping())) {
					entry.getValue().abandoned().set(true);
					if (predictedJobs.remove(key, entry.getValue())) discarded.add(entry);
				}
			}
			resultCache.removeMatching(key -> samePosition(key, actual) && !key.shaping().equals(actual.shaping()));
		}
		for (var entry : discarded) {
			var attempt = entry.getValue(); attempt.result().cancel(false); attempt.validation().cancel(false);
			coordinator.cancelJob(attempt.ownerId(), attempt.job().identity());
		}
	}
	private static boolean samePosition(RemoteDensityResultCache.Key a, RemoteDensityResultCache.Key b) {
		return a.dimension().equals(b.dimension()) && a.chunkX() == b.chunkX() && a.chunkZ() == b.chunkZ();
	}
	private CompletableFuture<TerrainDensityResult> prepareValidation(RemoteJobCoordinator.Submission remote,
		RemoteDensityResultCache.Key key, ServerLevel level, net.minecraft.world.level.levelgen.NoiseGeneratorSettings settings,
		NoiseSettings noise, BoundedRemotePreparation<RemoteDensityValidator.Prepared, TerrainDensityResult>.Ticket ticket,
		String source, long started) {
		long queued = System.nanoTime();
		var randomState = level.getChunkSource().randomState();
		boolean completeTerrain = remote.job().workKind() == io.github.genichimaruo.worldgenassist.common.TerrainWorkKind.COMPLETE_TERRAIN;
		if (!remote.job().shaping().equals(key.shaping())) {
			ticket.cancel(); coordinator.cancelJob(remote.ownerId(), remote.job().identity());
			return CompletableFuture.failedFuture(new IllegalArgumentException("Assignment shaping differs from admitted key"));
		}
		CompleteTerrainAuditPolicy.Token<CompleteAuditContext> selected = null;
		PeerAttempt admittedPeer = null;
		try {
			PeerOffer offer = completeTerrain ? peerOffer(key) : null;
			selected = completeTerrain ? completeAudits.select(auditContext(key), remote.job().identity().jobId(),
				offer == null ? CompleteTerrainAuditPolicy.AUDIT_DENOMINATOR : CompleteTerrainAuditPolicy.PEER_AUDIT_DENOMINATOR) : null;
			if (offer != null && !selected.requiresFullAudit()) {
				admittedPeer = admitPeer(remote, offer);
				if (admittedPeer == null) selected = completeAudits.requireFullAudit(selected);
			}
		} catch (RuntimeException error) {
			if (selected != null) completeAudits.cancel(selected);
			if (admittedPeer != null) cancelPeer(admittedPeer);
			ticket.cancel(); coordinator.cancelJob(remote.ownerId(), remote.job().identity());
			return CompletableFuture.failedFuture(error);
		}
		final var audit = selected;
		final var peer = admittedPeer;
		EarlyBiomePairs.Pair registeredBiomes;
		try {
			registeredBiomes = earlyBiomes && peer != null && remote.job().earlyBiomes()
				? earlyBiomePairs.register(key, remote, peer.remote(), started + config.jobTimeout().toNanos(),
					() -> currentCacheKey(key) && currentCacheKey(peer.key())
						&& completeAudits.trusted(auditContext(key)) && completeAudits.trusted(auditContext(peer.key()))) : null;
		} catch (RuntimeException error) {
			if (audit != null) completeAudits.cancel(audit);
			if (peer != null) cancelPeer(peer);
			ticket.cancel(); coordinator.cancelJob(remote.ownerId(), remote.job().identity());
			return CompletableFuture.failedFuture(error);
		}
		final EarlyBiomePairs.Pair biomePair = registeredBiomes;
		CompletableFuture<TerrainDensityResult> incoming = remote.result();
		try {
		if (peer != null) {
			var peerKey = peer.key();
			var primaryIncoming = biomePair == null ? remote.result() : remote.result().thenApply(value -> checkEarlyBiomeFull(biomePair,value));
			var peerIncoming = biomePair == null ? peer.checked() : peer.checked().thenApply(value -> checkEarlyBiomeFull(biomePair,value));
			incoming = CompleteTerrainPeerVerifier.agree(new RemoteJobCoordinator.Submission(remote.ownerId(), remote.job(), primaryIncoming),
				new RemoteJobCoordinator.Submission(peer.remote().ownerId(), peer.remote().job(), peerIncoming),
				() -> currentCacheKey(key) && currentCacheKey(peerKey),
				() -> {
					if (currentCacheKey(key) && currentCacheKey(peerKey)) {
						coordinator.recordValidated(peerKey.ownerId());
						WorldgenAssist.LOGGER.info("[CAWG] job.peer_terrain_applied id={} peer_owner={}",
							remote.job().identity().jobId(), peerKey.ownerId());
					}
				}, error -> {
					quarantineWorker(remote.ownerId(), remote.job().identity().jobId(), "peer", "peer_terrain_mismatch");
					quarantineWorker(peerKey.ownerId(), peer.remote().job().identity().jobId(), "peer", "peer_terrain_mismatch");
				});
		}
		} catch (RuntimeException error) {
			earlyBiomePairs.remove(biomePair);
			if (audit != null) completeAudits.cancel(audit);
			if (peer != null) cancelPeer(peer);
			ticket.cancel(); coordinator.cancelJob(remote.ownerId(), remote.job().identity());
			return CompletableFuture.failedFuture(error);
		}
		final var incomingResult = incoming;
		java.util.function.Supplier<RemoteDensityValidator.Prepared> prepare = () -> {
			long prepareStarted = System.nanoTime();
			RemoteDensityValidator.Prepared prepared;
			if (completeTerrain) {
				if (!completeAudits.current(audit) || !currentCacheKey(key)) throw new java.util.concurrent.CancellationException("Obsolete full audit");
				io.github.genichimaruo.worldgenassist.common.CompleteTerrainData expected = null;
				if (audit.requiresFullAudit()) {
					var generator = RemoteWorldgenEligibility.noiseDelegate(level.getChunkSource().getGenerator());
					expected = completeAuditComputer(key, audit, level).compute(remote.job(), generator, randomState);
				}
				prepared = RemoteDensityValidator.Prepared.completeTerrain(remote.job(), expected, System.nanoTime() - prepareStarted);
			} else prepared = RemoteDensityValidator.prepare(remote.job(), pipelineOptions.prepareValidation()
				? config.validationSampleCells() : 0, randomState, settings, noise, validationRandom);
			trace("[CAWG] job.validation_ready id={} source={} prepare_queue_ms={} prepare_ms={}",
				remote.job().identity().jobId(), source, (prepareStarted - queued) / 1_000_000.0,
				prepared.prepareNanos() / 1_000_000.0);
			return prepared;
		};
		java.util.function.BiFunction<TerrainDensityResult, RemoteDensityValidator.Prepared, TerrainDensityResult> compare = (density, prepared) -> {
			if (!currentCacheKey(key)) throw new java.util.concurrent.CancellationException("Obsolete validation context");
			density.requireCurrentAuthority();
			long compareStarted = System.nanoTime();
			try {
				var metrics = completeTerrain || pipelineOptions.prepareValidation() ? prepared.compare(density)
					: RemoteDensityValidator.validate(remote.job(), density, config.validationSampleCells(),
						randomState, settings, noise, validationRandom);
				WorldgenAssist.LOGGER.info("[CAWG] job.validation_complete id={} source={} sampled_cells={} sampled_values={} validation_ms={} compare_ms={}",
					remote.job().identity().jobId(), source, metrics.sampledCells(), metrics.sampledValues(),
						metrics.elapsedNanos() / 1_000_000.0, (System.nanoTime() - compareStarted) / 1_000_000.0);
				synchronized (resultStateLock) {
					if (completeTerrain) {
						if (!currentCacheKey(key) || !completeAudits.accept(audit)) throw new java.util.concurrent.CancellationException("Full audit authority expired");
						WorldgenAssist.LOGGER.info("[CAWG] job.full_terrain_accepted id={} audited={} blocks={} verification={}",
							remote.job().identity().jobId(), audit.requiresFullAudit(), density.densityCount(),
							density.hasPeerVerification() ? "peer" : "server");
					}
					if (currentCacheKey(key)) {
						long elapsed = System.nanoTime() - started;
						demandWait.recordReady(remote.ownerId(), elapsed);
						var placement = placementFor(key);
						if (placement != null) placement.recordReady(!source.equals("remote"), elapsed / 1_000_000.0);
					}
				}
				return completeTerrain && audit.requiresFullAudit()
					? prepared.authorizeAuditedCenterBiomes(density, () -> currentCacheKey(key)) : density;
			} catch (RemoteDensityValidator.RemoteDensityValidationException error) {
				quarantineWorker(remote.ownerId(), remote.job().identity().jobId(), source, "density_mismatch");
				throw error;
			}
		};
		CompletableFuture<TerrainDensityResult> result;
		try {
			// Unaudited complete jobs have no CPU preparation. Do not queue their
			// constant shape/identity validator behind independently computed audits.
			// The same admitted ticket, comparison and final authority checks remain.
			result = completeTerrain && !audit.requiresFullAudit()
				? ticket.startPrepared(prepare.get(), incomingResult, compare)
				: ticket.start(prepare, incomingResult, compare);
		} catch (RuntimeException error) {
			earlyBiomePairs.remove(biomePair);
			if (audit != null) completeAudits.cancel(audit);
			if (peer != null) cancelPeer(peer);
			ticket.cancel(); coordinator.cancelJob(remote.ownerId(), remote.job().identity());
			return CompletableFuture.failedFuture(error);
		}
		long remaining = Math.max(1L, config.jobTimeout().toNanos() - (System.nanoTime() - started));
		result.orTimeout(remaining, TimeUnit.NANOSECONDS).whenComplete((density, error) -> {
			earlyBiomePairs.complete(biomePair, error == null);
			if (audit != null) completeAudits.cancel(audit);
			if (peer != null) cancelPeer(peer);
			if (error != null) {
				incomingResult.cancel(false);
				ticket.cancel();
				coordinator.cancelJob(remote.ownerId(), remote.job().identity());
				transferMetrics.remove(remote.job().identity().jobId());
			}
			requestPrefetchDispatch();
		});
		return result;
	}
	private TerrainDensityResult checkEarlyBiomeFull(EarlyBiomePairs.Pair pair, TerrainDensityResult result) {
		try { return pair.checkFull(result); }
		catch (RemoteDensityValidator.RemoteDensityValidationException error) {
			quarantineWorker(pair.primaryOwner(), pair.primaryId(), "biomes", "early_final_biome_mismatch");
			quarantineWorker(pair.peerOwner(), pair.peerId(), "biomes", "early_final_biome_mismatch");
			throw error;
		}
	}
	static CompleteAuditContext auditContext(RemoteDensityResultCache.Key key) {
		return new CompleteAuditContext(key.ownerId(), key.ownerGeneration(), key.generation(), key.dimension(), key.contextFingerprint());
	}

	private TerrainPlacement placementFor(RemoteDensityResultCache.Key key) {
		if (!placementEnabled || key.workKind() != io.github.genichimaruo.worldgenassist.common.TerrainWorkKind.COMPLETE_TERRAIN
			|| (!pipelineOptions.prefetch() && !pipelineOptions.prepareValidation())) return null;
		synchronized (resultStateLock) {
			return currentCacheKey(key) ? placements.computeIfAbsent(auditContext(key), ignored -> new TerrainPlacement()) : null;
		}
	}

	private CompletableFuture<ChunkAccess> runLocalTerrain(TerrainPlacement placement, Supplier<CompletableFuture<ChunkAccess>> local) {
		if (placement == null) return invokeFallback(local);
		int inFlight = localTerrainInFlight.getAndIncrement();
		long start = System.nanoTime();
		var generated = invokeFallback(local);
		generated.whenComplete((chunk, error) -> {
			localTerrainInFlight.decrementAndGet();
			if (error == null) placement.recordLocal(inFlight, (System.nanoTime() - start) / 1_000_000.0);
		});
		return generated;
	}
	private PeerOffer peerOffer(RemoteDensityResultCache.Key primary) {
		if (!peerVerification || !currentCacheKey(primary) || !completeAudits.trusted(auditContext(primary))
			|| preparation.size() >= config.maxInFlightJobs()) return null;
		// Verification is assigned by the server; no additional world demand/ticket is created.
		for (var demand : demands) {
			UUID owner = demand.ownerId();
			if (owner.equals(primary.ownerId()) || !demand.dimension().equals(primary.dimension())
				|| !coordinator.ownerHasCapacity(owner)) continue;
			var key = new RemoteDensityResultCache.Key(primary.generation(), primary.dimension(), primary.chunkX(), primary.chunkZ(),
				primary.contextFingerprint(), primary.noiseSettings(), primary.minY(), primary.height(), primary.cellWidth(),
				primary.cellHeight(), owner, ownerGenerations.getOrDefault(owner, -1L), primary.workKind(), primary.shaping());
			if (currentCacheKey(key) && completeAudits.trusted(auditContext(key))) return new PeerOffer(key);
		}
		return null;
	}
	private PeerAttempt admitPeer(RemoteJobCoordinator.Submission primary, PeerOffer offer) {
		var key = offer.key();
		if (!currentCacheKey(key) || !completeAudits.trusted(auditContext(key))) return null;
		var ticket = preparation.reserve(key.ownerId(), Math.max(1, coordinator.ownerJobLimit(key.ownerId())));
		if (ticket == null) return null;
		RemoteJobCoordinator.Submission peer = null;
		try {
			var job = primary.job();
			var admitted = coordinator.trySubmitForOwner(key.ownerId(), key.dimension(), key.chunkX(), key.chunkZ(), key.contextFingerprint(),
				identity -> new TerrainDensityJob(identity, job.worldSeed(), job.generateStructures(), job.noiseSettings(), job.minY(),
					job.height(), job.cellWidth(), job.cellHeight(), job.workKind(), job.shaping(), job.earlyBiomes(),job.biomeInputs()));
			if (admitted.isEmpty()) { ticket.cancel(); return null; }
			peer = admitted.get();
			var checked = ticket.startPrepared(RemoteDensityValidator.Prepared.completeTerrain(peer.job(), null, 0), peer.result(), (value, prepared) -> {
				if (!currentCacheKey(key) || !completeAudits.trusted(auditContext(key))) throw new java.util.concurrent.CancellationException("Peer context expired");
				prepared.compare(value); return value;
			});
			UUID peerJobId = peer.job().identity().jobId();
			checked.whenComplete((value, error) -> transferMetrics.remove(peerJobId));
			WorldgenAssist.LOGGER.info("[CAWG] job.peer_terrain_sent id={} primary={} owner={} chunk={},{}",
				peerJobId, job.identity().jobId(), key.ownerId(), key.chunkX(), key.chunkZ());
			return new PeerAttempt(key, peer, ticket, checked);
		} catch (RuntimeException error) {
			ticket.cancel(); if (peer != null) coordinator.cancelJob(key.ownerId(), peer.job().identity()); return null;
		}
	}
	private void cancelPeer(PeerAttempt peer) {
		peer.ticket().cancel(); coordinator.cancelJob(peer.key().ownerId(), peer.remote().job().identity());
		transferMetrics.remove(peer.remote().job().identity().jobId());
	}
	private record PeerOffer(RemoteDensityResultCache.Key key) { }
	private record PeerAttempt(RemoteDensityResultCache.Key key, RemoteJobCoordinator.Submission remote,
		BoundedRemotePreparation<RemoteDensityValidator.Prepared, TerrainDensityResult>.Ticket ticket,
		CompletableFuture<TerrainDensityResult> checked) { }
	private io.github.genichimaruo.worldgenassist.common.PrivateTerrainComputer completeAuditComputer(
		RemoteDensityResultCache.Key key, CompleteTerrainAuditPolicy.Token<CompleteAuditContext> audit, ServerLevel level) {
		CompleteAuditContext context = new CompleteAuditContext(key.ownerId(), key.ownerGeneration(),
			key.generation(), key.dimension(), key.contextFingerprint());
		synchronized (resultStateLock) {
			if (!currentCacheKey(key) || !completeAudits.current(audit)) throw new java.util.concurrent.CancellationException("Obsolete audit context");
			var existing = completeAuditComputers.get(context);
			if (existing != null) return existing;
		}
		// Registry/codec construction stays outside the shared authority lock.
		var created = new io.github.genichimaruo.worldgenassist.common.PrivateTerrainComputer(level.registryAccess());
		synchronized (resultStateLock) {
			if (!currentCacheKey(key) || !completeAudits.current(audit)) throw new java.util.concurrent.CancellationException("Obsolete audit context");
			var existing = completeAuditComputers.get(context);
			if (existing != null) return existing;
			if (completeAuditComputers.size() >= 64) throw new java.util.concurrent.CancellationException("Audit computer limit");
			completeAuditComputers.put(context, created);
			return created;
		}
	}

	private CompletableFuture<TerrainDensityResult> awaitDemand(CompletableFuture<TerrainDensityResult> prepared,
		UUID owner, TerrainDensityJob job, RemoteDensityResultCache.Key key, long requestStarted,
		long placementBudget, TerrainPlacement placement, boolean speculative) {
		boolean baseline = !pipelineOptions.prefetch() && !pipelineOptions.prepareValidation();
		long base = baseline ? config.jobTimeout().toMillis() : pipelineOptions.demandWaitMillis();
		boolean adaptive = !baseline && pipelineOptions.adaptiveDemandWait();
		if (placement != null) {
			base = placementBudget;
			adaptive = false;
		}
		trace("[CAWG] demand.wait id={} adaptive={} budget_ms={} maximum_ms={}",
			job.identity().jobId(), adaptive, demandWait.initialMillis(owner, requestStarted, base, adaptive),
			adaptive ? AdaptiveDemandWait.maximumMillis(base) : base);
		return demandWait.await(owner, requestStarted, base, adaptive, prepared,
			() -> transferMetrics.containsKey(job.identity().jobId()), () -> {
				demandWaitExpired.increment();
				if (placement != null) placement.recordTimeout(speculative);
				prepared.cancel(false);
				coordinator.cancelJob(owner, job.identity());
				resultCache.remove(key);
			});
	}

	private void clearResultState(String reason) {
		earlyBiomePairs.clear();
		preparation.cancelAll();
		generationCandidates.clear();
		long generation;
		int cached;
		int metrics;
		int predictions;
		synchronized (resultStateLock) {
			generation = cacheGeneration.incrementAndGet();
			completeAudits.clear();
			completeAuditComputers.clear();
			prefetchDispatchQueued.set(null);
			demandWait.clear();
			placements.clear();
			cached = resultCache.clear();
			startedTerrain.clear();
			queuedTerrain.clear();
			metrics = transferMetrics.size();
			predictions = predictedJobs.size();
			transferMetrics.clear();
			predictedJobs.clear();
			predictor.clear();
			predictionTicks = 0L;
		}
		if (cached > 0 || metrics > 0 || predictions > 0) {
			WorldgenAssist.LOGGER.info(
				"[CAWG] cache.invalidated reason={} generation={} entries={} pending_metrics={} predictions={}",
				reason,
				generation,
				cached,
				metrics,
				predictions
			);
		}
	}

	private void decodeResult(UUID ownerId, TerrainDensityResultEnvelope envelope, long receivedNanos,
		java.util.function.BooleanSupplier currentConnection) {
		long startedNanos = System.nanoTime();
		try {
			if (!currentConnection.getAsBoolean()) throw new java.util.concurrent.CancellationException("Obsolete connection");
			TerrainDensityResult result = envelope.decode();
			// Pure server-owned buffers only; no world access or authority here.
			// Still on the existing bounded decoder, before readiness is published.
			if (result.hasCompleteTerrain() && prepareSectionsOnDecoder) {
				result.completeTerrain().prepareSections();
			}
			if (!currentConnection.getAsBoolean()) throw new java.util.concurrent.CancellationException("Obsolete connection");
			long decodeNanos = System.nanoTime() - startedNanos;
			transferMetrics.put(
				envelope.identity().jobId(),
				new ResultTransferMetrics(
					envelope.encoding(),
					envelope.rawDensityBytes(),
					envelope.encodedDensityBytes(),
					envelope.clientEncodeNanos(),
					decodeNanos, receivedNanos
				)
			);
			PendingTerrainJobRegistry.ResponseStatus status = coordinator.completeClaimedResult(ownerId, result);
			if (status == PendingTerrainJobRegistry.ResponseStatus.ACCEPTED) {
				trace(
						"[CAWG] job.result_decoded id={} encoding={} raw_bytes={} encoded_bytes={} decode_ms={} decode_queue_ms={}",
					envelope.identity().jobId(),
					envelope.encoding(),
					envelope.rawDensityBytes(),
					envelope.encodedDensityBytes(),
						decodeNanos / 1_000_000.0, (startedNanos - receivedNanos) / 1_000_000.0
				);
				requestPrefetchDispatch();
			} else {
				transferMetrics.remove(envelope.identity().jobId());
				WorldgenAssist.LOGGER.warn(
					"[CAWG] job.result_rejected id={} owner={} status={}",
					envelope.identity().jobId(),
					ownerId,
					status
				);
			}
		} catch (java.util.concurrent.CancellationException error) {
			transferMetrics.remove(envelope.identity().jobId());
			coordinator.failClaimedResult(ownerId, envelope.identity(), error);
		} catch (RuntimeException | Error error) {
			transferMetrics.remove(envelope.identity().jobId());
			PendingTerrainJobRegistry.ResponseStatus status = coordinator.failClaimedResult(
				ownerId,
				envelope.identity(),
				error
			);
			WorldgenAssist.LOGGER.warn(
				"[CAWG] job.decode_failed id={} owner={} status={} encoding={} encoded_bytes={}",
				envelope.identity().jobId(),
				ownerId,
				status,
				envelope.encoding(),
				envelope.encodedDensityBytes(),
				error
			);
			if (status == PendingTerrainJobRegistry.ResponseStatus.ACCEPTED) {
				quarantineWorker(ownerId, envelope.identity().jobId(), "decode", "malformed_result");
			}
		}
	}

	private void predictForWorker(MinecraftServer currentServer, UUID owner) {
		ServerPlayer player = currentServer.getPlayerList().getPlayer(owner);
		if (player == null || player.isChangingDimension()) {
			predictor.remove(owner);
			return;
		}
		int effectiveViewDistance = PlayerOwnedChunkPredictor.effectiveViewDistance(
			player.requestedViewDistance(),
			currentServer.getPlayerList().getViewDistance()
		);
		Optional<PlayerOwnedChunkPredictor.Prediction> prediction = predictor.observe(
			owner,
			player.level().dimension().identifier(),
			player.chunkPosition().x(),
			player.chunkPosition().z(),
			effectiveViewDistance,
			config.predictionLeadChunks()
		);
		prediction.ifPresent(candidate -> submitPrediction(player.level(), candidate));
	}

	private void submitPrediction(ServerLevel level, PlayerOwnedChunkPredictor.Prediction prediction) {
		PlayerOwnedChunkPredictor.Prediction selected = null;
		for (int additional = 0; additional <= PlayerOwnedChunkPredictor.MAX_UNLOADED_SCAN_CHUNKS; additional++) {
			Optional<PlayerOwnedChunkPredictor.Prediction> advanced = PlayerOwnedChunkPredictor.advance(prediction, additional);
			if (advanced.isEmpty()) {
				break;
			}
			PlayerOwnedChunkPredictor.Prediction candidate = advanced.get();
			ChunkPos candidatePos = new ChunkPos(candidate.chunkX(), candidate.chunkZ());
			if (!level.getWorldBorder().isWithinBounds(candidatePos)) {
				break;
			}
			if (!level.getChunkSource().hasChunk(candidatePos.x(), candidatePos.z())) {
				selected = candidate;
				break;
			}
		}
		if (selected == null) {
			return;
		}
		submitAhead(level, selected.ownerId(), new ChunkPos(selected.chunkX(), selected.chunkZ()), "prediction", true);
	}

	private TerrainDensityResult completePrediction(
		UUID ownerId,
		TerrainDensityJob job,
		TerrainDensityResult result,
		RemoteDensityResultCache.Key cacheKey,
		long startedNanos, java.util.concurrent.atomic.AtomicBoolean abandoned, String source
	) {
		synchronized (resultStateLock) {
			if (abandoned.get() || !storeCachedResult(cacheKey, result, source)) {
				throw new java.util.concurrent.CancellationException("Prediction context was invalidated before completion");
			}
		}
		coordinator.recordValidated(ownerId);
		ResultTransferMetrics metrics = transferMetrics.remove(job.identity().jobId());
		logResultReceived(job, result, metrics, startedNanos, source);
		trace(
			"[CAWG] prediction.complete id={} chunk={},{} total_ms={}",
			job.identity().jobId(),
			job.identity().chunkX(),
			job.identity().chunkZ(),
			(System.nanoTime() - startedNanos) / 1_000_000.0
		);
		return result;
	}

	private void startTimeoutWatchdog() {
		if (!config.remoteExecutionEnabled()) {
			return;
		}
		long intervalMillis = Math.clamp(config.jobTimeout().toMillis() / 4L, 10L, 100L);
		timeoutWatchdog.scheduleWithFixedDelay(() -> {
			try {
				int expired = coordinator.expireTimedOut(false);
				if (expired > 0) {
					logTimeout(expired, "watchdog");
				}
			} catch (RuntimeException error) {
				WorldgenAssist.LOGGER.error("[CAWG] timeout.watchdog_failed", error);
			}
		}, intervalMillis, intervalMillis, TimeUnit.MILLISECONDS);
	}

	private void logTimeout(int expired, String source) {
		WorldgenAssist.LOGGER.info(
			"[CAWG] job.timeout count={} timeout_ms={} source={}",
			expired,
			config.jobTimeout().toMillis(),
			source
		);
	}

	private CompletableFuture<ChunkAccess> generate(
		WorldGenContext context,
		ChunkStep step,
		StaticCache2D<GenerationChunkHolder> chunks,
		ChunkAccess chunk,
		Supplier<CompletableFuture<ChunkAccess>> localFallback
	) {
		var position = new GenerationPrefetchQueue.Position(context.level().dimension().identifier(), chunk.getPos().x(), chunk.getPos().z());
		var observation = placementEnabled ? generationCandidates.takeObservation(position) : null;
		generationCandidates.remove(position);
		if (!config.remoteExecutionEnabled()) {
			return invokeFallback(localFallback);
		}
		PlayerChunkDemand demand = PlayerChunkDemand.selectGeneration(demands, context.level().dimension().identifier(),
			chunk.getPos().x(), chunk.getPos().z()).orElse(null);
		if (demand == null) {
			noOwnerFallbacks.increment(); discardAhead(context.level().dimension().identifier(), chunk.getPos());
			return invokeFallback(localFallback);
		}
		Optional<RemoteWorldgenEligibility.EligibleContext> eligible = RemoteWorldgenEligibility.evaluate(context, step, chunks, chunk);
		if (eligible.isEmpty()) {
			ineligibleFallbacks.increment();
			discardAhead(context.level().dimension().identifier(), chunk.getPos());
			return invokeFallback(localFallback);
		}
		RemoteWorldgenEligibility.EligibleContext eligibleContext = eligible.get();
		Optional<RemoteJobCoordinator.Submission> submission;
		RemoteDensityResultCache.Key cacheKey;
		RemoteDensityResultCache.Key dispatchKey = null;
		TerrainPlacement placement;
		long placementBudget;
		long decisionNanos;
		long startedNanos = System.nanoTime();
		BoundedRemotePreparation<RemoteDensityValidator.Prepared, TerrainDensityResult>.Ticket ticket = null;
		try {
			WorldgenContextFingerprint fingerprint = contextFingerprints.computeIfAbsent(
				eligibleContext.level().dimension(),
				ignored -> WorldgenContextFingerprintFactory.create(eligibleContext.level(), eligibleContext.generator())
			);
			var noiseSettings = eligibleContext.settings().unwrapKey().orElseThrow().identifier();
			cacheKey = createCacheKey(
				demand.ownerId(),
				eligibleContext.level(),
				chunk.getPos(),
				fingerprint,
				noiseSettings,
				eligibleContext.noise(),
				io.github.genichimaruo.worldgenassist.common.SurfaceDensityData.selectedKind(noiseSettings, eligibleContext.settings().value()),
				eligibleContext.shaping()
			);
			if (!cacheKey.shaping().empty()) discardIncompatibleShaping(cacheKey);
			placement = placementFor(cacheKey);
			if (placement != null && observation != null && observation.generation() == cacheKey.generation()
				&& observation.owner().equals(cacheKey.ownerId()) && observation.ownerGeneration() == cacheKey.ownerGeneration()
				&& observation.expires() > startedNanos) {
				placement.recordLead(observation.hintIndex(), (startedNanos - observation.observedNanos()) / 1_000_000.0);
			}
			AheadAvailability ahead = availableAhead(cacheKey);
			Optional<TerrainDensityResult> cached = ahead.cached();
			if (cached.isPresent()) {
				prefetchUsed.increment();
				TerrainDensityResult result = cached.orElseThrow();
				TerrainJobIdentity identity = result.identity();
				TerrainDensityJob job = createJob(identity, eligibleContext, noiseSettings);
				WorldgenAssist.LOGGER.info(
					"[CAWG] cache.hit id={} chunk={},{} samples={} entries={}",
					identity.jobId(),
					identity.chunkX(),
					identity.chunkZ(),
					result.densityCount(),
					resultCache.size()
				);
				return applyRemoteDensity(chunk, job, result, cacheKey, null, eligibleContext, localFallback, startedNanos, "cache");
			}
			PredictionAttempt prediction = ahead.attempt();
			if (cacheKey.workKind() != io.github.genichimaruo.worldgenassist.common.TerrainWorkKind.DENSITY
				&& pipelineOptions.readySurfaceOnly() && pipelineOptions.prefetch()) {
				return generateWithReadySurface(chunk, cacheKey, demand, eligibleContext, localFallback, startedNanos);
			}
			decisionNanos = System.nanoTime();
			long maximum = pipelineOptions.adaptiveDemandWait() ? AdaptiveDemandWait.maximumMillis(pipelineOptions.demandWaitMillis())
				: pipelineOptions.demandWaitMillis();
			placementBudget = placement == null ? 0 : placement.waitMillis(prediction != null,
				prediction == null ? 0 : (decisionNanos - prediction.startedNanos()) / 1_000_000.0,
				localTerrainInFlight.get(), maximum);
			if (placement != null) {
				trace("[CAWG] terrain.placement owner={} chunk={},{} pending={} wait_ms={} local_in_flight={}",
					demand.ownerId(), cacheKey.chunkX(), cacheKey.chunkZ(), prediction != null, placementBudget, localTerrainInFlight.get());
				if (placementBudget == 0 && (prediction == null || !prediction.result().isDone())) {
					if (prediction != null) cancelAhead(cacheKey, prediction);
					return runLocalTerrain(placement, localFallback);
				}
			}
			if (prediction != null) {
				trace(
					"[CAWG] prediction.join id={} owner={} chunk={},{}",
					prediction.job().identity().jobId(),
					prediction.ownerId(),
					cacheKey.chunkX(),
					cacheKey.chunkZ()
				);
				return awaitDemand(prediction.result(), prediction.ownerId(), prediction.job(), cacheKey, prediction.startedNanos(),
					placementBudget, placement, true).handle((result, error) -> {
					if (error != null) {
						cancelAhead(cacheKey, prediction);
						return runLocalTerrain(placement, localFallback);
					}
					resultCache.remove(cacheKey);
					prefetchUsed.increment();
					return applyRemoteDensity(
						chunk,
						prediction.job(),
						result,
						cacheKey,
						prediction.ownerId(),
						eligibleContext,
						localFallback,
						startedNanos,
						prediction.source()
					);
				}).thenCompose(future -> future);
			}
			if (placement == null && pipelineOptions.adaptiveDemandWait() && (pipelineOptions.prefetch() || pipelineOptions.prepareValidation())
				&& !demandWait.shouldSubmitDirect(demand.ownerId(), pipelineOptions.demandWaitMillis(), hasAheadWork(demand.ownerId()))) {
				trace("[CAWG] demand.local chunk={},{} reason=latency_budget owner={}",
					chunk.getPos().x(), chunk.getPos().z(), demand.ownerId());
				return invokeFallback(localFallback);
			}
			if (!dispatching.add(cacheKey)) return runLocalTerrain(placement, localFallback);
			dispatchKey = cacheKey;
			ticket = preparation.reserve(demand.ownerId(), Math.max(1, coordinator.ownerJobLimit(demand.ownerId())));
			if (ticket == null) { dispatching.remove(cacheKey); noCapacityFallbacks.increment(); return runLocalTerrain(placement, localFallback); }
			// Original TERRAIN dependencies are already generated. Copy outside coordinator/result locks;
			// no holder lookup, new generation task, ticket, mutable container or late network-side world access.
			var biomeInputs=authoritativeBiomeInputs && cacheKey.workKind()==io.github.genichimaruo.worldgenassist.common.TerrainWorkKind.COMPLETE_TERRAIN
				? captureBiomeInputs(chunk,eligibleContext) : null;
			submission = coordinator.trySubmitForOwner(
				demand.ownerId(),
				eligibleContext.level().dimension().identifier(),
				chunk.getPos().x(),
				chunk.getPos().z(),
				fingerprint,
				identity -> createJob(identity, eligibleContext, noiseSettings,biomeInputs)
			);
			dispatching.remove(cacheKey);
		} catch (RuntimeException error) {
			if (ticket != null) ticket.cancel();
			if (dispatchKey != null) dispatching.remove(dispatchKey);
			WorldgenAssist.LOGGER.warn(
				"[CAWG] job.prepare_rejected chunk={},{} reason={}",
				chunk.getPos().x(),
				chunk.getPos().z(),
				error.getClass().getSimpleName(),
				error
			);
			return invokeFallback(localFallback);
		}
		if (submission.isEmpty()) {
			if (ticket != null) ticket.cancel();
			noCapacityFallbacks.increment();
			return runLocalTerrain(placement, localFallback);
		}

		RemoteJobCoordinator.Submission remote = submission.get();
		submittedJobs.increment();
		WorldgenAssist.LOGGER.info(
			"[CAWG] cache.miss chunk={},{} entries={} capacity={}",
			cacheKey.chunkX(),
			cacheKey.chunkZ(),
			resultCache.size(),
			config.cacheEntries()
		);
		WorldgenAssist.LOGGER.info(
			"[CAWG] job.sent id={} chunk={},{} samples={} timeout_ms={} owner={}",
			remote.job().identity().jobId(),
			remote.job().identity().chunkX(),
			remote.job().identity().chunkZ(),
			remote.job().sampleCount(),
			config.jobTimeout().toMillis(),
			remote.ownerId()
		);
		var validated = prepareValidation(remote, cacheKey, eligibleContext.level(), eligibleContext.settings().value(),
			eligibleContext.noise(), ticket, "remote", startedNanos);
		RemoteDensityResultCache.Key applicationKey = cacheKey;
		long remainingBudget = Math.max(1, placementBudget - TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - decisionNanos));
		return awaitDemand(validated, remote.ownerId(), remote.job(), applicationKey, startedNanos,
			remainingBudget, placement, false).handle((result, error) -> {
			if (error != null) {
				WorldgenAssist.LOGGER.info(
					"[CAWG] job.fallback_local id={} chunk={},{} reason={}",
					remote.job().identity().jobId(),
					remote.job().identity().chunkX(),
					remote.job().identity().chunkZ(),
					rootCause(error).getClass().getSimpleName()
				);
				return runLocalTerrain(placement, localFallback);
			}
			return applyRemoteDensity(
				chunk,
				remote.job(),
				result,
				applicationKey,
				remote.ownerId(),
				eligibleContext,
				localFallback,
				startedNanos,
				"remote"
			);
		}).thenCompose(future -> future);
	}

	/** Let vanilla enter its executor immediately. Claim only output already
	 * validated when the queued terrain supplier actually begins. */
	private CompletableFuture<ChunkAccess> generateWithReadySurface(ChunkAccess chunk, RemoteDensityResultCache.Key key,
		PlayerChunkDemand demand, RemoteWorldgenEligibility.EligibleContext context,
		Supplier<CompletableFuture<ChunkAccess>> local, long started) {
		RemoteDensityTarget target = (RemoteDensityTarget)chunk;
		var settings = context.settings().value();
		var state = context.level().getChunkSource().randomState();
		long seed = context.level().getSeed();
		boolean structures = context.level().getServer().getWorldGenSettings().options().generateStructures();
		var opportunity = new RemoteDensityOpportunity(() -> {
			RemoteDensityField field=null;
			synchronized (resultStateLock) {
				if (!currentCacheKey(key)) return null;
				startedTerrain.mark(key,System.nanoTime());
				queuedTerrain.remove(key);
				generationCandidates.remove(new GenerationPrefetchQueue.Position(key.dimension(),key.chunkX(),key.chunkZ()));
				var cached = resultCache.takeResult(key);
				if (cached.isPresent()) {
				var result = cached.orElseThrow();
				var job = new TerrainDensityJob(result.identity(), seed, structures, key.noiseSettings(), key.minY(), key.height(),
					1, 1, key.workKind(), key.shaping(), earlyBiomes && key.workKind() == io.github.genichimaruo.worldgenassist.common.TerrainWorkKind.COMPLETE_TERRAIN);
				field = new RemoteDensityField(job, result, settings, state);
				target.worldgenAssist$installRemoteDensity(field);
				prefetchUsed.increment();
				}
			}
			PredictionAttempt pending=predictedJobs.get(key);
			if(pending!=null)cancelAhead(key,pending);
			requestPrefetchDispatch();
			return field;
		}, (field, elapsed, error) -> {
			if (error == null) WorldgenAssist.LOGGER.info(
				"[CAWG] job.complete id={} source=cache apply_ms={} total_ms={} work_kind={} remote_samples={} grid_samples={} decision_samples={} application=queued_ready",
				field.jobId(), elapsed / 1_000_000.0, (System.nanoTime() - started) / 1_000_000.0,
				field.workKind(), field.remoteSamplesServed(), field.gridSamplesServed(),field.decisionSamplesServed());
		}, () -> resultCache.available(key) ? RemoteDensityOpportunity.Availability.READY
			: predictedJobs.containsKey(key) || dispatching.contains(key) || queuedTerrain.contains(key, System.nanoTime())
				? RemoteDensityOpportunity.Availability.PENDING
			: RemoteDensityOpportunity.Availability.LOCAL);
		target.worldgenAssist$installRemoteOpportunity(opportunity);
		synchronized (resultStateLock) {
			if (currentCacheKey(key) && !startedTerrain.contains(key, System.nanoTime())) {
				long now = System.nanoTime();
				queuedTerrain.offer(key, demand.ownerId(), new RemoteWorldgenEligibility.SpeculativeContext(
					context.level(), context.generator(), context.settings(), context.noise(), context.shaping()), now, now + config.jobTimeout().toNanos());
			}
		}
		generationCandidates.offer(demand, chunk.getPos().x(), chunk.getPos().z(), key.generation(), key.ownerGeneration(),
			System.nanoTime() + config.jobTimeout().toNanos());
		requestPrefetchDispatch();
		return invokeFallback(local).whenComplete((result, error) -> {
			queuedTerrain.remove(key);
			target.worldgenAssist$clearRemoteOpportunity(opportunity);
		});
	}

	private TerrainDensityJob createJob(
		TerrainJobIdentity identity,
		RemoteWorldgenEligibility.EligibleContext eligibleContext,
		net.minecraft.resources.Identifier noiseSettings
	) {
		return createJob(identity,eligibleContext,noiseSettings,null);
	}
	private io.github.genichimaruo.worldgenassist.common.AuthoritativeBiomeWindow captureBiomeInputs(ChunkAccess chunk,RemoteWorldgenEligibility.EligibleContext context) {
		long started=System.nanoTime();
		var result=io.github.genichimaruo.worldgenassist.common.AuthoritativeBiomeWindow.capture(chunk.getPos().x(),chunk.getPos().z(),context.noise().minY(),context.noise().height(),
			(x,z)->context.region().getChunk(x,z));
		if(diagnostics)WorldgenAssist.LOGGER.info("[CAWG] biome_inputs.captured chunk={},{} capture_ms={}",chunk.getPos().x(),chunk.getPos().z(),(System.nanoTime()-started)/1_000_000.0);
		return result;
	}
	private TerrainDensityJob createJob(TerrainJobIdentity identity,RemoteWorldgenEligibility.EligibleContext eligibleContext,
		net.minecraft.resources.Identifier noiseSettings,io.github.genichimaruo.worldgenassist.common.AuthoritativeBiomeWindow biomeInputs) {
		return new TerrainDensityJob(
			identity,
			eligibleContext.level().getSeed(),
			eligibleContext.level().getServer().getWorldGenSettings().options().generateStructures(),
			noiseSettings,
			eligibleContext.noise().minY(),
			eligibleContext.noise().height(),
			1,
			1,
			io.github.genichimaruo.worldgenassist.common.SurfaceDensityData.selectedKind(noiseSettings, eligibleContext.settings().value()),
			eligibleContext.shaping(), earlyBiomes && io.github.genichimaruo.worldgenassist.common.SurfaceDensityData.selectedKind(
				noiseSettings, eligibleContext.settings().value()) == io.github.genichimaruo.worldgenassist.common.TerrainWorkKind.COMPLETE_TERRAIN,
			biomeInputs
		);
	}

	private TerrainDensityJob createPredictionJob(
		TerrainJobIdentity identity,
		RemoteWorldgenEligibility.SpeculativeContext speculative,
		net.minecraft.resources.Identifier noiseSettings
	) {
		return new TerrainDensityJob(
			identity,
			speculative.level().getSeed(),
			speculative.level().getServer().getWorldGenSettings().options().generateStructures(),
			noiseSettings,
			speculative.noise().minY(),
			speculative.noise().height(),
			1,
			1,
			io.github.genichimaruo.worldgenassist.common.SurfaceDensityData.selectedKind(noiseSettings, speculative.settings().value()),
			speculative.shaping(), earlyBiomes && io.github.genichimaruo.worldgenassist.common.SurfaceDensityData.selectedKind(
				noiseSettings, speculative.settings().value()) == io.github.genichimaruo.worldgenassist.common.TerrainWorkKind.COMPLETE_TERRAIN
		);
	}

	private RemoteDensityResultCache.Key createCacheKey(UUID ownerId, ServerLevel level, ChunkPos chunkPos,
		WorldgenContextFingerprint fingerprint, net.minecraft.resources.Identifier noiseSettings, NoiseSettings noise,
		io.github.genichimaruo.worldgenassist.common.TerrainWorkKind workKind,
		io.github.genichimaruo.worldgenassist.common.TerrainBeardifierData shaping) {
		return new RemoteDensityResultCache.Key(
			cacheGeneration.get(),
			level.dimension().identifier(),
			chunkPos.x(),
			chunkPos.z(),
			fingerprint,
			noiseSettings,
			noise.minY(),
			noise.height(),
			1,
			1,
			ownerId,
			ownerGenerations.getOrDefault(ownerId, -1L),
			workKind, shaping
		);
	}

	private boolean currentCacheKey(RemoteDensityResultCache.Key key) {
		return key.generation() == cacheGeneration.get() && key.ownerId() != null
			&& !coordinator.isQuarantined(key.ownerId())
			&& key.ownerGeneration() == ownerGenerations.getOrDefault(key.ownerId(), -2L);
	}

	private void invalidateOwner(UUID ownerId) {
		invalidateOwner(ownerId, false);
	}

	private void invalidateOwner(UUID ownerId, boolean retainConnection) {
		earlyBiomePairs.removeOwner(ownerId);
		synchronized (resultStateLock) {
			Long previous = ownerGenerations.remove(ownerId);
			completeAudits.invalidateMatching(context -> ownerId.equals(context.owner()));
			completeAuditComputers.keySet().removeIf(context -> ownerId.equals(context.owner()));
			if (retainConnection && previous != null) {
				ownerGenerations.put(ownerId, nextOwnerGeneration.incrementAndGet());
			}
			resultCache.removeOwner(ownerId);
			resultCache.removeStaleAuthority();
			queuedTerrain.removeOwner(ownerId);
			startedTerrain.removeMatching(key->ownerId.equals(key.ownerId()));
			demandWait.removeOwner(ownerId);
			placements.keySet().removeIf(context -> ownerId.equals(context.owner()));
			predictedJobs.keySet().removeIf(key -> ownerId.equals(key.ownerId()));
			demands = demands.stream().filter(demand -> !ownerId.equals(demand.ownerId())).toList();
		}
		preparation.cancelOwner(ownerId);
		generationCandidates.removeOwner(ownerId);
	}

	private boolean hasAheadWork(UUID owner) {
		synchronized (resultStateLock) {
			return predictedJobs.entrySet().stream().anyMatch(entry -> owner.equals(entry.getKey().ownerId())
				&& currentCacheKey(entry.getKey()) && !entry.getValue().result().isDone());
		}
	}
	record CompleteAuditContext(UUID owner, long ownerGeneration, long generation,
		net.minecraft.resources.Identifier dimension, WorldgenContextFingerprint fingerprint) { }
	private boolean hasCompleteAuditCapacity(RemoteDensityResultCache.Key key) {
		return key.workKind() != io.github.genichimaruo.worldgenassist.common.TerrainWorkKind.COMPLETE_TERRAIN
			|| completeAudits.canAdmit(new CompleteAuditContext(key.ownerId(), key.ownerGeneration(), key.generation(), key.dimension(), key.contextFingerprint()));
	}

	private AheadAvailability availableAhead(RemoteDensityResultCache.Key cacheKey) {
		synchronized (resultStateLock) {
			if (!currentCacheKey(cacheKey)) return new AheadAvailability(Optional.empty(), null);
			Optional<TerrainDensityResult> cached = resultCache.takeResult(cacheKey);
			return new AheadAvailability(cached, cached.isPresent() ? null : predictedJobs.get(cacheKey));
		}
	}

	private boolean hasCachedResult(RemoteDensityResultCache.Key cacheKey) {
		synchronized (resultStateLock) {
			return currentCacheKey(cacheKey) && resultCache.contains(cacheKey);
		}
	}

	private boolean storeCachedResult(
		RemoteDensityResultCache.Key cacheKey,
		TerrainDensityResult result,
		String source
	) {
		synchronized (resultStateLock) {
			if (!currentCacheKey(cacheKey) || !result.authorityCurrent()) {
				return false;
			}
			if (startedTerrain.contains(cacheKey,System.nanoTime())) {
				lateResultsDiscarded.increment();return false;
			}
			resultCache.put(cacheKey, result);
			WorldgenAssist.LOGGER.info(
				"[CAWG] cache.store chunk={},{} samples={} entries={} capacity={} generation={} source={}",
				cacheKey.chunkX(),
				cacheKey.chunkZ(),
				result.densityCount(),
				resultCache.size(),
				config.cacheEntries(),
				cacheKey.generation(),
				source
			);
			return true;
		}
	}

	private CompletableFuture<ChunkAccess> applyRemoteDensity(
		ChunkAccess chunk,
		TerrainDensityJob job,
		TerrainDensityResult result,
		RemoteDensityResultCache.Key cacheKey,
		UUID ownerId,
		RemoteWorldgenEligibility.EligibleContext eligibleContext,
		Supplier<CompletableFuture<ChunkAccess>> localFallback,
		long startedNanos,
		String source
	) {
		ResultTransferMetrics metrics = transferMetrics.remove(job.identity().jobId());
		try {
			RemoteDensityField densityField = new RemoteDensityField(job, result, eligibleContext.settings().value(),
				eligibleContext.level().getChunkSource().randomState());
			RemoteDensityTarget target = (RemoteDensityTarget) chunk;
			synchronized (resultStateLock) {
				if (!currentCacheKey(cacheKey)) {
					throw new IllegalStateException("Remote density context was invalidated before application");
				}
				target.worldgenAssist$installRemoteDensity(densityField);
				startedTerrain.mark(cacheKey,System.nanoTime());
			}
			// Direct results already have a waiting chunk; retaining another full
			// density volume would only consume memory. Prediction owns cache writes.
			if (source.equals("remote")) logResultReceived(job, result, metrics, startedNanos, source);
			long applyStartedNanos = System.nanoTime();
			var placement = placementFor(cacheKey);
			CompletableFuture<ChunkAccess> applied = invokeFallback(localFallback);
			return applied.whenComplete((generated, error) -> {
				target.worldgenAssist$clearRemoteDensity(job.identity().jobId());
				if (error == null) {
					if (placement != null) placement.recordApply((System.nanoTime() - applyStartedNanos) / 1_000_000.0);
					if (ownerId != null && source.equals("remote")) coordinator.recordValidated(ownerId);
					WorldgenAssist.LOGGER.info(
						"[CAWG] job.complete id={} source={} apply_ms={} total_ms={} work_kind={} remote_samples={} grid_samples={} decision_samples={}",
						job.identity().jobId(),
						source,
						(System.nanoTime() - applyStartedNanos) / 1_000_000.0,
						(System.nanoTime() - startedNanos) / 1_000_000.0,
						job.workKind(), densityField.remoteSamplesServed(), densityField.gridSamplesServed(),densityField.decisionSamplesServed()
					);
				}
			});
		} catch (RuntimeException | Error error) {
			synchronized (resultStateLock) {
				resultCache.remove(cacheKey);
			}
			WorldgenAssist.LOGGER.warn("[CAWG] job.apply_rejected id={}", job.identity().jobId(), error);
			return invokeFallback(localFallback);
		}
	}

	private void quarantineWorker(UUID ownerId, UUID failedJobId, String source, String reason) {
		invalidateOwner(ownerId);
		int cancelled = coordinator.quarantine(ownerId);
		predictor.remove(ownerId);
		WorldgenAssist.LOGGER.warn(
			"[CAWG] worker.quarantined owner={} failed_job={} source={} reason={} cancelled_jobs={}",
			ownerId,
			failedJobId,
			source,
			reason,
			cancelled
		);
	}

	private static void logResultReceived(
		TerrainDensityJob job,
		TerrainDensityResult result,
		ResultTransferMetrics metrics,
		long startedNanos,
		String source
	) {
		long receivedNanos = metrics == null ? System.nanoTime() : metrics.receivedNanos();
		long encodeNanos = metrics == null ? 0L : metrics.clientEncodeNanos();
		long decodeNanos = metrics == null ? 0L : metrics.serverDecodeNanos();
		int rawBytes = metrics == null ? Math.multiplyExact(result.densityCount(), Double.BYTES) : metrics.rawBytes();
		int encodedBytes = metrics == null ? 0 : metrics.encodedBytes();
		String encoding = metrics == null ? "CACHE" : metrics.encoding().name();
		double compressionRatio = metrics == null ? 0.0 : (double)encodedBytes / rawBytes;
		long unattributedNanos = Math.max(
			0L,
			receivedNanos - startedNanos - result.clientComputeNanos() - encodeNanos
		);
		WorldgenAssist.LOGGER.info(
			"[CAWG] job.result_received id={} source={} rtt_ms={} client_compute_ms={} client_encode_ms={} server_decode_ms={} unattributed_ms={} samples={} encoding={} raw_bytes={} encoded_bytes={} compression_ratio={}",
			job.identity().jobId(),
			source,
			(receivedNanos - startedNanos) / 1_000_000.0,
			result.clientComputeNanos() / 1_000_000.0,
			encodeNanos / 1_000_000.0,
			decodeNanos / 1_000_000.0,
			unattributedNanos / 1_000_000.0,
			result.densityCount(),
			encoding,
			rawBytes,
			encodedBytes,
			compressionRatio
		);
	}

	private static CompletableFuture<ChunkAccess> invokeFallback(Supplier<CompletableFuture<ChunkAccess>> localFallback) {
		try {
			return localFallback.get();
		} catch (Throwable error) {
			return CompletableFuture.failedFuture(error);
		}
	}

	private static Throwable rootCause(Throwable error) {
		Throwable current = error;
		while ((current instanceof CompletionException || current instanceof java.util.concurrent.ExecutionException)
			&& current.getCause() != null) {
			current = current.getCause();
		}
		return current;
	}

	private record ResultTransferMetrics(
		TerrainDensityResultEnvelope.Encoding encoding,
		int rawBytes,
		int encodedBytes,
		long clientEncodeNanos,
		long serverDecodeNanos, long receivedNanos
	) {
	}

	private record PredictionAttempt(
		UUID ownerId,
		TerrainDensityJob job,
		CompletableFuture<TerrainDensityResult> result, String source,
		CompletableFuture<TerrainDensityResult> validation, java.util.concurrent.atomic.AtomicBoolean abandoned,
		long startedNanos
	) {
	}
	private record AheadAvailability(Optional<TerrainDensityResult> cached, PredictionAttempt attempt) { }
	private record PrefetchDispatch(MinecraftServer server, long generation) { }
}
