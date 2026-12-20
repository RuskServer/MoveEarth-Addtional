package com.ruskserver.moveearth_addtional.tracks.geometry;

import com.ruskserver.moveearth_addtional.tracks.TrackSize;


import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TrackTopologyTest {
    private List<TrackTopology.Wheel> row(TrackSize size) {
        return List.of(new TrackTopology.Wheel(0, 1, true, size), new TrackTopology.Wheel(2, 1, false, size),
                new TrackTopology.Wheel(4, 1, false, size), new TrackTopology.Wheel(6, 1, true, size));
    }

    @Test
    void allThreeSizesConnectWithoutManualEndpoints() {
        for (TrackSize size : TrackSize.values()) {
            var results = TrackTopology.connect(row(size));
            assertEquals(1, results.size());
            assertTrue(results.getFirst().valid());
        }
    }

    @Test
    void levelMountsPreserveLoweredWheelCentersAndStroke() {
        for (TrackSize size : TrackSize.values()) {
            assertEquals(0, size.restOffset(true));
            assertEquals(-1, size.restOffset(false));
            double mountHeight = 1.5;
            double restCenter = mountHeight + size.restOffset(false);
            assertEquals(0.5, restCenter);
            assertTrue(restCenter + size.travel() < mountHeight);
            assertTrue(restCenter - size.travel() < restCenter);
            assertTrue(TrackTopology.connect(row(size)).getFirst().valid());
        }
    }

    @Test
    void legacyLoweredMountsRequireReplacement() {
        for (TrackSize size : TrackSize.values()) {
            var wheels = new ArrayList<>(row(size));
            wheels.set(1, new TrackTopology.Wheel(2, 0, false, size));
            wheels.set(2, new TrackTopology.Wheel(4, 0, false, size));
            assertTrue(TrackTopology.connect(wheels).stream().noneMatch(TrackTopology.Result::valid));
        }
    }

    @Test
    void placementOrderDoesNotChangeConnections() {
        var wheels = new ArrayList<>(row(TrackSize.MEDIUM));
        var expected = TrackTopology.connect(wheels);
        Collections.reverse(wheels);
        assertEquals(expected, TrackTopology.connect(wheels));
    }

    @Test
    void stackedLoopsAtIdenticalHorizontalCoordinatesConnectIndependently() {
        var wheels = new ArrayList<>(row(TrackSize.MEDIUM));
        row(TrackSize.LARGE).forEach(wheel -> wheels.add(new TrackTopology.Wheel(
                wheel.along(), wheel.height() + 3, wheel.end(), wheel.size())));
        Collections.reverse(wheels);
        var results = TrackTopology.connect(wheels);
        assertEquals(2, results.size());
        assertTrue(results.stream().allMatch(TrackTopology.Result::valid));
        assertTrue(results.stream().allMatch(result -> result.wheels().stream()
                .map(TrackTopology.Wheel::height).distinct().count() == 1));
    }

    @Test
    void mixedSizesFailClosed() {
        var wheels = new ArrayList<>(row(TrackSize.MEDIUM));
        wheels.set(1, new TrackTopology.Wheel(2, 1, false, TrackSize.SMALL));
        assertEquals("size_mismatch", TrackTopology.connect(wheels).getFirst().error());
    }

    @Test
    void extraEndpointDoesNotChooseAnArbitraryLoop() {
        var wheels = new ArrayList<>(row(TrackSize.MEDIUM));
        wheels.add(new TrackTopology.Wheel(3, 1, true, TrackSize.MEDIUM));
        assertEquals("endpoints", TrackTopology.connect(wheels).getFirst().error());
    }

    @Test
    void removingMiddleWheelBreaksLoopAcrossGap() {
        var wheels = new ArrayList<>(row(TrackSize.MEDIUM));
        wheels.remove(1);
        assertTrue(TrackTopology.connect(wheels).stream().noneMatch(TrackTopology.Result::valid));
    }

    @Test
    void separateRowsAlongSamePlaneStaySeparate() {
        var wheels = new ArrayList<>(row(TrackSize.MEDIUM));
        row(TrackSize.MEDIUM).forEach(wheel -> wheels.add(new TrackTopology.Wheel(
                wheel.along() + 12, wheel.height(), wheel.end(), wheel.size())));
        var results = TrackTopology.connect(wheels);
        assertEquals(2, results.size());
        assertTrue(results.stream().allMatch(TrackTopology.Result::valid));
    }

    @Test
    void unsupportedHeightsFailClosed() {
        var wheels = new ArrayList<>(row(TrackSize.MEDIUM));
        wheels.set(1, new TrackTopology.Wheel(2, 0, false, TrackSize.MEDIUM));
        assertTrue(TrackTopology.connect(wheels).stream().noneMatch(TrackTopology.Result::valid));
    }

    @Test
    void adjacentWheelsOfEverySizeConnect() {
        for (TrackSize size : TrackSize.values()) {
            var wheels = List.of(new TrackTopology.Wheel(0, 1, true, size),
                    new TrackTopology.Wheel(1, 1, false, size),
                    new TrackTopology.Wheel(2, 1, false, size),
                    new TrackTopology.Wheel(3, 1, true, size));
            assertTrue(TrackTopology.connect(wheels).getFirst().valid(), size.id());
        }
    }

    @Test
    void adjacentLargeWheelsAutomaticallyReduceRadius() {
        var wheels = List.of(new TrackTopology.Wheel(0, 1, true, TrackSize.LARGE),
                new TrackTopology.Wheel(1, 1, false, TrackSize.LARGE),
                new TrackTopology.Wheel(2, 1, false, TrackSize.LARGE),
                new TrackTopology.Wheel(3, 1, true, TrackSize.LARGE));
        assertTrue(TrackTopology.connect(wheels).getFirst().valid());
        double scale = TrackTopology.radiusScale(wheels);
        assertTrue(scale > 0 && scale < 1);
        assertTrue(2 * TrackSize.LARGE.radius(false) * scale < 1);
        for (int index = 1; index < wheels.size(); index++) {
            var previous = wheels.get(index - 1);
            var current = wheels.get(index);
            for (int previousDirection : new int[]{-1, 1}) {
                for (int currentDirection : new int[]{-1, 1}) {
                    double previousHeight = previous.height() + previous.size().restOffset(previous.end())
                            + (previous.end() ? 0 : previousDirection * previous.size().travel());
                    double currentHeight = current.height() + current.size().restOffset(current.end())
                            + (current.end() ? 0 : currentDirection * current.size().travel());
                    double distance = Math.hypot(current.along() - previous.along(), currentHeight - previousHeight);
                    assertTrue((previous.size().radius(previous.end()) + current.size().radius(current.end())) * scale < distance);
                }
            }
        }
    }

    @Test
    void spacedWheelsRetainOriginalRadiusAndCorrectionIgnoresPlacementOrder() {
        for (TrackSize size : TrackSize.values()) assertEquals(1, TrackTopology.radiusScale(row(size)), 1e-9);
        var wheels = new ArrayList<>(List.of(new TrackTopology.Wheel(0, 1, true, TrackSize.LARGE),
                new TrackTopology.Wheel(1, 1, false, TrackSize.LARGE),
                new TrackTopology.Wheel(2, 1, false, TrackSize.LARGE),
                new TrackTopology.Wheel(3, 1, true, TrackSize.LARGE)));
        double scale = TrackTopology.radiusScale(wheels);
        Collections.reverse(wheels);
        assertEquals(scale, TrackTopology.radiusScale(wheels), 1e-9);
    }

    @Test
    void duplicateColumnCannotBecomeVerticalTrack() {
        var wheels = new ArrayList<>(row(TrackSize.MEDIUM));
        wheels.add(new TrackTopology.Wheel(2, 1, false, TrackSize.MEDIUM));
        assertEquals("overlap", TrackTopology.connect(wheels).getFirst().error());
    }
}
