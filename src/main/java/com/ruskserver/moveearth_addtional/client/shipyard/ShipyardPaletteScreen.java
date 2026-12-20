package com.ruskserver.moveearth_addtional.client.shipyard;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.client.ui.ScreenFit;
import com.ruskserver.moveearth_addtional.client.ui.SuppressesChatOverlay;
import com.ruskserver.moveearth_addtional.client.ui.UiNativeFont;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardPalette;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardPaletteCodec;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardPalettePackets;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardPalettePackets.Result;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardPaletteSettings;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardPaletteSettings.Rule;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardPaletteSettings.Scope;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardPackets;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

public final class ShipyardPaletteScreen extends Screen implements SuppressesChatOverlay {
    private static final int ROW_HEIGHT = 22;

    private record Entry(String id, Component name, Block block) { }
    private record Click(Rect bounds, Runnable action) { }

    private final List<Click> clicks = new ArrayList<>();
    private final ShipyardScreen parent;
    private final List<Entry> installedBlocks;
    private final List<Entry> installedMods;
    private final Set<String> installedBlockIds;
    private final Set<String> installedModIds;
    private List<Entry> matches = List.of();
    private ShipyardPaletteSettings settings;
    private Scope scope = Scope.MOD;
    private String selection;
    private Rule draft = Rule.DEFAULT;
    private Result result;
    private int scroll;
    private int pendingTicks;
    private boolean timedOut;
    private EditBox search;

    private ShipyardPaletteScreen(ShipyardPaletteSettings settings, ShipyardScreen parent) {
        super(text("title"));
        this.parent = parent;
        this.settings = settings;
        var mods = new TreeSet<String>();
        installedBlocks = BuiltInRegistries.BLOCK.keySet().stream().map(id -> {
            Block block = BuiltInRegistries.BLOCK.get(id);
            mods.add(id.getNamespace());
            return new Entry(id.toString(), block.getName(), block);
        }).filter(entry -> !entry.block.defaultBlockState().isAir())
                .sorted(Comparator.comparing(Entry::id)).toList();
        installedMods = mods.stream().map(id -> new Entry(id, Component.literal(id.equals("minecraft") ? "Minecraft"
                : ModList.get().getModContainerById(id).map(mod -> mod.getModInfo().getDisplayName()).orElse(id)), null))
                .toList();
        installedBlockIds = installedBlocks.stream().map(Entry::id).collect(Collectors.toUnmodifiableSet());
        installedModIds = Set.copyOf(mods);
    }

    public static void receive(ShipyardPalettePackets.Snapshot packet) {
        var minecraft = Minecraft.getInstance();
        if (packet.result() == Result.DENIED || packet.result() == Result.WAIT || packet.result() == Result.STORAGE_ERROR) {
            if (minecraft.screen instanceof ShipyardPaletteScreen screen) {
                screen.pendingTicks = 0;
                screen.timedOut = false;
                screen.result = packet.result();
            }
            return;
        }
        var settings = ShipyardPaletteCodec.decode(packet.rules());
        switch (packet.result()) {
            case SYNC -> ShipyardClient.updatePalette(settings);
            case OPEN -> minecraft.setScreen(new ShipyardPaletteScreen(settings,
                    minecraft.screen instanceof ShipyardScreen workbench ? workbench : null));
            default -> {
                if (minecraft.screen instanceof ShipyardPaletteScreen screen) screen.update(settings, packet.result());
            }
        }
    }

    @Override
    protected void init() {
        ScreenFit.fit(this, 440, 320);
        UiNativeFont.install(this, 440, 320);
        String query = search == null ? "" : search.getValue();
        Rect panel = panel();
        search = new EditBox(font, panel.x() + 12, panel.y() + 66, panel.width() - 24, 18, text("search"));
        search.setMaxLength(128);
        search.setHint(text("search"));
        search.setResponder(this::filter);
        addRenderableWidget(search);
        search.setValue(query);
        filter(query);
    }

    private Rect panel() {
        int w = Math.min(490, width - 16);
        return new Rect((width - w) / 2, 8, w, height - 16);
    }

    private Rect list() {
        Rect panel = panel();
        return new Rect(panel.x() + 12, panel.y() + 90, panel.width() - 24, panel.height() - 186);
    }

