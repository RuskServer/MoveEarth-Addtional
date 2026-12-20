package com.ruskserver.moveearth_addtional.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ruskserver.moveearth_addtional.client.inventory.BulkItemCards;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.inventory.BulkInventory;
import java.util.Arrays;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class BulkHotbarHudMixin {
    @Shadow private Player getCameraPlayer() { throw new AssertionError(); }

    @Unique private static final ResourceLocation MOVEEARTH_SELECTION = ResourceLocation.withDefaultNamespace("hud/hotbar_selection");
    @Unique private final BulkInventory.HotbarCannon[] moveearth$hotbar = new BulkInventory.HotbarCannon[Inventory.getSelectionSize()];
    @Unique private int moveearth$selected;

    @Inject(method = "renderItemHotbar", at = @At("HEAD"))
    private void moveearth$readHotbarLayout(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        Arrays.fill(moveearth$hotbar, null);
        var player = getCameraPlayer();
        if (player == null) return;
        var inventory = player.getInventory();
        moveearth$selected = inventory.selected;
        for (var span : BulkInventory.hotbarCannons(inventory))
            Arrays.fill(moveearth$hotbar, span.anchor(), span.anchor() + span.width(), span);
    }

    @WrapOperation(method = "renderItemHotbar", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"))
    private void moveearth$useSingleGroupSelection(GuiGraphics graphics, ResourceLocation sprite, int x, int y,
                                                   int width, int height, Operation<Void> original) {
        if (MOVEEARTH_SELECTION.equals(sprite) && Inventory.isHotbarSlot(moveearth$selected)
                && moveearth$hotbar[moveearth$selected] != null) return;
        original.call(graphics, sprite, x, y, width, height);
    }

    @WrapOperation(method = "renderItemHotbar", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Gui;renderSlot(Lnet/minecraft/client/gui/GuiGraphics;IILnet/minecraft/client/DeltaTracker;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;I)V"))
    private void moveearth$drawCannonAcrossHotbar(Gui self, GuiGraphics graphics, int x, int y, DeltaTracker delta,
                                                Player player, ItemStack stack, int seed, Operation<Void> original) {
        int index = seed - 1;
        var cannon = Inventory.isHotbarSlot(index) ? moveearth$hotbar[index] : null;
        if (cannon == null) {
            original.call(self, graphics, x, y, delta, player, stack, seed);
        } else if (index == cannon.anchor()) {
            var area = new Rect(x, y, 16 + (cannon.width() - 1) * 20, 16);
            BulkItemCards.renderHotbarCannon(graphics, area, stack, cannon.covers(moveearth$selected));
        }
    }
}
