package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.jobs.SkillEffects;
import com.ruskserver.lunar.api.LunarBlockPlacedEvent;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.industry.api.MachineActivity.*;
import com.ruskserver.moveearth_addtional.industry.api.MachineActivityEvent;
import com.ruskserver.moveearth_addtional.industry.api.MachineActivityEvent.Phase;
import com.ruskserver.moveearth_addtional.s2.combat.RealPlayers;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;

/** Implementation shared by machine controllers and their input paths. */
@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class MachineTracking {
    public interface Tracked {}

    private static final String PLACER = "moveearth_machine_placer";
    private static final String INPUT = "moveearth_machine_input";
    private static final String ACTIVE = "moveearth_machine_active";
    private static final String FINISHED = "moveearth_machine_finished";

    private MachineTracking() {}

    @SubscribeEvent
    public static void onLunarPlacement(LunarBlockPlacedEvent event) {
        placed(event.level().getBlockEntity(event.backingPos()), event.player());
    }

    public static void placed(BlockEntity machine, Entity placer) {
        var player = RealPlayers.real(placer);
        recordPlacement(machine, player == null ? null : player.getUUID());
    }

    public static void recordPlacement(BlockEntity machine, UUID playerId) {
        if (!(machine instanceof Tracked) || !(machine.getLevel() instanceof ServerLevel)) return;
        var data = machine.getPersistentData();
        data.remove(PLACER);
        if (playerId != null) data.putUUID(PLACER, playerId);
        machine.setChanged();
        publish(machine, Phase.PLACED);
    }

    public static void playerInput(BlockEntity machine, ServerPlayer player) {
        if (RealPlayers.real(player) == null) {
            automatedInput(machine);
            return;
        }
        input(machine, Source.PLAYER, player.getUUID());
    }

    public static void automatedInput(BlockEntity machine) {
        input(machine, Source.AUTOMATION, null);
    }

    private static void input(BlockEntity machine, Source source, UUID player) {
        if (!(machine.getLevel() instanceof ServerLevel)) return;
        var input = new CompoundTag();
        input.putString("Source", source.name());
        if (player != null) input.putUUID("Player", player);
        var data = machine.getPersistentData();
        if (input.equals(data.get(INPUT))) return;
        data.put(INPUT, input);
        machine.setChanged();
    }

    public static void processing(BlockEntity machine, String recipe, boolean useInput, boolean resumedLegacyRun) {
        if (!(machine.getLevel() instanceof ServerLevel level)) return;
        var data = machine.getPersistentData();
        if (data.contains(ACTIVE, Tag.TAG_COMPOUND)) return;
        var operation = new CompoundTag();
        var actor = new CompoundTag();
        actor.putString("Source", (useInput ? Source.UNKNOWN : Source.AUTOMATION).name());
        if (useInput && !resumedLegacyRun && data.contains(INPUT, Tag.TAG_COMPOUND))
            actor = data.getCompound(INPUT).copy();
        if(useInput && !resumedLegacyRun) data.remove(INPUT);
        SkillEffects.begin(level,machine,actor.hasUUID("Player")?actor.getUUID("Player"):null,operation);
        operation.put("Actor", actor);
        operation.putString("Recipe", recipe);
        operation.putLong("Start", level.getGameTime());
        data.put(ACTIVE, operation);
        machine.setChanged();
        if(!resumedLegacyRun)WorkshopAudio.transition(machine,"engage");
        publish(machine, Phase.STARTED);
    }

    static double effect(BlockEntity machine,int branch) {
        return machine.getPersistentData().getCompound(ACTIVE).getDouble("Skill"+branch);
    }

    // Advance nominal work units. Cumulative rounding conserves total steam across speed changes.
    static int advance(BlockEntity machine,int branch,int progress,int duration) {
        if(branch<0) return 1;
        var op=machine.getPersistentData().getCompound(ACTIVE);
        double speed=op.getDouble("Skill"+branch);
        if(speed<=0) return 1;
        double carry=op.getDouble("Carry")+speed;
        int extra=carry>=100 && progress+1<duration?1:0;
        op.putDouble("Carry",carry-100*extra);
        return 1+extra;
    }

    static int discounted(int units,double percent) {
        return (int)Math.round(units*(1-percent/100));
    }

    public static void finish(BlockEntity machine, Result result) {
        if (!(machine.getLevel() instanceof ServerLevel)) return;
        var data = machine.getPersistentData();
        if (!data.contains(ACTIVE, Tag.TAG_COMPOUND)) return;
        var operation = data.getCompound(ACTIVE);
        data.remove(ACTIVE);
        operation.putString("Result", result.name());
        data.put(FINISHED, operation);
        machine.setChanged();
        WorkshopAudio.transition(machine,switch(result){
            case CANCELLED -> "vent";
            case FAILED -> "jam";
            case COMPLETED -> machine instanceof SteamTurbineEntity?"vent":"release";
        });
        publish(machine, Phase.valueOf(result.name()));
        if(result==Result.COMPLETED) SkillEffects.completed((ServerLevel)machine.getLevel(),operation);
    }

    static boolean samePlacer(BlockEntity a,BlockEntity b){
        var first=uuid(a.getPersistentData(),PLACER);
        return first.isPresent() && first.equals(uuid(b.getPersistentData(),PLACER));
    }

    public static Snapshot snapshot(BlockEntity machine) {
        var data = machine.getPersistentData();
        var lastFinished = compound(data, FINISHED)
                .flatMap(tag -> readResult(tag.getString("Result"))
                        .map(result -> new Finished(operation(tag), result)));
        return new Snapshot(uuid(data, PLACER),
                compound(data, INPUT).map(MachineTracking::actor),
                compound(data, ACTIVE).map(MachineTracking::operation), lastFinished);
    }

    private static void publish(BlockEntity machine, Phase phase) {
        NeoForge.EVENT_BUS.post(new MachineActivityEvent((ServerLevel) machine.getLevel(), machine.getBlockPos(),
                BuiltInRegistries.BLOCK.getKey(machine.getBlockState().getBlock()), phase, snapshot(machine)));
    }

    private static Optional<CompoundTag> compound(CompoundTag parent, String key) {
        return parent.contains(key, Tag.TAG_COMPOUND) ? Optional.of(parent.getCompound(key)) : Optional.empty();
    }

    private static Optional<UUID> uuid(CompoundTag tag, String key) {
        return tag.hasUUID(key) ? Optional.of(tag.getUUID(key)) : Optional.empty();
    }

    private static Optional<Result> readResult(String key) {
        return switch (key) {
            case "COMPLETED" -> Optional.of(Result.COMPLETED);
            case "FAILED" -> Optional.of(Result.FAILED);
            case "CANCELLED" -> Optional.of(Result.CANCELLED);
            default -> Optional.empty();
        };
    }

    private static Actor actor(CompoundTag tag) {
        return switch (tag.getString("Source")) {
            case "PLAYER" -> uuid(tag, "Player")
                    .map(id -> new Actor(Source.PLAYER, Optional.of(id)))
                    .orElseGet(() -> new Actor(Source.UNKNOWN, Optional.empty()));
            case "AUTOMATION" -> new Actor(Source.AUTOMATION, Optional.empty());
            default -> new Actor(Source.UNKNOWN, Optional.empty());
        };
    }

    private static Operation operation(CompoundTag tag) {
        return new Operation(tag.getString("Recipe"), actor(tag.getCompound("Actor")), tag.getLong("Start"));
    }
}
