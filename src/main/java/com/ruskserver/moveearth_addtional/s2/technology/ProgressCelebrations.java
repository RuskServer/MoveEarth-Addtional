package com.ruskserver.moveearth_addtional.s2.technology;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Vanilla presentation packets only. No rocket is added to the server's damage or tracking systems. */
@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class ProgressCelebrations {
    private ProgressCelebrations() {}

    enum Kind { TECH, LEVEL, MAJOR, SP, MAX, STEAM, ELECTRIC }
    record Notice(Kind kind, Component title, Component detail) {}
    record Pending(int due, Notice notice) {}
    private record Rocket(ServerPlayer viewer, FireworkRocketEntity entity, int due) {}
    private static final Map<ServerPlayer, Pending> pending = new HashMap<>();
    private static final List<Rocket> rockets = new ArrayList<>();
    private static final Map<ServerPlayer, Integer> lastBanner = new HashMap<>();
    /** Ordinary progress may take the banner only once this many ticks after the previous one. */
    static final int BANNER_GAP = 20;

    static Pending merge(Pending current, Notice next, int now) {
        if (current == null) return new Pending(now + 5, next);
        return current.notice.kind.ordinal() > next.kind.ordinal() ? current : new Pending(current.due, next);
    }

    private static void queue(ServerPlayer player, Notice notice) {
        pending.compute(player, (p, old) -> merge(old, notice, p.server.getTickCount()));
    }

    public static void job(ServerPlayer player, String name, int before, int after, int sp, boolean max) {
        var detail = Component.literal("Lv. " + before + " → " + after).withStyle(ChatFormatting.WHITE);
        if (sp > 0) detail.append(Component.literal("   +" + sp + " SP").withStyle(ChatFormatting.GOLD));
        if (max) detail.append(Component.literal("   MAX").withStyle(ChatFormatting.YELLOW));
        queue(player, new Notice(max ? Kind.MAX : sp > 0 ? Kind.SP : Kind.LEVEL,
                Component.literal(name).withStyle(ChatFormatting.GREEN), detail));
    }

    static void technology(ServerPlayer player, TechnologyCatalog.Quest quest, boolean major) {
        // The action bar fades, so the achievement also stays in the chat log like mcMMO's level ups.
        player.sendSystemMessage(MoveEarthMessage.success(
                Component.translatable("moveearth.progress.quest_complete", quest.title())));
        queue(player, new Notice(major ? Kind.MAJOR : Kind.TECH,
                Component.translatableWithFallback("moveearth.progress.technology", "技術達成")
                        .withStyle(ChatFormatting.AQUA), quest.title()));
    }

    static void age(ServerPlayer player, TechnologyCatalog.Age age) {
        boolean steam = age == TechnologyCatalog.Age.STEAM;
        queue(player, new Notice(steam ? Kind.STEAM : Kind.ELECTRIC,
                age.title().copy().withStyle(steam ? ChatFormatting.GOLD : ChatFormatting.AQUA, ChatFormatting.BOLD),
                Component.translatableWithFallback("moveearth.progress.age", "新時代に突入！")));
    }

    private static boolean live(ServerPlayer player) {
        return player.isAlive() && !player.isRemoved() && player.server.getPlayerList().getPlayer(player.getUUID()) == player;
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();
        pending.entrySet().removeIf(entry -> {
            if (now < entry.getValue().due) return false;
            if (live(entry.getKey())) show(entry.getKey(), entry.getValue().notice, now);
            return true;
        });
        rockets.removeIf(r -> {
            if (r.viewer.isRemoved() || r.viewer.level() != r.entity.level()) return true;
            if (now < r.due) return false;
            if (live(r.viewer)) r.viewer.connection.send(new ClientboundEntityEventPacket(r.entity, (byte)17));
            r.viewer.connection.send(new ClientboundRemoveEntitiesPacket(r.entity.getId()));
            return true;
        });
        lastBanner.entrySet().removeIf(entry -> entry.getKey().isRemoved());
    }

    @SubscribeEvent
    static void stop(ServerStoppedEvent event) {
        pending.clear();
        rockets.clear();
        lastBanner.clear();
    }

    /**
     * Milestones always take the banner. Ordinary progress (a job level, a quest) takes it only when
     * the player is not busy and no banner was shown recently, so a burst of levels cannot spam titles.
     */
    static boolean banner(Kind kind, boolean compact, int ticksSinceLastBanner) {
        if (compact) return false;
        if (kind == Kind.TECH || kind == Kind.LEVEL) return ticksSinceLastBanner >= BANNER_GAP;
        return true;
    }

    static int rocketCount(Kind kind, boolean compact) {
        if (compact) return 0;
        return switch (kind) {
            case TECH, LEVEL, MAJOR -> 0;
            case SP -> 1;
            case MAX -> 2;
            case STEAM, ELECTRIC -> 3;
        };
    }

    private static void show(ServerPlayer player, Notice n, int now) {
        boolean age = n.kind == Kind.STEAM || n.kind == Kind.ELECTRIC;
        boolean big = age || n.kind == Kind.MAX;
        boolean compact = player.isPassenger() || player.isUsingItem() || player.isFallFlying()
                || player.getLastHurtByMob() != null;
        if (banner(n.kind, compact, now - lastBanner.getOrDefault(player, -BANNER_GAP))) {
            lastBanner.put(player, now);
            player.connection.send(new ClientboundSetTitlesAnimationPacket(4, big ? 48 : 22, 10));
            player.connection.send(new ClientboundSetSubtitleTextPacket(n.detail));
            player.connection.send(new ClientboundSetTitleTextPacket(n.title));
        } else {
            player.displayClientMessage(n.title.copy().append("  ").append(n.detail), true);
        }
        var sound = switch (n.kind) {
            case TECH -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case MAJOR -> SoundEvents.ANVIL_USE;
            case LEVEL, SP -> SoundEvents.PLAYER_LEVELUP;
            default -> SoundEvents.UI_TOAST_CHALLENGE_COMPLETE;
        };
        player.playNotifySound(sound, SoundSource.PLAYERS, compact ? .3f : .75f, n.kind == Kind.LEVEL ? 1.25f : 1f);
        if (!compact) {
            // A bright second layer plus a personal burst: the AuraSkills-style part of the feedback.
            if (n.kind == Kind.LEVEL) {
                player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, .35f, 1.6f);
            } else if (n.kind == Kind.TECH) {
                player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, .45f, 1.1f);
            }
            burst(player, n.kind);
        }
        int count = rocketCount(n.kind, compact);
        if (count == 0) return;
        var front = Vec3.directionFromRotation(0, player.getYRot());
        var side = new Vec3(front.z,0,-front.x);
        var center = player.getEyePosition().add(front.scale(big ? 6 : 4));
        for (int i = 0; i < count; i++) {
            double offset = age ? (i-1)*2.6 : big ? (i*2-1)*1.7 : 0;
            launch(player, center.add(side.scale(offset)).add(0,-.8,0), n.kind, now, i);
        }
    }

    /** Personal particle burst, sent only to the celebrating player so crowds are not spammed. */
    private static void burst(ServerPlayer player, Kind kind) {
        var level = player.serverLevel();
        double x = player.getX(), y = player.getY(), z = player.getZ();
        switch (kind) {
            case LEVEL -> {
                level.sendParticles(player, ParticleTypes.END_ROD, true, x, y + .1, z, 18, .45, .2, .45, .02);
                level.sendParticles(player, ParticleTypes.HAPPY_VILLAGER, true, x, y + 1.0, z, 10, .35, .3, .35, .02);
            }
            case TECH -> {
                level.sendParticles(player, ParticleTypes.HAPPY_VILLAGER, true, x, y + .2, z, 16, .5, .35, .5, .02);
                level.sendParticles(player, ParticleTypes.END_ROD, true, x, y + 1.2, z, 8, .3, .4, .3, .015);
            }
            case MAJOR -> {
                level.sendParticles(player, ParticleTypes.END_ROD, true, x, y + .1, z, 24, .6, .4, .6, .03);
                level.sendParticles(player, ParticleTypes.HAPPY_VILLAGER, true, x, y + 1.0, z, 12, .4, .3, .4, .02);
            }
            default -> { }
        }
    }

    private static void launch(ServerPlayer player, Vec3 pos, Kind kind, int now, int index) {
        // Shorten the approach in cramped workshops so the rocket stays on the viewer's side of a wall.
        Vec3 eye = player.getEyePosition();
        var hit = player.serverLevel().clip(new ClipContext(eye, pos, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        if (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            pos = eye.lerp(hit.getLocation(), .75);
            if (index > 0 && pos.distanceToSqr(eye) < 4) return;
        }
        boolean large = kind == Kind.MAX || kind == Kind.STEAM || kind == Kind.ELECTRIC;
        var colors = kind == Kind.ELECTRIC ? IntList.of(0x36D4FF,0xE7FCFF,0x537BFF)
                : IntList.of(0xFFB121,0xFFF1A8,0xFF7721);
        var shape = !large ? FireworkExplosion.Shape.SMALL_BALL
                : index == 1 ? FireworkExplosion.Shape.LARGE_BALL : FireworkExplosion.Shape.STAR;
        var explosion = new FireworkExplosion(shape, colors, IntList.of(0xFFFFFF), true, large);
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
        stack.set(DataComponents.FIREWORKS, new Fireworks(1,List.of(explosion)));
        var rocket = new FireworkRocketEntity(player.serverLevel(),pos.x,pos.y,pos.z,stack);
        rocket.setDeltaMovement(0,.05,0);
        player.connection.send(new ClientboundAddEntityPacket(rocket.getId(),rocket.getUUID(),pos.x,pos.y,pos.z,
                0,0,rocket.getType(),0,rocket.getDeltaMovement(),0));
        player.connection.send(new ClientboundSetEntityDataPacket(rocket.getId(),
                Objects.requireNonNull(rocket.getEntityData().getNonDefaultValues())));
        if (index == 0) player.playNotifySound(SoundEvents.FIREWORK_ROCKET_LAUNCH,SoundSource.AMBIENT,.55f,1.1f);
        rockets.add(new Rocket(player,rocket,now + (large ? 9 + index*3 : 7)));
    }
}
