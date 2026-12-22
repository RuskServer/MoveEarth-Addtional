package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarForceController;
import com.ruskserver.moveearth_addtional.ModSounds;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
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
    private long triggerSince;

    private CannonDesign selected;

    void input(long now, boolean firing, CannonDesign group) {
        if (lastInput == now) return;
        if (firing && (!java.util.Objects.equals(selected, group) || !trigger || now - lastInput > 3)) triggerSince = now;
        lastInput = now;
        trigger = firing;
        selected = group;
    }

    private void updateMounts(LunarForceController.Frame frame) {
        var blocks = frame.blocks();
        if (layout == blocks) return;
        layout = blocks;
        var valid = new ArrayList<Mount>();
        blocks.forEach((rear, state) -> {
            if (!state.is(ModBlocks.SHIP_CHAIN_GUN.get()) || state.getValue(ChainGunBlock.PART) != 0) return;
            var direction = ChainGunBlock.facing(state);
            if (!(frame.level().getBlockEntity(frame.backingOrigin().offset(rear)) instanceof ChainGunMagazine magazine)) return;
            var design = magazine.design();
            if (design == null) return;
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
                var kind = AirTdm.supplied(pilot, frame.id()) ? magazine.loadedKind() : magazine.consume();
                if (kind == null) kind = takeRound(ammoChest(frame, mount, backing), magazine);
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
                    CannonBallistics.fire(frame, pilot, mount, design, kind, axis, direction, volley);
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
        int loaded = 0, reserve = 0;
        class Counts {
            int count, loaded, reserve;
            final Set<ChestBlockEntity> feeds = new java.util.HashSet<>();
        }
        var groups = new java.util.LinkedHashMap<CannonDesign, Counts>();
        var seen = new HashMap<ChestBlockEntity, Map<Integer, Integer>>();
        for (var mount : mounts) {
            var backing = frame.backingOrigin().offset(mount.rear());
            if (!(frame.level().getBlockEntity(backing) instanceof ChainGunMagazine magazine)) continue;
            var design = magazine.design();
            if (design == null) continue;
            var totals = groups.computeIfAbsent(design, ignored -> new Counts());
            totals.count++;
            if (AirTdm.supplied(pilot, frame.id())) {
                totals.loaded += magazine.capacity();
                loaded += magazine.capacity();
                continue;
            }
            totals.loaded += magazine.rounds();
            loaded += magazine.rounds();
            var chest = ammoChest(frame, mount, backing);
            if (chest != null && totals.feeds.add(chest)) {
                var inventory = seen.computeIfAbsent(chest, ignored -> new HashMap<>());
                var rounds = inventory.get(design.ammoKey());
                if (rounds == null) {
                    rounds = countRounds(chest, magazine);
                    inventory.put(design.ammoKey(), rounds);
                    reserve += rounds;
                }
                totals.reserve += rounds;
            }
        }
        var slots = new ArrayList<FlightPackets.Group>(groups.size());
        groups.forEach((d, c) -> slots.add(new FlightPackets.Group(d, c.count, c.loaded, c.reserve)));
        var status = new FlightPackets.WeaponStatus(seat, loaded, reserve, List.copyOf(slots));
        if (!status.equals(lastStatus) || frame.level().getGameTime() % 40 == 0) {
            PacketDistributor.sendToPlayer(pilot, status);
            lastStatus = status;
        }
    }

    private static ChestBlockEntity ammoChest(LunarForceController.Frame frame, Mount mount, BlockPos rear) {
        var feed = mount.facing().getCounterClockWise();
        // The visible feed port is beside the rear. Accept only stored cargo on this hull.
        if (!frame.blocks().containsKey(mount.rear().relative(feed))) return null;
        return frame.level().getBlockEntity(rear.relative(feed)) instanceof ChestBlockEntity chest ? chest : null;
    }

    private static AmmunitionDesign.Kind takeRound(ChestBlockEntity chest, ChainGunMagazine magazine) {
        if (chest == null) return null;
        for (int i = 0; i < chest.getContainerSize(); i++) {
            if (!magazine.accepts(chest.getItem(i))) continue;
            var taken = chest.removeItem(i, 1);
            if (!taken.isEmpty()) return AmmunitionDesign.kindOf(AmmunitionDesign.fromRounds(taken));
        }
        return null;
    }

    private static int countRounds(ChestBlockEntity chest, ChainGunMagazine magazine) {
        int total = 0;
        for (int i = 0; i < chest.getContainerSize(); i++) {
            var stack = chest.getItem(i);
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
