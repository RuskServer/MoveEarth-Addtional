package com.ruskserver.moveearth_addtional.tracks.geometry;

import com.ruskserver.moveearth_addtional.tracks.TrackSize;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class TrackTopology {
    public record Wheel(int along, int height, boolean end, TrackSize size) { }
    public record Result(List<Wheel> wheels, String error) {
        public boolean valid() { return error.isEmpty(); }
    }

    private TrackTopology() { }

    public static List<Result> connect(List<Wheel> input) {
        // Distinct mounting heights are distinct loops, even with identical along coordinates.
        var rows = new java.util.TreeMap<Integer, List<Wheel>>();
        input.forEach(wheel -> rows.computeIfAbsent(wheel.height(), ignored -> new ArrayList<>()).add(wheel));
        return rows.values().stream().flatMap(row -> connectRow(row).stream()).toList();
    }

    private static List<Result> connectRow(List<Wheel> input) {
        List<Wheel> sorted = input.stream().sorted(Comparator.comparingInt(Wheel::along)
                .thenComparingInt(Wheel::height)).toList();
        List<Result> result = new ArrayList<>();
        List<Wheel> group = new ArrayList<>();
        for (Wheel wheel : sorted) {
            if (!group.isEmpty()) {
                Wheel previous = group.getLast();
                if (wheel.along - previous.along > Math.max(previous.size.maxGap, wheel.size.maxGap)) {
                    result.add(validate(group));
                    group = new ArrayList<>();
                }
            }
            group.add(wheel);
        }
        if (!group.isEmpty()) result.add(validate(group));
        return List.copyOf(result);
    }

    private static Result validate(List<Wheel> group) {
        List<Wheel> wheels = List.copyOf(group);
        Wheel first = wheels.getFirst();
        Wheel last = wheels.getLast();
        if (wheels.size() > 18 || last.along - first.along > 48) return new Result(wheels, "too_long");
        if (wheels.stream().anyMatch(wheel -> wheel.size != first.size)) return new Result(wheels, "size_mismatch");
        if (wheels.size() < 4 || !first.end || !last.end
                || wheels.stream().filter(Wheel::end).count() != 2) return new Result(wheels, "endpoints");
        if (first.height != last.height) return new Result(wheels, "height");
        for (int index = 1; index < wheels.size(); index++) {
            Wheel previous = wheels.get(index - 1);
            Wheel current = wheels.get(index);
            if (current.height != first.height) return new Result(wheels, "height");
            if (current.along == previous.along)
                return new Result(wheels, "overlap");
        }
        return new Result(wheels, "");
    }

    public static double radiusScale(List<Wheel> wheels) {
        List<Wheel> sorted = wheels.stream().sorted(Comparator.comparingInt(Wheel::along)).toList();
        double scale = 1;
        for (int index = 1; index < sorted.size(); index++) {
            Wheel previous = sorted.get(index - 1);
            Wheel current = sorted.get(index);
            double travel = (previous.end ? 0 : previous.size.travel()) + (current.end ? 0 : current.size.travel());
            double height = Math.max(0, Math.abs(current.height + current.size.restOffset(current.end)
                    - previous.height - previous.size.restOffset(previous.end)) - travel);
            double distance = Math.hypot(current.along - previous.along, height);
            double radii = previous.size.radius(previous.end) + current.size.radius(current.end);
            scale = Math.min(scale, Math.max(0, distance - 0.02) / radii);
        }
        return scale;
    }
}
