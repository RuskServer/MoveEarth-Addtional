package com.ruskserver.moveearth_addtional.client.inventory;

import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.client.flight.CannonItemRenderer;
import com.ruskserver.moveearth_addtional.client.flight.AmmunitionItemRenderer;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.inventory.BulkInventory;
import com.ruskserver.moveearth_addtional.item.ModItems;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class BulkItemCards {
    public record Card(Slot anchor, Rect area) {}

    private enum Rotation {
        NONE(0), HORIZONTAL(45), VERTICAL(-45);

        final int degrees;
        final double sin, cos;

        Rotation(int degrees) {
            this.degrees = degrees;
            sin = Math.sin(Math.toRadians(degrees));
            cos = Math.cos(Math.toRadians(degrees));
        }
    }

    private record SpriteBounds(double minX, double minY, double maxX, double maxY) {}

    private static final int SLOT_BACKGROUND = 0xFF8B8B8B;
    private static final int COMMON_BORDER = 0xFF373737;
    private static final Map<TextureAtlasSprite, Map<Rotation, SpriteBounds>> BOUNDS = new WeakHashMap<>();

    private final Map<Slot, Card> cards = new IdentityHashMap<>();

    public Card at(Slot slot) { return cards.get(slot); }

    public void update(List<Slot> slots) {
        cards.clear();
        Map<Container, Slot[]> containers = new IdentityHashMap<>();
        for (Slot slot : slots) {
            if (slot.isActive() && BulkInventory.size(slot.getItem()) != BulkInventory.SINGLE) {
                containers.computeIfAbsent(slot.container, c -> new Slot[Math.min(c.getContainerSize(), 54)]);
            }
        }
        for (Slot slot : slots) {
            var byIndex = containers.get(slot.container);
            int index = slot.getContainerSlot();
            if (byIndex != null && slot.isActive() && index >= 0 && index < byIndex.length) byIndex[index] = slot;
        }
        containers.forEach((container, byIndex) -> {
            for (var footprint : BulkInventory.footprints(container)) {
                if (footprint.anchor() >= byIndex.length) continue;
                Slot anchor = byIndex[footprint.anchor()];
                if (anchor == null) continue;
                var area = footprintArea(container, footprint, byIndex, anchor);
                if (area == null) continue;
                var card = new Card(anchor, area);
                for (long pending = footprint.cells(); pending != 0; pending &= pending - 1)
                    cards.put(byIndex[Long.numberOfTrailingZeros(pending)], card);
            }
        });
    }

    private static Rect footprintArea(Container container, BulkInventory.Footprint footprint, Slot[] slots, Slot anchor) {
        int hotbarSize = Inventory.getSelectionSize();
        int lowerStorageRow = Inventory.INVENTORY_SIZE - hotbarSize;
        boolean hotbarBridge = container instanceof Inventory && footprint.anchor() < hotbarSize
                && (footprint.cells() >>> lowerStorageRow) != 0;
        int width = 16, height = 16, top = anchor.y;
        for (long pending = footprint.cells(); pending != 0; pending &= pending - 1) {
            int index = Long.numberOfTrailingZeros(pending);
            int offset = index - footprint.anchor();
            Slot cell = index < slots.length ? slots[index] : null;
            if (cell == null || cell.x != anchor.x + offset % 9 * 18) return null;
            if (hotbarBridge && index >= lowerStorageRow) {
                if (anchor.y - cell.y < 18 || anchor.y - cell.y > 26 || top != anchor.y && cell.y != top) return null;
                top = cell.y;
            } else if (cell.y != anchor.y + offset / 9 * 18) return null;
            width = Math.max(width, cell.x - anchor.x + 16);
            height = Math.max(height, cell.y - anchor.y + 16);
        }
        return new Rect(anchor.x, top, width, height + anchor.y - top);
    }

    public static void render(GuiGraphics graphics, Font font, Rect area, ItemStack stack, String countText) {
        graphics.fill(area.x(), area.y(), area.right(), area.bottom(), SLOT_BACKGROUND);
        border(graphics, area, 0, rarityColor(stack));
        if (stack.is(ModItems.SHIP_CHAIN_GUN.get())) {
            CannonItemRenderer.renderAcrossSlots(graphics, stack, area);
        } else if (stack.is(ModItems.CHAIN_GUN_ROUND.get())) {
            AmmunitionItemRenderer.renderAcrossSlots(graphics, stack, area);
        } else {
            var game = Minecraft.getInstance();
            var sprite = game.getItemRenderer().getModel(stack, game.level, game.player, 0).getParticleIcon();
            var rotation = orient(stack, area);
            var bounds = BOUNDS.computeIfAbsent(sprite, unused -> new EnumMap<>(Rotation.class))
                    .computeIfAbsent(rotation, angle -> measure(sprite, angle));
            var pose = graphics.pose();
            double scale = Math.min((area.width() - 6) / (bounds.maxX() - bounds.minX()),
                    (area.height() - 4) / (bounds.maxY() - bounds.minY()));
            pose.pushPose();
            pose.translate(area.x() + area.width() * .5 - (bounds.minX() + bounds.maxX()) * .5 * scale,
                    area.y() + area.height() * .5 - (bounds.minY() + bounds.maxY()) * .5 * scale, 0);
            pose.scale((float)scale, (float)scale, 1);
            pose.mulPose(Axis.ZP.rotationDegrees(rotation.degrees));
            graphics.blit(0, 0, 0, sprite.contents().width(), sprite.contents().height(), sprite);
            pose.popPose();
        }
        graphics.renderItemDecorations(font, stack, area.right() - 16, area.bottom() - 16, countText);
    }

    public static void renderHotbarCannon(GuiGraphics graphics, Rect area, ItemStack stack, boolean selected) {
        graphics.fill(area.x(), area.y(), area.right(), area.bottom(), 0xFF292929);
        int color = rarityColor(stack);
        if (selected) color = FastColor.ARGB32.lerp(.65F, color, 0xFFFFFFFF);
        else if (color == COMMON_BORDER) color = 0xFFA0A0A0;
        border(graphics, area, 0, color);
        CannonItemRenderer.renderAcrossHotbar(graphics, stack, area);
    }

    public static void highlight(GuiGraphics graphics, Card card) {
        int color = FastColor.ARGB32.lerp(.26F, rarityColor(card.anchor().getItem()), 0xFFFFFFFF);
        border(graphics, card.area(), 120, color);
    }

    private static int rarityColor(ItemStack stack) {
        var rarity = stack.getRarity();
        var color = rarity.getStyleModifier().apply(Style.EMPTY).getColor();
        return rarity == Rarity.COMMON || color == null ? COMMON_BORDER : 0xFF000000 | color.getValue();
    }

    private static void border(GuiGraphics graphics, Rect area, int z, int color) {
        graphics.fill(area.x() - 1, area.y() - 1, area.right() + 1, area.y(), z, color);
        graphics.fill(area.x() - 1, area.bottom(), area.right() + 1, area.bottom() + 1, z, color);
        graphics.fill(area.x() - 1, area.y(), area.x(), area.bottom(), z, color);
        graphics.fill(area.right(), area.y(), area.right() + 1, area.bottom(), z, color);
    }

    private static Rotation orient(ItemStack stack, Rect area) {
        if (stack.is(ModItems.BARREL_STEEL_TUBE.get()) || stack.is(ModItems.FORMED_SHELL_BLANK.get())
                || stack.is(ModItems.CHAIN_GUN_ROUND.get()))
            return area.height() > area.width() ? Rotation.VERTICAL : Rotation.HORIZONTAL;
        return Rotation.NONE;
    }

    private static SpriteBounds measure(TextureAtlasSprite sprite, Rotation rotation) {
        var image = sprite.contents();
        int width = image.width(), height = image.height();
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            if (image.isTransparent(0, x, y)) continue;
            for (int corner = 0; corner < 4; corner++) {
                double u = x + (corner & 1), v = y + (corner >> 1);
                double px = u * rotation.cos - v * rotation.sin;
                double py = u * rotation.sin + v * rotation.cos;
                minX = Math.min(minX, px);
                minY = Math.min(minY, py);
                maxX = Math.max(maxX, px);
                maxY = Math.max(maxY, py);
            }
        }
        return minX < maxX && minY < maxY ? new SpriteBounds(minX, minY, maxX, maxY)
                : new SpriteBounds(0, 0, width, height);
    }
}
