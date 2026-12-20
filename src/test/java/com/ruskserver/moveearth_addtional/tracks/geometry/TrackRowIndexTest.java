package com.ruskserver.moveearth_addtional.tracks.geometry;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TrackRowIndexTest {
    private final Map<Integer, String> world = new HashMap<>();
    private final TrackRowIndex<Integer, String> index = new TrackRowIndex<>();

    private Set<String> place(int position, String row) {
        world.put(position, row);
        index.markPosition(position);
        return index.update(world::get);
    }

    @Test
    void placingAWheelRebuildsOnlyItsRow() {
        place(1, "left");
        place(2, "left");
        place(10, "right");
        assertEquals(Set.of("left"), place(3, "left"));
        assertEquals(Set.of(1, 2, 3), index.members("left"));
        assertEquals(Set.of(10), index.members("right"));
    }

    @Test
    void removalRebuildsTheRowItLeft() {
        place(1, "left");
        place(10, "right");
        world.remove(1);
        index.markPosition(1);
        assertEquals(Set.of("left"), index.update(world::get));
        assertTrue(index.members("left").isEmpty());
        assertNull(index.rowOf(1));
    }

    @Test
    void movingAWheelRebuildsBothRows() {
        place(1, "left");
        place(10, "right");
        assertEquals(Set.of("left", "right"), place(1, "right"));
        assertEquals(Set.of(1, 10), index.members("right"));
    }

    @Test
    void invalidLoopReKeysEveryMemberOfItsRow() {
        place(1, "body-a");
        place(2, "body-a");
        place(10, "other");
        // The vehicle was re-created: the same positions now belong to a different body.
        world.put(1, "body-b");
        world.put(2, "body-b");
        index.markRow("body-a");
        assertEquals(Set.of("body-a", "body-b"), index.update(world::get));
        assertEquals(Set.of(1, 2), index.members("body-b"));
        assertEquals(Set.of(10), index.members("other"));
    }

    @Test
    void cleanIndexReportsNothing() {
        place(1, "left");
        assertFalse(index.dirty());
        assertTrue(index.update(world::get).isEmpty());
    }
}
