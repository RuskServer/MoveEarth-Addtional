package com.ruskserver.moveearth_addtional.client.shipyard;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.shipyard.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.UUID;

@EventBusSubscriber(modid=Moveearth_addtional.MODID,value=Dist.CLIENT)
public final class ShipyardClient {
    public static final KeyMapping MENU=new KeyMapping("key.moveearth_addtional.shipyard",org.lwjgl.glfw.GLFW.GLFW_KEY_B,"key.categories.moveearth_addtional");
    private static CompoundTag state=new CompoundTag();
    private static ShipyardPaletteSettings palette=ShipyardPaletteSettings.DEFAULT;
    private ShipyardClient() { }
    public static boolean inDesign(){var mc=Minecraft.getInstance();return mc.level!=null&&mc.level.dimension().equals(ShipyardService.DESIGN);}
    public static void state(CompoundTag tag){
        state=tag==null?new CompoundTag():tag;
        if (state.getBoolean("Editing")) updatePalette(ShipyardPaletteCodec.decode(state.getCompound("Palette")));
        var mc=Minecraft.getInstance();
        ShipyardBoundsRenderer.update(state);
        if(state.getBoolean("Open"))mc.setScreen(new ShipyardScreen(state));
        else if(mc.screen instanceof ShipyardScreen)mc.setScreen(null);
    }
    public static ShipyardPaletteSettings palette() { return palette; }
    public static void updatePalette(ShipyardPaletteSettings settings) {
        if (!palette.equals(settings)) palette=settings;
    }
    public static void request(ShipyardPackets.Action action,UUID design,String text,long quote){
        PacketDistributor.sendToServer(new ShipyardPackets.Request(BlockPos.of(state.getLong("Bench")),action,design,text,quote));
    }
    public static void request(ShipyardPackets.Action action){request(action,new UUID(0,0),"",0);}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();while(MENU.consumeClick())if(mc.level!=null&&mc.level.dimension().equals(ShipyardService.DESIGN))request(ShipyardPackets.Action.REFRESH);
    }
    @SubscribeEvent public static void input(InputEvent.InteractionKeyMappingTriggered e){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||!mc.level.dimension().equals(ShipyardService.DESIGN))return;
        if(!e.isAttack()&&!e.isUseItem())return; // Preserve vanilla middle-click block picking.
        e.setCanceled(true);e.setSwingHand(true);
        if(mc.screen==null&&e.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND){
            if(e.isAttack())request(ShipyardPackets.Action.BREAK);else if(e.isUseItem())request(ShipyardPackets.Action.PLACE);
        }
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||!mc.level.dimension().equals(ShipyardService.DESIGN))return;
        var hint=ShipyardService.text("editor_hint",mc.options.keyInventory.getTranslatedKeyMessage(),MENU.getTranslatedKeyMessage());
        int available=Math.max(1,mc.getWindow().getGuiScaledWidth()-16);
        com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.drawWrapped(e.getGuiGraphics(),mc.font,hint,8,8,available,0xFFFFFFFF);
        int requirementY=11+mc.font.split(hint,available).size()*mc.font.lineHeight;
        com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.drawWrapped(e.getGuiGraphics(),mc.font,
                ShipyardService.text("core_requirement"),8,requirementY,available,
                com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.GOLD);
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){
        state=new CompoundTag();
        palette=ShipyardPaletteSettings.DEFAULT;
    }
    @EventBusSubscriber(modid=Moveearth_addtional.MODID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
    public static final class Keys {
        @SubscribeEvent public static void keys(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent e){e.register(MENU);}
    }
}
