package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.SuppressesChatOverlay;
import com.ruskserver.moveearth_addtional.network.s2c.vehicle.S2C_OpenVehicleCoreScreenPacket;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleNamePackets;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

/** Readable, non-container vehicle status console using the shared /pvp visual language. */
public final class VehicleCoreScreen extends Screen implements SuppressesChatOverlay {
    private static final int PANEL_WIDTH = 520;
    private static final int PANEL_HEIGHT = 254;
    private final S2C_OpenVehicleCoreScreenPacket snapshot;
    private final UUID vehicle;
    private String currentName;
    private final boolean editable;
    private EditBox nameField;

    public VehicleCoreScreen(S2C_OpenVehicleCoreScreenPacket snapshot) {
        this(snapshot, null, "", false);
    }

    public VehicleCoreScreen(S2C_OpenVehicleCoreScreenPacket snapshot, UUID vehicle, String name, boolean editable) {
        super(Component.translatable("screen.moveearth_addtional.vehicle_core.title"));
        this.snapshot = snapshot;
        this.vehicle = vehicle;
        this.currentName = name;
        this.editable = editable;
    }

    @Override protected void init() {
        if (!editable) return;
        var panel = panelBounds();
        String draft = nameField == null ? currentName : nameField.getValue();
        nameField = new EditBox(font, panel.x() + 18, panel.y() + 50, panel.width() - 122, 20, label("name"));
        nameField.setMaxLength(VehicleSavedData.MAX_NAME);
        nameField.setValue(draft);
        nameField.setHint(label("name"));
        addRenderableWidget(nameField);
    }

    private static Component label(String key) {
        return Component.translatable("screen.moveearth_addtional.vehicle_core." + key);
    }

    private Rect saveBounds() {
        var panel = panelBounds();
        return new Rect(panel.right() - 98, panel.y() + 50, 80, 20);
    }

    private boolean changed() {
        return editable && nameField != null && !currentName.equals(nameField.getValue().strip());
    }

    private void save() {
        if (!changed()) return;
        PacketDistributor.sendToServer(new VehicleNamePackets.Rename(vehicle, nameField.getValue()));
    }

    public void updateName(UUID id, String name) {
        if (!id.equals(vehicle)) return;
        currentName = name;
        if (nameField != null && name.equals(nameField.getValue().strip())) nameField.setValue(name);
    }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) { }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawBackground(graphics, width, height);
        Rect panel = panelBounds();
        drawPanel(graphics, panel);
        graphics.drawString(font, title, panel.x() + 18, panel.y() + 16, TEXT, false);
        graphics.drawString(font, Component.translatable("screen.moveearth_addtional.vehicle_core.subtitle",
                snapshot.nationName()), panel.x() + 18, panel.y() + 32, MUTED, false);
        Rect close = new Rect(panel.right() - 28, panel.y() + 8, 20, 20);
        drawClose(graphics, font, close, close.contains(mouseX, mouseY));

        if (editable) {
            var save = saveBounds();
            drawButton(graphics, font, save, label("name_save"), ACCENT, save.contains(mouseX, mouseY), changed());
        } else if (vehicle != null) {
            var name = currentName.isEmpty() ? label("unnamed") : Component.literal(currentName);
            graphics.drawString(font, font.plainSubstrByWidth(name.getString(), panel.width() - 36),
                    panel.x() + 18, panel.y() + 55, ACCENT, false);
        }
        int offset = vehicle == null ? 0 : 24;
        Rect healthCard = new Rect(panel.x() + 18, panel.y() + 56 + offset, panel.width() - 36, 56);
        int healthColor = snapshot.health() == 0 ? DANGER
                : snapshot.health() * 4 <= snapshot.maximumHealth() ? DANGER
                : snapshot.health() * 2 <= snapshot.maximumHealth() ? GOLD : SUCCESS;
        drawCard(graphics, healthCard, healthColor, false, healthCard.contains(mouseX, mouseY));
        Component state = Component.translatable(snapshot.health() == 0
                ? "screen.moveearth_addtional.vehicle_core.destroyed"
                : "screen.moveearth_addtional.vehicle_core.operational");
        graphics.drawString(font, state, healthCard.x() + 13, healthCard.y() + 10, healthColor, false);
        int barX = healthCard.x() + 13;
        int barY = healthCard.y() + 31;
        int barWidth = healthCard.width() - 26;
        graphics.fill(barX, barY, barX + barWidth, barY + 10, BAR_BACKGROUND);
        int fill = Math.round(barWidth * snapshot.health() / (float) snapshot.maximumHealth());
        if (fill > 0) graphics.fill(barX, barY, barX + fill, barY + 10, healthColor);
        graphics.drawCenteredString(font, Component.translatable("screen.moveearth_addtional.vehicle_core.health",
                snapshot.health(), snapshot.maximumHealth()), barX + barWidth / 2, barY + 1, TEXT);

        int gap = 8;
        int cardWidth = (panel.width() - 36 - gap * 2) / 3;
        drawStat(graphics, new Rect(panel.x() + 18, panel.y() + 122 + offset, cardWidth, 58),
                Component.translatable("screen.moveearth_addtional.vehicle_core.upkeep"),
                Component.translatable("screen.moveearth_addtional.vehicle_core.upkeep_value",
                        snapshot.upkeepCost(), Component.translatable(
                                "screen.moveearth_addtional.vehicle_core.upkeep_state." + snapshot.upkeepState())), GOLD,
                mouseX, mouseY);
        drawStat(graphics, new Rect(panel.x() + 18 + cardWidth + gap, panel.y() + 122 + offset, cardWidth, 58),
                Component.translatable("screen.moveearth_addtional.vehicle_core.bodies"),
                Component.literal(Integer.toString(snapshot.connectedBodies())), ACCENT, mouseX, mouseY);
        drawStat(graphics, new Rect(panel.x() + 18 + (cardWidth + gap) * 2, panel.y() + 122 + offset, cardWidth, 58),
                Component.translatable("screen.moveearth_addtional.vehicle_core.reinforced"),
                Component.literal(Integer.toString(snapshot.reinforcedBlocks())), SUCCESS, mouseX, mouseY);
        graphics.drawCenteredString(font, Component.translatable(
                "screen.moveearth_addtional.vehicle_core.damage_hint"), panel.x() + panel.width() / 2,
                panel.y() + 202 + offset, MUTED);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawStat(GuiGraphics graphics, Rect bounds, Component label, Component value, int accent,
                          int mouseX, int mouseY) {
        drawCard(graphics, bounds, accent, false, bounds.contains(mouseX, mouseY));
        graphics.drawString(font, label, bounds.x() + 11, bounds.y() + 10, MUTED, false);
        graphics.drawString(font, value, bounds.x() + 11, bounds.y() + 30, accent, false);
    }

    private Rect panelBounds() {
        int panelWidth = Math.min(PANEL_WIDTH, Math.max(1, width - 24));
        int panelHeight = Math.min(vehicle == null ? 230 : PANEL_HEIGHT, height);
        return new Rect((width - panelWidth) / 2, (height - panelHeight) / 2, panelWidth, panelHeight);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Rect panel = panelBounds();
        if (button == 0 && editable && saveBounds().contains(mouseX, mouseY)) {
            save();
            return true;
        }
        if (button == 0 && new Rect(panel.right() - 28, panel.y() + 8, 20, 20).contains(mouseX, mouseY)) {
            onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (nameField != null && nameField.isFocused()
                && (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER)) {
            save();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean isPauseScreen() { return false; }
}
