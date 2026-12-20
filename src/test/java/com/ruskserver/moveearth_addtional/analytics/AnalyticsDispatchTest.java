package com.ruskserver.moveearth_addtional.analytics;

import com.ruskserver.moveearth_addtional.analytics.query.AnalyticsQueryService;
import com.ruskserver.moveearth_addtional.analytics.query.dto.TimeWindow;
import com.ruskserver.moveearth_addtional.analytics.storage.AnalyticsStorageEngine;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AnalyticsDispatchTest {
    @Test void legacyWindowNamesAndFallback() {
        for (String name : List.of("1D", "1day", "24H")) assertSame(TimeWindow.DAY_1, TimeWindow.parse(name));
        for (String name : List.of("30d", "30DAYS")) assertSame(TimeWindow.DAYS_30, TimeWindow.parse(name));
        for (String name : List.of("ALL", "all_time")) assertSame(TimeWindow.ALL_TIME, TimeWindow.parse(name));
        for (String name : List.of("7days", "", "unknown")) assertSame(TimeWindow.DAYS_7, TimeWindow.parse(name));
        assertSame(TimeWindow.DAYS_7, TimeWindow.parse(null));
    }

    @Test void retriesMissingSummariesAndOfflineQueriesButCachesSuccessfulEmptyLists() {
        var service = new AnalyticsQueryService();
        var calls = new ConcurrentHashMap<String, Integer>();
        var open = new AtomicBoolean();
        var type = AnalyticsStorageEngine.class;
        service.setStorageEngineOverride((AnalyticsStorageEngine) Proxy.newProxyInstance(
                type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
                    String name = method.getName();
                    if (name.equals("isOpen")) return open.get();
                    calls.merge(name, 1, Integer::sum);
                    return switch (name) {
                        case "queryPlayerSummary", "queryGroupSummary" -> Optional.empty();
                        case "queryTopActivePlayers", "queryChunkProfiles" -> List.of();
                        default -> throw new AssertionError(name);
                    };
                }));
        var window = TimeWindow.DAY_1;
        var id = UUID.randomUUID();
        assertTrue(service.getTopActivePlayersAsync(window, 5).join().isEmpty());
        assertTrue(calls.isEmpty());
        open.set(true);
        for (int i = 0; i < 2; i++) {
            service.getPlayerSummaryAsync(id, window).join();
            service.getGroupSummaryAsync(id, window).join();
            service.getTopActivePlayersAsync(window, 5).join();
            service.getChunkProfilesAsync(window, 5).join();
        }
        assertEquals(2, calls.get("queryPlayerSummary"));
        assertEquals(2, calls.get("queryGroupSummary"));
        assertEquals(1, calls.get("queryTopActivePlayers"));
        assertEquals(2, calls.get("queryChunkProfiles"));
        service.clearCache();
        service.getTopActivePlayersAsync(window, 5).join();
        assertEquals(2, calls.get("queryTopActivePlayers"));
    }
}
