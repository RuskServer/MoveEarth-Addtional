package com.ruskserver.moveearth_addtional.tracks.geometry;

import com.ruskserver.moveearth_addtional.tracks.TrackSize;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TrackPathTest {
    @Test
    void outlineKeepsRaisedEndsAndLowMiddleForEverySize() {
        for (TrackSize size : TrackSize.values()) {
            double endRadius = size.radius(true);
            double middleRadius = size.radius(false);
            var outline = TrackPath.outline(List.of(new TrackPath.Circle(0, 1, endRadius),
                    new TrackPath.Circle(2, 0, middleRadius), new TrackPath.Circle(4, 0, middleRadius),
                    new TrackPath.Circle(6, 1, endRadius)));
            assertTrue(outline.size() > 10);
            assertEquals(1 + endRadius, outline.stream().mapToDouble(TrackPath.Point::height).max().orElseThrow(), 1e-9);
            assertEquals(-middleRadius, outline.stream().mapToDouble(TrackPath.Point::height).min().orElseThrow(), 1e-9);
            assertEquals(-endRadius, outline.stream().mapToDouble(TrackPath.Point::along).min().orElseThrow(), 1e-9);
            assertEquals(6 + endRadius, outline.stream().mapToDouble(TrackPath.Point::along).max().orElseThrow(), 1e-9);
            for (int index = 0; index < outline.size(); index++) {
                var first = outline.get(index);
                var second = outline.get((index + 1) % outline.size());
                var third = outline.get((index + 2) % outline.size());
                double cross = (second.along() - first.along()) * (third.height() - second.height())
                        - (second.height() - first.height()) * (third.along() - second.along());
                assertTrue(cross > 0, "The belt must remain a convex, non-crossing loop");
            }
        }
    }

    @Test
    void outlineDoesNotDependOnInputOrder() {
        var first = new TrackPath.Circle(0, 1, 0.55);
        var second = new TrackPath.Circle(2, 0, 0.34);
        var third = new TrackPath.Circle(4, 1, 0.55);
        assertEquals(TrackPath.outline(List.of(first, second, third)), TrackPath.outline(List.of(third, first, second)));
    }
}
