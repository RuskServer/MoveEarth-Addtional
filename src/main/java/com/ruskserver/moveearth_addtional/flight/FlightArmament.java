package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarForceController;
import com.ruskserver.moveearth_addtional.ModSounds;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class FlightArmament {
    // One transient counter per physical gun. Reload time does not count as a pause.
    static final class Recoil {
        private long lastShot = Long.MIN_VALUE;
        private int followUps;

        double fire(long now, int interval) {
            if (lastShot != Long.MIN_VALUE && now > lastShot && now - lastShot <= interval + 10L)
                followUps = Math.min(4, followUps + 1);
            else
                followUps = 0;
            lastShot = now;
            return 8.0 * (1.0 - .1 * followUps);
        }
    }

    record Mount(BlockPos rear, Direction facing, int length) {}

    private Map<BlockPos, BlockState> layout;
    private List<Mount> mounts = List.of();
    private long lastInput = Long.MIN_VALUE;
    private boolean trigger;
    private FlightPackets.WeaponStatus lastStatus;
    private FlightPackets.GunSights lastSights;
    private long triggerSince;

    private CannonDesign selected;

    void input(long now, boolean firing, CannonDesign group) {
        if (lastInput == now) return;
        if (firing && (!java.util.Objects.equals(selected, group) || !trigger || now - lastInput > 3)) triggerSince = now;
        lastInput = now;
        trigger = firing;
        selected = group;
    }

    private long retryMounts;
    private void updateMounts(LunarForceController.Frame frame) {
        var blocks = frame.blocks();
        long now = frame.level().getGameTime();
        if (layout == blocks && now < retryMounts) return;
        retryMounts = Long.MAX_VALUE;
        layout = blocks;
        var valid = new ArrayList<Mount>();
        blocks.forEach((rear, state) -> {
            if (!state.is(ModBlocks.SHIP_CHAIN_GUN.get()) || state.getValue(ChainGunBlock.PART) != 0) return;
            var direction = ChainGunBlock.facing(state);
            if (!(frame.level().getBlockEntity(frame.backingOrigin().offset(rear)) instanceof ChainGunMagazine magazine)
                    || magazine.design() == null) {
                // Lunar can publish geometry before the backing block entities finish loading.
                retryMounts = now + 20;
                return;
            }
            var design = magazine.design();
            int length = magazine.placedLength();
            for (int i = 1; i < length; i++) {
                var part = blocks.get(rear.relative(direction, i));
                if (part == null || !ChainGunBlock.matches(state, part, ChainGunBlock.part(i, length, design))) return;
            }
            valid.add(new Mount(rear, direction, length));
        });
        valid.sort(java.util.Comparator.comparing(Mount::rear));
        mounts = List.copyOf(valid);
    }

    void tick(LunarForceController.Frame frame, LunarForceController.ForceSink sink, ServerPlayer pilot, int seat, boolean feedback) {
        if (!pilot.connection.hasChannel(FlightPackets.WeaponStatus.TYPE)) return;
        updateMounts(frame);
        var level = frame.level();
        long time = level.getGameTime();
        boolean wantsShot = AirTdm.canShoot(pilot, frame.id()) && !mounts.isEmpty() && trigger && time - lastInput <= 3;
        if (!wantsShot && !feedback) return;

        CannonVolley volley = null;
        if (wantsShot) {
            for (var mount : mounts) {
                var backing = frame.backingOrigin().offset(mount.rear());
                if (!(level.getBlockEntity(backing) instanceof ChainGunMagazine magazine)) continue;
                var design = magazine.design();
                if (design == null || (selected != null && !selected.equals(design)) || time - triggerSince < design.spinUp() || !magazine.ready(time)) continue;
                boolean arena = AirTdm.supplied(pilot, frame.id());
                if (arena) {
                    var sources = feeds(frame,mount,backing,design);
                    boolean hasReady = false, fired = false;
                    for (var store : sources) {
                        if (!store.ready) continue;
                        hasReady = true;
                        if (store.arenaStock.fire(design.caliber(), design.casing())) { fired = true; break; }
                    }
                    if (hasReady && !design.directFeed()) magazine.arenaRackRequired = true;
                    if (magazine.arenaRackRequired && !fired) {
                        magazine.emptyFeed(time);
                        continue;
                    }
                }
                var kind = arena ? magazine.loadedKind() : magazine.consume();
                if (kind == null) {
                    var stack = AmmoStore.take(feeds(frame,mount,backing,design), magazine::accepts);
                    if (!stack.isEmpty()) kind = AmmunitionDesign.kindOf(AmmunitionDesign.fromRounds(stack));
                }
                if (kind == null) {
                    magazine.emptyFeed(time);
                    continue;
                }

                magazine.fired(time);
                var axis = Vec3.atLowerCornerOf(mount.facing().getNormal());
                var direction = frame.transform().toWorld(axis).subtract(frame.transform().origin());
                if (level.random.nextDouble() < design.obstructionRisk()) {
                    malfunction(frame, pilot, mount, backing);
                } else {
                    applyRecoil(sink, mount.rear(), direction, design, magazine.recoil, time);
                    if (volley == null) volley = new CannonVolley(level, pilot);
                    CannonBallistics.fire(frame, pilot, mount, design, kind, direction, volley);
                }
            }
        }
        if (volley != null) CannonEffectBroadcast.send(frame.level(), frame.backingOrigin(), frame.renderGeneration(), volley);
        // Inventory counts are HUD data. Sample at the scheduled rate even when fast guns fire every tick.
        if (feedback) updateStatus(frame, pilot, seat);
    }

    static void applyRecoil(LunarForceController.ForceSink sink, BlockPos rear, Vec3 worldDirection,
                            CannonDesign design, Recoil recoil, long now) {
        Vec3 breech = Vec3.atBottomCenterOf(rear).add(0, design.boreHeight(), 0);
        sink.applyImpulse(breech, worldDirection.scale(-recoil.fire(now, design.interval()) * design.recoilImpulse()));
    }

    private void updateStatus(LunarForceController.Frame frame, ServerPlayer pilot, int seat) {
        boolean arena = AirTdm.supplied(pilot,frame.id());
        boolean enhanced = pilot.connection.hasChannel(FlightPackets.GunSights.TYPE);
        var sights = new ArrayList<FlightPackets.Sight>();
        class Counts {
            final int index;
            int count, chamber, ready, reserve;
            boolean hasReady;
            final Set<AmmoStore> feeds = new java.util.HashSet<>();
            Counts(int index) { this.index = index; }
            void add(AmmoStore cell, int amount) {
                if (cell.ready) { hasReady = true; ready += amount; }
                else reserve += amount;
            }
            int immediate() { return hasReady ? ready + (arena ? 0 : chamber) : -1; }
            int stock() { return arena ? -1 : reserve + (hasReady ? 0 : chamber); }
        }
        var all = new Counts(-1);
        var groups = new java.util.LinkedHashMap<CannonDesign, Counts>();
        var seen = new HashMap<AmmoStore, Map<Integer, Integer>>();
        for (var mount : mounts) {
            var backing = frame.backingOrigin().offset(mount.rear());
            if (!(frame.level().getBlockEntity(backing) instanceof ChainGunMagazine magazine)) continue;
            var design = magazine.design();
            if (design == null) continue;
            var totals = groups.computeIfAbsent(design, ignored -> new Counts(groups.size()));
            totals.count++;
            totals.chamber += magazine.rounds();
            all.chamber += magazine.rounds();
            if (enhanced) sights.add(new FlightPackets.Sight(totals.index,mount.rear(),mount.facing(),mount.length()));
            var cells = new java.util.LinkedHashSet<>(feeds(frame,mount,backing,design));
            if (arena && !design.directFeed()) {
                if (!cells.isEmpty()) magazine.arenaRackRequired = true;
                if (magazine.arenaRackRequired) all.hasReady = totals.hasReady = true;
            }
            if (!arena) {
                for (var cell : List.copyOf(cells)) {
                    if (cell.ready && !totals.feeds.contains(cell)) upstream(frame,cell.getBlockPos(),cells);
                }
                upstream(frame,backing,cells);
            }
            for (var cell : cells) {
                if (!totals.feeds.add(cell)) continue;
                var inventory = seen.computeIfAbsent(cell, ignored -> new HashMap<>());
                int key = design.ammoKey();
                var rounds = inventory.get(key);
                if (rounds == null) {
                    rounds = arena ? cell.arenaStock.remaining(design.caliber(), design.casing()) : countRounds(cell,magazine);
                    inventory.put(key,rounds);
                    all.add(cell,rounds);
                }
                totals.add(cell,rounds);
            }
        }
        var slots = new ArrayList<FlightPackets.Group>(groups.size());
        groups.forEach((d,c) -> slots.add(new FlightPackets.Group(d,c.count,
                enhanced ? c.immediate() : c.chamber, enhanced ? c.stock() : c.ready+c.reserve)));
        var status = new FlightPackets.WeaponStatus(seat,enhanced ? all.immediate() : all.chamber,
                enhanced ? all.stock() : all.ready+all.reserve,List.copyOf(slots));
        boolean refresh = frame.level().getGameTime() % 40 == 0;
        if (!status.equals(lastStatus) || refresh) {
            PacketDistributor.sendToPlayer(pilot,status);
            lastStatus = status;
        }
        if (enhanced) {
            var payload = new FlightPackets.GunSights(seat,List.copyOf(sights));
            if (!payload.equals(lastSights) || refresh) {
                PacketDistributor.sendToPlayer(pilot,payload);
                lastSights = payload;
            }
        }
    }

    private static void upstream(LunarForceController.Frame frame, BlockPos outlet, Set<AmmoStore> cells) {
        for (var flow : Direction.values()) {
            if (flow == Direction.DOWN) continue;
            var lift = outlet.relative(flow.getOpposite());
            var state = frame.blocks().get(lift.subtract(frame.backingOrigin()));
            if (state == null || !(state.getBlock() instanceof ShellHoistBlock) || ShellHoistBlock.flow(state) != flow) continue;
            var store = ShellHoist.supply(frame.level(),lift,flow);
            if (store == null || cells.contains(store)) continue;
            for (var cell : store.group()) {
                if (frame.blocks().containsKey(cell.getBlockPos().subtract(frame.backingOrigin()))) cells.add(cell);
            }
        }
    }

    private static List<AmmoStore> feeds(LunarForceController.Frame frame, Mount mount, BlockPos rear, CannonDesign design) {
        var stores = new java.util.LinkedHashSet<AmmoStore>();
        for (var side : Direction.values()) {
            if (!frame.blocks().containsKey(mount.rear().relative(side))) continue;
            var cell = AmmoStore.at(frame.level(), rear.relative(side));
            if (cell == null || stores.contains(cell) || !cell.ready && !design.directFeed()) continue;
            var group = cell.group();
            for (int i = 0; i < group.size(); i++) {
                var linked = group.get(i);
                if (linked.ready) linked.arenaStock.layout(i, group.size());
                if (frame.blocks().containsKey(linked.getBlockPos().subtract(frame.backingOrigin()))) stores.add(linked);
            }
        }
        return List.copyOf(stores);
    }

    private static int countRounds(AmmoStore chest, ChainGunMagazine magazine) {
        int total = 0;
        for (int i = 0; i < chest.racks.getContainerSize(); i++) {
            var stack = chest.racks.getItem(i);
            if (magazine.accepts(stack)) total += stack.getCount();
        }
        return total;
    }

    private static void malfunction(LunarForceController.Frame frame, ServerPlayer pilot, Mount mount, BlockPos backing) {
        var point = frame.transform().toWorld(Vec3.atCenterOf(mount.rear()));
        var level = frame.level();
        level.sendParticles(ParticleTypes.EXPLOSION, point.x, point.y, point.z, 1, 0, 0, 0, 0);
        level.playSound(null, point.x, point.y, point.z, ModSounds.CANNON_BURST.get(), SoundSource.BLOCKS, 1.1F, .95F);
        FlightGunImpacts.queueBurst(level, pilot, backing, frame.id(), point);
        pilot.sendSystemMessage(com.ruskserver.moveearth_addtional.ui.MoveEarthMessage.warning(
                net.minecraft.network.chat.Component.translatable("cannon.moveearth_addtional.burst")));
    }
}
