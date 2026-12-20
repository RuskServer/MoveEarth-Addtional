package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ruskserver.lunar.api.LunarClient;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.flight.FlightVisualPackets.Wings;
import com.ruskserver.moveearth_addtional.flight.WingBlock;
import com.ruskserver.moveearth_addtional.flight.WingForces;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Quaternionf;

import java.util.LinkedHashMap;
import java.util.Map;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WingRenderer {
    private static final LinkedHashMap<BlockPos, Motion> motions = new LinkedHashMap<>();
    private record Motion(Wings packet, Vec3 previous, long start) {
        Vec3 demand(long now) {
            long age = now - start;
            if (age >= 550) return Vec3.ZERO;
            if (age > 350) return packet.demand().scale((550 - age) / 200.0);
            return previous.lerp(packet.demand(), Math.clamp(age / 200.0, 0, 1));
        }
    }

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            LunarClient.registerBlockTransform(ModBlocks.SHIP_AILERON.get(), WingRenderer::rotate);
            LunarClient.registerBlockTransform(ModBlocks.SHIP_STEAM_AILERON.get(), WingRenderer::rotate);
        });
    }

    public static void update(Wings data) {
        var level = Minecraft.getInstance().level;
        if (level == null || !level.dimension().location().equals(data.dimension())) return;
        long now = Util.getMillis();
        Motion old = motions.remove(data.anchor());
        Vec3 from = old != null && old.packet.generation() == data.generation()
                && old.packet.dimension().equals(data.dimension()) ? old.demand(now) : Vec3.ZERO;
        motions.put(data.anchor(), new Motion(data, from, now));
        while (motions.size() > 512) motions.pollFirstEntry();
    }

    private static void rotate(PoseStack stack, BlockPos origin, int generation, BlockPos cell,
                               BlockState state, Map<BlockPos, BlockState> layout) {
        Motion motion = motions.get(origin);
        if (motion == null || generation != motion.packet.generation()
                || !motion.packet.dimension().equals(Minecraft.getInstance().level.dimension().location())) return;
        Vec3 demand = motion.demand(Util.getMillis());
        if (demand.lengthSqr() == 0 || !WingBlock.exposed(state, cell, layout)) return;
        Vec3 forward = Vec3.atLowerCornerOf(WingBlock.forward(state).getNormal());
        Vec3 normal = Vec3.atLowerCornerOf(WingBlock.normal(state).getNormal());
        double input = WingForces.command(Vec3.atCenterOf(cell).subtract(motion.packet.center()), normal, demand);
        Vec3 axis = forward.cross(normal);
        Vec3 pivot = new Vec3(.5,.5,.5).add(forward.scale(.5));
        stack.translate(pivot.x, pivot.y, pivot.z);
        stack.mulPose(new Quaternionf().rotationAxis((float)Math.toRadians(-WingForces.MAX_ANGLE * input),
                (float)axis.x, (float)axis.y, (float)axis.z));
        stack.translate(-pivot.x, -pivot.y, -pivot.z);
    }
}
