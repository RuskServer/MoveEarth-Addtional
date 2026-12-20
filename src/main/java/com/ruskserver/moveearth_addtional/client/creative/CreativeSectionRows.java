package com.ruskserver.moveearth_addtional.client.creative;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthIcon;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.item.ModCreativeModeTabs;
import com.ruskserver.moveearth_addtional.item.ModCreativeModeTabs.Section;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Adds display-only rows to the local creative menu, leaving the registered catalog untouched. */
public record CreativeSectionRows(List<ItemStack> entries, Map<Integer, Section> headings) {
    public static final int COLUMNS = 9;
    public static final int VISIBLE_ROWS = 5;
    public static final int FIRST_X = 9;
    public static final int FIRST_Y = 18;
    public static final int CELL = 18;

    public static CreativeSectionRows arrange(Collection<ItemStack> items) {
        Map<Item, Section> classification = new IdentityHashMap<>();
        ModCreativeModeTabs.forEachEntry((section, item) -> classification.put(item, section));

        Map<Section, List<ItemStack>> groups = new EnumMap<>(Section.class);
        for (ItemStack stack : items) {
            if (stack.isEmpty()) continue;
            Section section = classification.getOrDefault(stack.getItem(), Section.FACILITIES);
            groups.computeIfAbsent(section, unused -> new ArrayList<>()).add(stack);
        }
        var entries = new ArrayList<ItemStack>();
        Map<Integer, Section> headings = new java.util.HashMap<>();
        groups.forEach((section, stacks) -> {
            headings.put(entries.size() / COLUMNS, section);
            pad(entries, COLUMNS);
            entries.addAll(stacks);
            pad(entries, (COLUMNS - entries.size() % COLUMNS) % COLUMNS);
        });
        return new CreativeSectionRows(List.copyOf(entries), Map.copyOf(headings));
    }

    private static void pad(List<ItemStack> entries, int count) {
        for (int i = 0; i < count; i++) entries.add(ItemStack.EMPTY);
    }

    public Section visibleHeading(int row, float scroll) {
        int available = Mth.positiveCeilDiv(entries.size(), COLUMNS) - VISIBLE_ROWS;
        // Use the same rounding as ItemPickerMenu#getRowIndexForScroll.
        int first = Math.max((int) ((double) (scroll * (float) available) + 0.5), 0);
        return headings.get(first + row);
    }

    public static void draw(GuiGraphics graphics, Font font, int x, int y, Section section) {
        String name = section.name().toLowerCase(Locale.ROOT);
        ResourceLocation art = ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,
                "textures/gui/creative/" + name + ".png");
        graphics.blit(art, x, y, 0, 0, 162, 18, 162, 18);
        MoveEarthIcon icon = switch (section) {
            case PROCESSING -> MoveEarthIcon.HAMMER;
            case SHIPBUILDING -> MoveEarthIcon.AIRSHIP;
            case ARMAMENT -> MoveEarthIcon.CANNON;
            case TERRITORY -> MoveEarthIcon.FLAG;
            case FACILITIES -> MoveEarthIcon.FACILITY;
        };
        int tint = switch (section) {
            case PROCESSING -> 0xFFE4AE71;
            case SHIPBUILDING -> 0xFF8DD8EA;
            case ARMAMENT -> 0xFFF3A193;
            case TERRITORY -> 0xFFA9CC9C;
            case FACILITIES -> 0xFFBCB9EF;
        };
        icon.draw(graphics, x + 5, y + 3, 12, tint);
        graphics.drawString(font, Component.translatable("creative.moveearth_addtional." + name),
                x + 22, y + 5, MoveEarthUi.TEXT, false);
    }
}
