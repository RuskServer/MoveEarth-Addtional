package com.ruskserver.moveearth_addtional.mixin.client;

import com.ruskserver.moveearth_addtional.client.inventory.BulkItemCards;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
abstract class BulkInventoryScreenMixin extends Screen {
    @Shadow @Final protected AbstractContainerMenu menu;
    @Shadow protected abstract boolean isHovering(int x, int y, int w, int h, double mouseX, double mouseY);

    @Unique private final BulkItemCards moveearth$cards = new BulkItemCards();

    protected BulkInventoryScreenMixin(Component title) { super(title); }

    @Inject(method = "render", at = @At("HEAD"))
    private void moveearth$layoutForRender(GuiGraphics graphics, int mouseX, int mouseY, float partial, CallbackInfo ci) {
        moveearth$cards.update(menu.slots);
    }

    @Inject(method = "findSlot", at = @At("HEAD"))
    private void moveearth$layoutForClick(double mouseX, double mouseY, CallbackInfoReturnable<Slot> cir) {
        moveearth$cards.update(menu.slots);
    }

    @Inject(method = "isHovering(Lnet/minecraft/world/inventory/Slot;DD)Z", at = @At("HEAD"), cancellable = true)
    private void moveearth$hoverWholeItem(Slot slot, double mouseX, double mouseY, CallbackInfoReturnable<Boolean> cir) {
        var card = moveearth$cards.at(slot);
        if (card == null) return;
        var area = card.area();
        cir.setReturnValue(slot == card.anchor() && isHovering(area.x(), area.y(), area.width(), area.height(), mouseX, mouseY));
    }

    @Inject(method = "renderSlotContents", at = @At("HEAD"), cancellable = true)
    private void moveearth$renderWholeItem(GuiGraphics graphics, ItemStack stack, Slot slot, String countText, CallbackInfo ci) {
        var card = moveearth$cards.at(slot);
        if (card == null) return;
        if (slot == card.anchor() && !stack.isEmpty() && ItemStack.isSameItemSameComponents(slot.getItem(), stack))
            BulkItemCards.render(graphics, font, card.area(), stack, countText);
        ci.cancel();
    }

    @Inject(method = "renderSlotHighlight(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/inventory/Slot;IIF)V",
            at = @At("HEAD"), cancellable = true)
    private void moveearth$highlightWholeItem(GuiGraphics graphics, Slot slot, int mouseX, int mouseY, float partial, CallbackInfo ci) {
        var card = moveearth$cards.at(slot);
        if (card == null) return;
        if (slot.isHighlightable()) BulkItemCards.highlight(graphics, card);
        ci.cancel();
    }
}
