package com.ruskserver.lunar.ship;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;

import com.ruskserver.lunar.physics.LunarPhysics;
import com.ruskserver.lunar.ship.LunarShipData.Joint;
import com.ruskserver.lunar.ship.ServerShip.PhysicsInput;

final class ShipJoints {
    private ShipJoints() {}

    private record Link(ServerShip first, ServerShip second, LunarPhysics.Hinge hinge) {
        ServerShip other(ServerShip ship) {
            return ship == first ? second : first;
        }
    }

    static Set<ServerShip> waitingForPhysics(LunarShipData data, List<ServerShip> ships) {
        if (!data.hasJoints()) return Set.of();
        var byIdentity = new HashMap<UUID, ServerShip>();
        var waiting = new HashSet<ServerShip>();
        var queue = new ArrayDeque<ServerShip>();
        for (var ship : ships) {
            if (ship.save != data) continue;
            byIdentity.put(ship.circuit.identity(), ship);
            if (ship.job() != null && waiting.add(ship)) queue.add(ship);
        }
        if (queue.isEmpty()) return Set.of();
        var neighbors = new HashMap<ServerShip, List<ServerShip>>();
        for (var joint : data.joints()) {
            var first = byIdentity.get(joint.first().ship());
            var second = byIdentity.get(joint.second().ship());
            if (first == null || second == null) continue;
            neighbors.computeIfAbsent(first, ignored -> new ArrayList<>()).add(second);
            neighbors.computeIfAbsent(second, ignored -> new ArrayList<>()).add(first);
        }
        while (!queue.isEmpty()) {
            for (var other : neighbors.getOrDefault(queue.removeFirst(), List.of())) {
                if (waiting.add(other)) queue.add(other);
            }
        }
        return waiting;
    }

    static void schedule(LunarShipData data, Map<ServerShip, PhysicsInput> inputs, Executor executor) {
        if (!data.hasJoints()) {
            inputs.forEach((ship, input) -> ship.schedulePhysics(input, executor));
            return;
        }
        var byIdentity = new HashMap<UUID, ServerShip>();
        inputs.keySet().forEach(ship -> {
            if (ship.save == data) byIdentity.put(ship.circuit.identity(), ship);
        });
        var links = new HashMap<ServerShip, List<Link>>();
        for (Joint joint : data.joints()) {
            var a = joint.first();
            var b = joint.second();
            ServerShip first = byIdentity.get(a.ship());
            ServerShip second = byIdentity.get(b.ship());
            if (first == null || second == null) continue;
            var link = new Link(first, second, new LunarPhysics.Hinge(first.hull, a.anchor(), a.axis(),
                second.hull, b.anchor(), b.axis()));
            links.computeIfAbsent(first, ignored -> new ArrayList<>()).add(link);
            links.computeIfAbsent(second, ignored -> new ArrayList<>()).add(link);
        }
        Set<ServerShip> visited = new HashSet<>();
        for (var entry : inputs.entrySet()) {
            ServerShip ship = entry.getKey();
            if (!links.containsKey(ship)) {
                ship.schedulePhysics(entry.getValue(), executor);
            } else if (visited.add(ship)) {
                scheduleGroup(ship, inputs, links, visited, executor);
            }
        }
    }

    private static void scheduleGroup(ServerShip root, Map<ServerShip, PhysicsInput> inputs,
                                      Map<ServerShip, List<Link>> links, Set<ServerShip> visited, Executor executor) {
        var group = new LinkedHashMap<ServerShip, PhysicsInput>();
        var hinges = new ArrayList<LunarPhysics.Hinge>();
        var queue = new ArrayDeque<ServerShip>();
        queue.add(root);
        while (!queue.isEmpty()) {
            var ship = queue.removeFirst();
            group.put(ship, inputs.get(ship));
            for (Link link : links.get(ship)) {
                if (link.first() == ship) hinges.add(link.hinge());
                var other = link.other(ship);
                if (visited.add(other)) queue.addLast(other);
            }
        }
        ServerShip.scheduleJointedPhysics(group, hinges, executor);
    }
}
