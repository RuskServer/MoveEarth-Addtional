package com.ruskserver.moveearth_addtional.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ruskserver.moveearth_addtional.client.shipyard.ShipyardClient;
import com.ruskserver.moveearth_addtional.item.ModCreativeModeTabs;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardPalette;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Keep vanilla search, dragging and number-key/hotbar controls; limit the design catalog. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class ShipyardCreativeScreenMixin extends AbstractContainerScreen<CreativeModeInventoryScreen.ItemPickerMenu> {
    @Shadow private static CreativeModeTab selectedTab;
    @Shadow private float scrollOffs;

    protected ShipyardCreativeScreenMixin(CreativeModeInventoryScreen.ItemPickerMenu menu,Inventory inventory,Component title){
        super(menu,inventory,title);
    }

    @Inject(method="init",at=@At("HEAD"))
    private void moveearth$designTab(CallbackInfo ci){
        boolean design=ShipyardClient.inDesign();
        boolean shipyard=ModCreativeModeTabs.shipyardTabs().contains(selectedTab);
        if(design && selectedTab.getType()==CreativeModeTab.Type.CATEGORY && !shipyard)
            selectedTab=ModCreativeModeTabs.defaultShipyardTab();
        else if(!design && shipyard)selectedTab=net.minecraft.world.item.CreativeModeTabs.getDefaultTab();
    }

    @ModifyExpressionValue(method="init",at=@At(value="INVOKE",
            target="Lnet/neoforged/neoforge/common/CreativeModeTabRegistry;getSortedCreativeModeTabs()Ljava/util/List;",remap=false))
    private List<CreativeModeTab> moveearth$designPages(List<CreativeModeTab> original){
        var shipyard=ModCreativeModeTabs.shipyardTabs();
        return ShipyardClient.inDesign()?shipyard:original.stream().filter(tab->!shipyard.contains(tab)).toList();
    }

    @Inject(method={"selectTab","refreshSearchResults","refreshCurrentTabContents"},at=@At("TAIL"))
    private void moveearth$filterDesignItems(CallbackInfo ci){
        if(!ShipyardClient.inDesign()||selectedTab.getType()==CreativeModeTab.Type.INVENTORY)return;
        String namespace=ModCreativeModeTabs.shipyardNamespace(selectedTab);
        menu.items.removeIf(stack->!ShipyardPalette.allowedStack(stack,namespace));
        scrollOffs=0;menu.scrollTo(0);
    }
}
