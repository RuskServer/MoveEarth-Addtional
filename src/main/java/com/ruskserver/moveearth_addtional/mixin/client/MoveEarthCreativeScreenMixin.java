package com.ruskserver.moveearth_addtional.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ruskserver.moveearth_addtional.client.creative.CreativeSectionRows;
import com.ruskserver.moveearth_addtional.client.shipyard.ShipyardClient;
import com.ruskserver.moveearth_addtional.item.ModCreativeModeTabs;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardPalette;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardPaletteSettings;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.searchtree.FullTextSearchTree;
import net.minecraft.client.searchtree.IdSearchTree;
import net.minecraft.client.searchtree.SearchTree;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Adds MoveEarth section cards and applies the shipyard palette to the creative inventory. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class MoveEarthCreativeScreenMixin extends AbstractContainerScreen<CreativeModeInventoryScreen.ItemPickerMenu> {
    @Shadow private static CreativeModeTab selectedTab;
    @Shadow private EditBox searchBox;
    @Shadow private float scrollOffs;
    @Shadow private void selectTab(CreativeModeTab tab) { throw new AssertionError(); }
    @Shadow private void refreshCurrentTabContents(Collection<ItemStack> items) { throw new AssertionError(); }

    @Unique private CreativeSectionRows moveearth$sectionRows;
    @Unique private ShipyardPaletteSettings moveearth$displayedPalette;
    @Unique private ShipyardPaletteSettings moveearth$searchPalette;
    @Unique private Collection<ItemStack> moveearth$searchCatalog;
    @Unique private List<ItemStack> moveearth$missingParts = List.of();
    @Unique private SearchTree<ItemStack> moveearth$missingNames;
    @Unique private SearchTree<ItemStack> moveearth$missingTags;

    protected MoveEarthCreativeScreenMixin(CreativeModeInventoryScreen.ItemPickerMenu menu, Inventory inventory,
                                         Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "selectTab", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$ItemPickerMenu;scrollTo(F)V"))
    private void moveearth$prepareTab(CreativeModeTab tab, CallbackInfo callback) {
        if (ShipyardClient.inDesign()) {
            var palette = ShipyardClient.palette();
            moveearth$displayedPalette = palette;
            if (tab.getType() == CreativeModeTab.Type.HOTBAR) {
                // Each preset occupies exactly nine slots. Keep the vanilla locked hint items.
                menu.items.replaceAll(stack -> stack.has(DataComponents.CREATIVE_SLOT_LOCK)
                        || ShipyardPalette.allowedStack(stack, palette) ? stack : ItemStack.EMPTY);
            } else if (tab.getType() == CreativeModeTab.Type.CATEGORY && !tab.hasSearchBar()) {
                menu.items.removeIf(stack -> !ShipyardPalette.allowedStack(stack, palette));
            }
        }
        if (tab == ModCreativeModeTabs.MOVEEARTH_TAB.get()) {
            var items = moveearth$sectioned(menu.items);
            menu.items.clear();
            menu.items.addAll(items);
        } else {
            moveearth$sectionRows = null;
        }
    }

    @ModifyVariable(method = "refreshCurrentTabContents", at = @At("HEAD"), argsOnly = true)
    private Collection<ItemStack> moveearth$prepareRefreshedTab(Collection<ItemStack> items) {
        if (ShipyardClient.inDesign() && selectedTab.getType() == CreativeModeTab.Type.CATEGORY
                && !selectedTab.hasSearchBar()) {
            var palette = ShipyardClient.palette();
            items = items.stream().filter(stack -> ShipyardPalette.allowedStack(stack, palette)).toList();
        }
        return selectedTab == ModCreativeModeTabs.MOVEEARTH_TAB.get() ? moveearth$sectioned(items) : items;
    }

    @Unique
    private List<ItemStack> moveearth$sectioned(Collection<ItemStack> items) {
        moveearth$sectionRows = CreativeSectionRows.arrange(items);
        return moveearth$sectionRows.entries();
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void moveearth$renderSectionCards(GuiGraphics graphics, float partialTick,
                                              int mouseX, int mouseY, CallbackInfo callback) {
        if (moveearth$sectionRows == null) return;
        for (int row = 0; row < CreativeSectionRows.VISIBLE_ROWS; row++) {
            var section = moveearth$sectionRows.visibleHeading(row, scrollOffs);
            if (section != null) {
                CreativeSectionRows.draw(graphics, font, leftPos + CreativeSectionRows.FIRST_X - 1,
                        topPos + CreativeSectionRows.FIRST_Y - 1 + row * CreativeSectionRows.CELL, section);
            }
        }
    }

    @Override
    protected boolean isHovering(int x, int y, int width, int height, double mouseX, double mouseY) {
        return !moveearth$isSectionSlot(x, y) && super.isHovering(x, y, width, height, mouseX, mouseY);
    }

    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
    private void moveearth$rejectSectionClick(Slot slot, int slotId, int button, ClickType type, CallbackInfo callback) {
        // A cached hover can still refer to a header after scrolling without moving the mouse.
        if (slot != null && moveearth$isSectionSlot(slot.x, slot.y)) callback.cancel();
    }

    @Unique
    private boolean moveearth$isSectionSlot(int x, int y) {
        if (moveearth$sectionRows == null) return false;
        int column = x - CreativeSectionRows.FIRST_X;
        int offset = y - CreativeSectionRows.FIRST_Y;
        return column >= 0 && column < CreativeSectionRows.COLUMNS * CreativeSectionRows.CELL
                && column % CreativeSectionRows.CELL == 0
                && offset >= 0 && offset < CreativeSectionRows.VISIBLE_ROWS * CreativeSectionRows.CELL
                && offset % CreativeSectionRows.CELL == 0
                && moveearth$sectionRows.visibleHeading(offset / CreativeSectionRows.CELL, scrollOffs) != null;
    }

    @Inject(method = "refreshSearchResults", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$ItemPickerMenu;scrollTo(F)V"))
    private void moveearth$filterSearch(CallbackInfo callback) {
        if (!ShipyardClient.inDesign()) return;
        var palette = ShipyardClient.palette();
        menu.items.removeIf(stack -> !ShipyardPalette.allowedStack(stack, palette));
        if (selectedTab != CreativeModeTabs.searchTab()) return;

        // Parts missing from the normal creative search remain available through its same search box.
        var catalog = selectedTab.getDisplayItems();
        if (moveearth$searchPalette != palette || moveearth$searchCatalog != catalog) {
            moveearth$searchPalette = palette;
            moveearth$searchCatalog = catalog;
            var features = minecraft.getConnection().enabledFeatures();
            var published = catalog.stream().filter(stack -> ShipyardPalette.allowedStack(stack, palette))
                    .map(ItemStack::getItem).collect(Collectors.toSet());
            moveearth$missingParts = ShipyardPalette.catalog(palette).stream()
                    .filter(stack -> stack.isItemEnabled(features) && !published.contains(stack.getItem())).toList();
            moveearth$missingNames = new FullTextSearchTree<>(
                    stack -> Stream.of(stack.getHoverName().getString()),
                    stack -> Stream.of(BuiltInRegistries.ITEM.getKey(stack.getItem())), moveearth$missingParts);
            moveearth$missingTags = new IdSearchTree<>(
                    stack -> stack.getTags().map(TagKey::location), moveearth$missingParts);
        }
        String query = searchBox.getValue().toLowerCase(Locale.ROOT);
        var matches = query.isEmpty() ? moveearth$missingParts
                : query.startsWith("#") ? moveearth$missingTags.search(query.substring(1))
                : moveearth$missingNames.search(query);
        matches.stream().map(ItemStack::copy).forEach(menu.items::add);
    }

    @Inject(method = "containerTick", at = @At("TAIL"))
    private void moveearth$refreshChangedPalette(CallbackInfo callback) {
        if (!ShipyardClient.inDesign() || moveearth$displayedPalette == ShipyardClient.palette()) return;
        moveearth$displayedPalette = ShipyardClient.palette();
        if (selectedTab.getType() == CreativeModeTab.Type.HOTBAR) selectTab(selectedTab);
        else if (selectedTab.getType() != CreativeModeTab.Type.INVENTORY) refreshCurrentTabContents(selectedTab.getDisplayItems());
    }

    @ModifyExpressionValue(method = "handleHotbarLoadOrSave", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/inventory/Hotbar;load(Lnet/minecraft/core/HolderLookup$Provider;)Ljava/util/List;"))
    private static List<ItemStack> moveearth$loadAllowedHotbar(List<ItemStack> items) {
        if (!ShipyardClient.inDesign()) return items;
        var palette = ShipyardClient.palette();
        return items.stream().map(stack -> ShipyardPalette.allowedStack(stack, palette) ? stack : ItemStack.EMPTY).toList();
    }
}
