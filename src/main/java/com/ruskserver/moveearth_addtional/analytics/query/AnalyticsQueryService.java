package com.ruskserver.moveearth_addtional.analytics.query;

import java.util.function.Supplier;
import com.ruskserver.moveearth_addtional.analytics.query.cache.AnalyticsQueryCache;
import com.ruskserver.moveearth_addtional.analytics.query.dto.*;
import com.ruskserver.moveearth_addtional.analytics.model.ChunkLoadSample;
import com.ruskserver.moveearth_addtional.analytics.model.ServerPerformanceSample;
import com.ruskserver.moveearth_addtional.analytics.model.ChunkProfileRecord;
import com.ruskserver.moveearth_addtional.analytics.storage.AnalyticsStorageEngine;
import com.ruskserver.moveearth_addtional.analytics.storage.AnalyticsStorageService;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * プレイヤー分析KPIの非同期集計クエリおよびインメモリキャッシュを提供するサービス
 */
public class AnalyticsQueryService {

    public static final AnalyticsQueryService INSTANCE = new AnalyticsQueryService();

    private static final long CACHE_TTL_MS = 60_000L; // 60秒キャッシュ

    private final AnalyticsQueryCache<String, PlayerSummaryDto> playerCache = new AnalyticsQueryCache<>(CACHE_TTL_MS);
    private final AnalyticsQueryCache<String, List<PlayerSummaryDto>> topPlayersCache = new AnalyticsQueryCache<>(CACHE_TTL_MS);
    private final AnalyticsQueryCache<String, GroupSummaryDto> groupCache = new AnalyticsQueryCache<>(CACHE_TTL_MS);
    private final AnalyticsQueryCache<String, List<GroupSummaryDto>> allGroupsCache = new AnalyticsQueryCache<>(CACHE_TTL_MS);
    private final AnalyticsQueryCache<String, List<DetectorSummaryDto>> detectorCache = new AnalyticsQueryCache<>(CACHE_TTL_MS);
    private final AnalyticsQueryCache<String, List<SpatialHeatmapCellDto>> heatmapCache = new AnalyticsQueryCache<>(CACHE_TTL_MS);
    private final AnalyticsQueryCache<String, CollectorHealthDto> healthCache = new AnalyticsQueryCache<>(CACHE_TTL_MS);
    private final AnalyticsQueryCache<String, OverviewSummaryDto> overviewCache = new AnalyticsQueryCache<>(CACHE_TTL_MS);
    private final AnalyticsQueryCache<String, List<ServerPerformanceSample>> performanceCache = new AnalyticsQueryCache<>(CACHE_TTL_MS);
    private final AnalyticsQueryCache<String, List<ChunkLoadSample>> chunkHistoryCache = new AnalyticsQueryCache<>(CACHE_TTL_MS);
    private final AnalyticsQueryCache<String, List<ChunkLoadSummaryDto>> chunkSummaryCache = new AnalyticsQueryCache<>(CACHE_TTL_MS);

