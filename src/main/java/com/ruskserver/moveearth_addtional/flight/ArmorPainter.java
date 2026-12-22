package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ArmorShapes;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import com.ruskserver.moveearth_addtional.industry.MachineAccess;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.*;

public final class ArmorPainter extends Item {
    public ArmorPainter() { super(new Properties().stacksTo(1)); }

    public record Settings(InteractionHand hand, int paint, int width) implements CustomPacketPayload {
        static final Type<Settings> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"armor_paint"));
        static final StreamCodec<FriendlyByteBuf, Settings> CODEC = StreamCodec.of(
                (b,s) -> { b.writeEnum(s.hand); b.writeByte(s.paint); b.writeByte(s.width); },
                b -> new Settings(b.readEnum(InteractionHand.class), b.readUnsignedByte(), b.readUnsignedByte()));
        @Override public Type<Settings> type() { return TYPE; }
        public static Settings read(Player player, InteractionHand hand) {
            var tag = player.getItemInHand(hand).getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            return new Settings(hand, Math.clamp(tag.getInt("Finish"),1,15), tag.contains("Width") ? Math.clamp(tag.getInt("Width"),1,5) : 1+2*Math.clamp(tag.getInt("Radius"),0,2));
        }
    }

    public record Scroll(boolean larger) implements CustomPacketPayload {
        static final Type<Scroll> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"armor_scroll"));
        static final StreamCodec<FriendlyByteBuf, Scroll> CODEC = StreamCodec.of(
                (b,s) -> b.writeBoolean(s.larger), b -> new Scroll(b.readBoolean()));
        @Override public Type<Scroll> type() { return TYPE; }
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Scroll.TYPE,Scroll.CODEC,(scroll,ctx) -> ctx.enqueueWork(() -> {
            var p = ctx.player();
            var tool = p.getMainHandItem();
            if (!(tool.getItem() instanceof ArmorPainter)) return;
            int old = Settings.read(p,InteractionHand.MAIN_HAND).width;
            int width = Math.clamp(old + (scroll.larger ? 1 : -1),1,5);
            if (width == old) return;
            CustomData.update(DataComponents.CUSTOM_DATA,tool,tag -> tag.putInt("Width",width));
            p.displayClientMessage(MoveEarthMessage.info(Component.translatable(
                    "paint.moveearth_addtional.size",width,width)),true);
        }));
        registrar.playToServer(Settings.TYPE, Settings.CODEC, (s,ctx) -> ctx.enqueueWork(() -> {
            var tool = ctx.player().getItemInHand(s.hand);
            if (!(tool.getItem() instanceof ArmorPainter) || s.paint < 1 || s.paint > 15 || s.width < 1 || s.width > 5) return;
            CustomData.update(DataComponents.CUSTOM_DATA,tool,tag -> {
                tag.putInt("Finish",s.paint);
                tag.putInt("Width",s.width);
            });
        }));
    }

    @Override public InteractionResultHolder<ItemStack> use(Level w, Player p, InteractionHand hand) {
        if (!p.isShiftKeyDown()) return InteractionResultHolder.pass(p.getItemInHand(hand));
        if (w.isClientSide) com.ruskserver.moveearth_addtional.client.flight.ArmorPaintScreen.open(Settings.read(p,hand));
        return InteractionResultHolder.sidedSuccess(p.getItemInHand(hand),w.isClientSide);
    }

    @Override public InteractionResult useOn(UseOnContext ctx) {
        var pos = ctx.getClickedPos();
        var player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (player.isShiftKeyDown()) return use(ctx.getLevel(),player,ctx.getHand()).getResult();
        if (!ctx.getLevel().getBlockState(pos).hasProperty(ArmorShapes.PAINT)) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        var w = p.serverLevel();
        if (!p.mayBuild() || p.isSpectator() || ShipyardService.inDesign(p) || AirTdm.arena(w)) return InteractionResult.FAIL;
        var s = Settings.read(p,ctx.getHand());
        var face = ctx.getClickedFace();
        var area = PaintArea.at(pos,face,ctx.getClickLocation(),s.width);
        var ship = LunarShips.shipAtBacking(w,pos).orElse(null);
        var queue = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        queue.add(pos);
        while (!queue.isEmpty()) {
            var q = queue.remove();
            if (!seen.add(q) || !w.hasChunkAt(q) || !Objects.equals(ship,LunarShips.shipAtBacking(w,q).orElse(null))) continue;
            var state = w.getBlockState(q);
            if (!state.hasProperty(ArmorShapes.PAINT)) continue;
            if (ship != null ? !FlightControl.allowed(p,q) :
                    !w.getWorldBorder().isWithinBounds(q) || !w.mayInteract(p,q) || !MachineAccess.permitted(p,q)) {
                if (q.equals(pos)) {
                    p.displayClientMessage(MoveEarthMessage.warning(Component.translatable("paint.moveearth_addtional.denied")),true);
                    return InteractionResult.FAIL;
                }
                continue;
            }
            var front = q.relative(face);
            if (!q.equals(pos) && (!w.hasChunkAt(front) || w.getBlockState(front).isFaceSturdy(w,front,face.getOpposite()))) continue;
            if (state.getValue(ArmorShapes.PAINT) != s.paint) w.setBlock(q,state.setValue(ArmorShapes.PAINT,s.paint),2);
            for (var d : Direction.values()) {
                if (d.getAxis() == face.getAxis()) continue;
                var next = q.relative(d);
                if (area.contains(next))
                    queue.add(next);
            }
        }
        var at = VehicleSpace.worldPosition(w,pos.getCenter());
        w.playSound(null,at.x,at.y,at.z,SoundEvents.WOOL_PLACE,SoundSource.BLOCKS,.7f,1);
        return InteractionResult.CONSUME;
    }
}