    private void filter(String query) {
        String term = query.strip().toLowerCase(Locale.ROOT);
        List<Entry> entries = new ArrayList<>(scope == Scope.MOD ? installedMods : installedBlocks);
        var installed = scope == Scope.MOD ? installedModIds : installedBlockIds;
        var stored = scope == Scope.MOD ? settings.mods() : settings.blocks();
        for (String id : stored.keySet()) {
            if (!installed.contains(id)) entries.add(new Entry(id, Component.literal(id), null));
        }
        matches = entries.stream().filter(entry -> entry.id.contains(term)
                || entry.name.getString().toLowerCase(Locale.ROOT).contains(term)).toList();
        scroll = 0;
        if (selection != null && matches.stream().noneMatch(entry -> entry.id.equals(selection))) selection = null;
    }

    private void changeScope(Scope next) {
        if (scope == next) return;
        scope = next;
        selection = null;
        search.setValue("");
        filter("");
    }

    private void select(Entry entry) {
        selection = entry.id;
        draft = settings.rule(scope, selection);
        result = null;
        timedOut = false;
    }

    private void update(ShipyardPaletteSettings fresh, Result response) {
        int offset = scroll;
        settings = fresh;
        pendingTicks = 0;
        result = response;
        timedOut = false;
        filter(search == null ? "" : search.getValue());
        scroll = Math.min(offset, maxScroll());
        if (selection != null && response == Result.SAVED) draft = settings.rule(scope, selection);
    }

    private int maxScroll() {
        return Math.max(0, matches.size() - visibleRows());
    }

    private int visibleRows() {
        return Math.max(1, list().height() / ROW_HEIGHT);
    }

    private void save() {
        if (selection == null || draft == settings.rule(scope, selection)) return;
        pendingTicks = 100;
        result = null;
        timedOut = false;
        PacketDistributor.sendToServer(new ShipyardPalettePackets.Edit(scope, selection, draft, settings.revision()));
    }

    private static Component text(String key, Object... args) {
        return ShipyardService.text("palette." + key, args);
    }

    private void button(GuiGraphics graphics, Rect bounds, Component label, int accent, int mouseX, int mouseY,
                        boolean enabled, Runnable action) {
        MoveEarthUi.drawButton(graphics, font, bounds, label, accent, bounds.contains(mouseX, mouseY), enabled);
        if (enabled) clicks.add(new Click(bounds, action));
    }

    private static boolean locked(Entry entry) {
        return ShipyardPaletteSettings.VEHICLE_CORE.equals(entry.id)
                || entry.block != null && ShipyardPalette.locked(entry.block.defaultBlockState());
    }