    private final ExecutorService queryExecutor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "MoveEarth-Analytics-Query-Worker");
        t.setDaemon(true);
        return t;
    });

    private AnalyticsStorageEngine storageEngineOverride;

    public AnalyticsQueryService() {
    }

    /**
     * テスト環境等でストレージエンジンを直接指定
     */
    public void setStorageEngineOverride(AnalyticsStorageEngine engine) {
        this.storageEngineOverride = engine;
    }

    private AnalyticsStorageEngine getStorageEngine() {
        if (storageEngineOverride != null) {
            return storageEngineOverride;
        }
        return AnalyticsStorageService.INSTANCE.getStorageEngine();
    }

    /**
     * 生テーブルを期間内の古い順に流す（呼び出し側のスレッドで実行する）。分析が無効なら何も流さない。
     *
     * @return 上限に達して途中で切ったか
     */
    public boolean exportTable(com.ruskserver.moveearth_addtional.analytics.query.export.ExportTable table,
                               TimeWindow window, int limit,
                               com.ruskserver.moveearth_addtional.analytics.query.export.ExportRowSink sink)
            throws Exception {
        AnalyticsStorageEngine engine = getStorageEngine();
        if (engine == null || !engine.isOpen()) {
            sink.columns(java.util.List.of());
            return false;
        }
        long now = System.currentTimeMillis() / 1000L;
        return engine.exportTable(table, window.getStartEpochSec(now), now, limit, sink);
    }

    @FunctionalInterface
    private interface Query<T> {
        T run(AnalyticsStorageEngine engine, long nowSec) throws Exception;
    }

    private <T> CompletableFuture<T> queryAsync(Query<T> query, Supplier<T> unavailable) {
        return CompletableFuture.supplyAsync(() -> {
            AnalyticsStorageEngine engine = getStorageEngine();
            if (engine == null || !engine.isOpen()) return unavailable.get();
            try {
                return query.run(engine, System.currentTimeMillis() / 1000L);
            } catch (Exception e) {
                e.printStackTrace();
                return unavailable.get();
            }
        }, queryExecutor);
    }

    private <T> CompletableFuture<T> cachedQuery(AnalyticsQueryCache<String, T> cache, String key,
                                                 Supplier<T> unavailable, Query<T> query) {
        Optional<T> cached = cache.get(key);
        if (cached.isPresent()) return CompletableFuture.completedFuture(cached.get());
        return queryAsync((engine, now) -> {
            T result = query.run(engine, now);
            cache.put(key, result);
            return result;
        }, unavailable);
    }

    // Missing summaries must be retried. A successful empty list, in contrast, is cacheable.
    private <T> CompletableFuture<Optional<T>> cachedSummary(AnalyticsQueryCache<String, T> cache,
                                                             String key, Query<Optional<T>> query) {
        Optional<T> cached = cache.get(key);
        if (cached.isPresent()) return CompletableFuture.completedFuture(cached);
        return queryAsync((engine, now) -> {
            Optional<T> result = query.run(engine, now);
            result.ifPresent(value -> cache.put(key, value));
            return result;
        }, Optional::empty);
    }

    /**
     * プレイヤーのサマリーKPIを非同期で取得
     */
    public CompletableFuture<Optional<PlayerSummaryDto>> getPlayerSummaryAsync(UUID playerUuid, TimeWindow window) {
        if (playerUuid == null) {
            return CompletableFuture.completedFuture(Optional.empty());
        }

        String cacheKey = playerUuid + ":" + window.getId();
        return cachedSummary(playerCache, cacheKey,
                (engine, nowSec) -> engine.queryPlayerSummary(playerUuid, window, nowSec));
    }

    /**
     * アクティブ時間上位のプレイヤー一覧を非同期で取得
     */
    public CompletableFuture<List<PlayerSummaryDto>> getTopActivePlayersAsync(TimeWindow window, int limit) {
        String cacheKey = window.getId() + ":" + limit;
        return cachedQuery(topPlayersCache, cacheKey, Collections::emptyList,
                (engine, nowSec) -> engine.queryTopActivePlayers(window, limit, nowSec));
    }

    /**
     * 検知グループ（拠点）のサマリーKPIを非同期で取得
     */
    public CompletableFuture<Optional<GroupSummaryDto>> getGroupSummaryAsync(UUID groupOwnerUuid, TimeWindow window) {
        if (groupOwnerUuid == null) {
            return CompletableFuture.completedFuture(Optional.empty());
        }

        String cacheKey = groupOwnerUuid + ":" + window.getId();
        return cachedSummary(groupCache, cacheKey,
                (engine, nowSec) -> engine.queryGroupSummary(groupOwnerUuid, window, nowSec));
    }

    /**
     * 全検知グループ（拠点）のサマリー一覧を非同期で取得
     */
    public CompletableFuture<List<GroupSummaryDto>> getAllGroupSummariesAsync(TimeWindow window) {
        String cacheKey = "all_groups:" + window.getId();
        return cachedQuery(allGroupsCache, cacheKey, Collections::emptyList,
                (engine, nowSec) -> engine.queryAllGroupSummaries(window, nowSec));
    }

    /**
     * 指定した拠点所有者の検知器別サマリーを非同期で取得
     */
    public CompletableFuture<List<DetectorSummaryDto>> getDetectorSummariesAsync(
            UUID groupOwnerUuid,
            TimeWindow window
    ) {
        if (groupOwnerUuid == null) {
            return CompletableFuture.completedFuture(Collections.emptyList());
        }
        String cacheKey = groupOwnerUuid + ":" + window.getId();
        return cachedQuery(detectorCache, cacheKey, Collections::emptyList,
                (engine, nowSec) -> engine.queryDetectorSummaries(groupOwnerUuid, window, nowSec));
    }

    /**
     * 空間ヒートマップ集計を非同期で取得
     */
    public CompletableFuture<List<SpatialHeatmapCellDto>> getSpatialHeatmapAsync(String dimension, TimeWindow window, int limit) {
        String dim = dimension != null ? dimension : "minecraft:overworld";
        String cacheKey = dim + ":" + window.getId() + ":" + limit;
        return cachedQuery(heatmapCache, cacheKey, Collections::emptyList,
                (engine, nowSec) -> engine.querySpatialHeatmap(dim, window, limit, nowSec));
    }

    /**
     * コレクターおよびストレージの最新ヘルス情報を非同期で取得
     */
    public CompletableFuture<CollectorHealthDto> getCollectorHealthAsync() {
        String cacheKey = "health";
        return cachedQuery(healthCache, cacheKey, CollectorHealthDto::empty,
                (engine, nowSec) -> engine.queryCollectorHealth());
    }

    /**
     * サーバー全体の総合概況KPIを非同期で取得
     */
    public CompletableFuture<OverviewSummaryDto> getOverviewSummaryAsync(TimeWindow window) {
        String cacheKey = "overview:" + window.getId();
        return cachedQuery(overviewCache, cacheKey, OverviewSummaryDto::empty,
                (engine, nowSec) -> engine.queryOverviewSummary(window, nowSec));
    }

    public CompletableFuture<List<ServerPerformanceSample>> getServerPerformanceAsync(TimeWindow window, int limit) {
        String cacheKey = window.getId() + ":" + limit;
        return cachedQuery(performanceCache, cacheKey, Collections::emptyList,
                (engine, nowSec) -> engine.queryServerPerformance(window, limit, nowSec));
    }

    public CompletableFuture<List<ChunkLoadSample>> getChunkLoadHistoryAsync(
            String dimension, TimeWindow window, int limit) {
        String dim = dimension == null ? "all" : dimension;
        String cacheKey = dim + ":" + window.getId() + ":" + limit;
        return cachedQuery(chunkHistoryCache, cacheKey, Collections::emptyList,
                (engine, nowSec) -> engine.queryChunkLoadHistory(dim, window, limit, nowSec));
    }

    public CompletableFuture<List<ChunkLoadSummaryDto>> getTopLoadedChunksAsync(
            String dimension, TimeWindow window, int limit) {
        String dim = dimension == null ? "all" : dimension;
        String cacheKey = dim + ":" + window.getId() + ":" + limit;
        return cachedQuery(chunkSummaryCache, cacheKey, Collections::emptyList,
                (engine, nowSec) -> engine.queryTopLoadedChunks(dim, window, limit, nowSec));
    }

    public CompletableFuture<List<ChunkProfileRecord>> getChunkProfilesAsync(TimeWindow window, int limit) {
        // Profiles are short, infrequent sessions; bypass the minute cache so a completed run appears immediately.
        return queryAsync((engine, nowSec) -> engine.queryChunkProfiles(window, limit, nowSec),
                Collections::emptyList);
    }

    /**
     * ゲームイベントを新しい順に非同期で取得 (イベントは随時追加されるのでキャッシュしない)
     */
    public CompletableFuture<List<GameEventDto>> getGameEventsAsync(String typePrefix, UUID nationUuid, UUID playerUuid,
                                                                    TimeWindow window, int limit) {
        return queryAsync((engine, nowSec) -> engine.queryGameEvents(typePrefix, nationUuid, playerUuid,
                        window.getStartEpochSec(nowSec), nowSec, limit),
                Collections::emptyList);
    }

    /**
     * ゲームイベントをキーごとに集計して非同期で取得
     */
    public CompletableFuture<List<GameEventAggregateDto>> aggregateGameEventsAsync(String typePrefix, UUID nationUuid,
                                                                                  GameEventGroupBy groupBy,
                                                                                  TimeWindow window, int limit) {
        return queryAsync((engine, nowSec) -> engine.aggregateGameEvents(typePrefix, nationUuid, groupBy,
                        window.getStartEpochSec(nowSec), nowSec, limit),
                Collections::emptyList);
    }

    public CompletableFuture<List<NationHistoryPointDto>> getNationHistoryAsync(UUID nationUuid, TimeWindow window) {
        return queryAsync((engine, nowSec) -> engine.queryNationHistory(nationUuid, window.getStartEpochSec(nowSec), nowSec),
                Collections::emptyList);
    }

    public CompletableFuture<Long> countNewPlayersAsync(TimeWindow window) {
        return queryAsync((engine, nowSec) -> engine.countNewPlayers(window.getStartEpochSec(nowSec), nowSec),
                () -> 0L);
    }

    public CompletableFuture<List<EconomyHistoryPointDto>> getEconomyHistoryAsync(TimeWindow window) {
        return queryAsync((engine, nowSec) -> engine.queryEconomyHistory(window.getStartEpochSec(nowSec), nowSec),
                Collections::emptyList);
    }

    public void clearCache() {
        playerCache.clear();
        topPlayersCache.clear();
        groupCache.clear();
        allGroupsCache.clear();
        detectorCache.clear();
        heatmapCache.clear();
        healthCache.clear();
        overviewCache.clear();
        performanceCache.clear();
        chunkHistoryCache.clear();
        chunkSummaryCache.clear();
    }
}