    private boolean effective(Entry entry) {
        if (scope == Scope.MOD) return settings.allowsMod(entry.id);
        return entry.block != null && ShipyardPalette.allowed(entry.block.defaultBlockState(), settings);
    }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) { }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        clicks.clear();
        drawBackground(graphics, width, height);
        Rect panel = panel();
        drawPanel(graphics, panel);
        int x = panel.x() + 12;
        int right = panel.x() + panel.width() - 12;
        int y = panel.y();
        graphics.drawString(font, title, x, y + 12, TEXT);
        graphics.drawString(font, text("hint"), x, y + 26, MUTED);
        Rect close = new Rect(right - 18, y + 8, 18, 18);
        drawClose(graphics, font, close, close.contains(mouseX, mouseY));
        clicks.add(new Click(close, this::onClose));

        boolean idle = pendingTicks == 0;
        for (Scope choice : Scope.values()) {
            Rect tab = new Rect(x + choice.ordinal() * 116, y + 42, 110, 18);
            drawTab(graphics, font, tab, text(choice == Scope.MOD ? "mods" : "blocks"),
                    choice == scope, tab.contains(mouseX, mouseY));
            if (idle) clicks.add(new Click(tab, () -> changeScope(choice)));
        }

        Rect list = list();
        graphics.fill(list.x(), list.y(), list.x() + list.width(), list.y() + list.height(), PANEL);
        Entry hovered = null;
        Entry picked = null;
        for (int index = 0; index < visibleRows() && scroll + index < matches.size(); index++) {
            Entry entry = matches.get(scroll + index);
            Rect row = new Rect(list.x(), list.y() + index * ROW_HEIGHT, list.width() - 7, ROW_HEIGHT);
            boolean selected = entry.id.equals(selection);
            if (selected || row.contains(mouseX, mouseY)) {
                drawCard(graphics, row, ACCENT, selected, row.contains(mouseX, mouseY));
            }
            if (row.contains(mouseX, mouseY)) hovered = entry;
            if (entry.block != null) graphics.renderItem(new ItemStack(entry.block), row.x() + 3, row.y() + 3);
            int labelX = row.x() + (entry.block == null ? 6 : 23);
            int end = row.x() + row.width() - 6;
            boolean available = effective(entry);
            Component status = text(locked(entry) ? available ? "required" : "fixed" : available ? "allowed" : "denied");
            int statusWidth = font.width(status);
            graphics.drawString(font, status, end - statusWidth, row.y() + 7, available ? SUCCESS : MUTED);
            int labelWidth = Math.max(1, end - statusWidth - labelX - 8);
            graphics.drawString(font, font.plainSubstrByWidth(entry.name.getString(), labelWidth), labelX, row.y() + 2, TEXT);
            graphics.drawString(font, font.plainSubstrByWidth(entry.id, labelWidth), labelX, row.y() + 12, MUTED);
            if (idle) clicks.add(new Click(row, () -> select(entry)));
        }
        if (selection != null) picked = matches.stream().filter(entry -> entry.id.equals(selection)).findFirst().orElse(null);
        if (matches.isEmpty()) graphics.drawCenteredString(font, text("empty"), width / 2, list.y() + 12, MUTED);
        drawScrollbar(graphics, new Rect(right - 5, list.y(), 5, list.height()), visibleRows(), matches.size(), scroll);

        int footer = y + panel.height() - 88;
        if (picked == null) {
            graphics.drawString(font, text("select"), x, footer + 8, MUTED);
        } else {
            graphics.drawString(font, font.plainSubstrByWidth(picked.id, right - x), x, footer + 4, TEXT);
            graphics.drawString(font, text(locked(picked) ? "locked_hint" : "current",
                    text("rule." + settings.rule(scope, picked.id).name().toLowerCase(Locale.ROOT))), x, footer + 18, MUTED);
            int optionWidth = (right - x - 105) / 3;
            for (Rule rule : Rule.values()) {
                Rect option = new Rect(x + rule.ordinal() * optionWidth, footer + 33, optionWidth - 5, 19);
                button(graphics, option, text("rule." + rule.name().toLowerCase(Locale.ROOT)),
                        draft == rule ? ACCENT : MUTED, mouseX, mouseY,
                        idle && !locked(picked), () -> draft = rule);
            }
            button(graphics, new Rect(right - 100, footer + 33, 100, 19), text("save"), ACCENT, mouseX, mouseY,
                    idle && !locked(picked) && picked.id.length() <= ShipyardPalettePackets.MAX_KEY_LENGTH
                            && settings.rule(scope, picked.id) != draft, this::save);
        }
        Component feedback = !idle ? text("pending") : timedOut ? text("timeout")
                : result == null ? text("impact") : text("result." + result.name().toLowerCase(Locale.ROOT));
        drawWrapped(graphics, font, feedback, x, footer + 60, right - x, result == Result.SAVED ? SUCCESS : MUTED);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (hovered != null) {
            graphics.renderComponentTooltip(font, List.of(hovered.name, Component.literal(hovered.id)), mouseX, mouseY);
        }
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 0) for (Click click : clicks) {
            if (click.bounds.contains(x, y)) {
                click.action.run();
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (!list().contains(x, y) || dy == 0) return super.mouseScrolled(x, y, dx, dy);
        scroll = Math.max(0, Math.min(maxScroll(), scroll + (dy > 0 ? -1 : 1) * 3));
        return true;
    }

    @Override public void tick() {
        if (pendingTicks > 0 && --pendingTicks == 0) timedOut = true;
    }

    @Override public void onClose() {
        minecraft.setScreen(parent);
        if (parent != null && minecraft.getConnection() != null) ShipyardClient.request(ShipyardPackets.Action.REFRESH);
    }

    @Override public boolean isPauseScreen() { return false; }
}
