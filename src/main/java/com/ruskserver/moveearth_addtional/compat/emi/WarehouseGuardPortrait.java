package com.ruskserver.moveearth_addtional.compat.emi;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.entity.ModEntities;
import com.ruskserver.moveearth_addtional.entity.WarehouseRaiderEntity;
import com.ruskserver.moveearth_addtional.entity.ai.RaiderRole;
import com.ruskserver.moveearth_addtional.raid.AirshipRaidDifficulty;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;

final class WarehouseGuardPortrait {
    private static final int MODEL_LEFT = 47, MODEL_TOP = 2, MODEL_RIGHT = 115, MODEL_BOTTOM = 45;
    private static final int MODEL_SCALE = 17;
    private static final float MODEL_Y_OFFSET = 0.0F;
    private WarehouseRaiderEntity boss;
    private boolean bossFailed;

    /**
     * Draws the guard captain inside the viewport.
     *
     * <p>The pose is put back into screen space first.
     * {@link InventoryScreen#renderEntityInInventoryFollowsMouse} clips with a
     * scissor, and a scissor is taken in window coordinates while everything
     * else a category draws goes through EMI's translated pose. Handing it the
     * category-local rectangle would clip a box near the top-left of the screen
     * and hide the entity entirely — which is exactly the kind of failure that
     * shows as "nothing rendered" with no error to follow.
     */
    void draw(GuiGraphics graphics, double mouseX, double mouseY) {
        LivingEntity entity = boss();
        if (entity == null) {
            return;
        }
        Matrix4f pose = graphics.pose().last().pose();
        int dx = (int) pose.m30();
        int dy = (int) pose.m31();
        graphics.pose().pushPose();
        graphics.pose().translate(-dx, -dy, 0.0F);
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics,
                MODEL_LEFT + dx + 1, MODEL_TOP + dy + 1, MODEL_RIGHT + dx - 1, MODEL_BOTTOM + dy - 1,
                MODEL_SCALE, MODEL_Y_OFFSET, (float) mouseX + dx, (float) mouseY + dy, entity);
        graphics.pose().popPose();
    }

    private LivingEntity boss() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || bossFailed) {
            return null;
        }
        if (boss != null && boss.level() == level) {
            return boss;
        }
        try {
            WarehouseRaiderEntity created = ModEntities.WAREHOUSE_RAIDER.get().create(level);
            if (created != null) {
                // The same two calls, in the same order, that spawn the real
                // captain. The role picks the gun, so setting it after the
                // loadout would draw a rifle the boss never carries.
                created.setRole(RaiderRole.HEAVY);
                created.equipRaidLoadout(AirshipRaidDifficulty.NORMAL);
                created.setCustomName(MoveEarthEmiPlugin.text("warehouse_reward.boss"));
            }
            boss = created;
        } catch (RuntimeException failure) {
            // The drops are the point; losing the portrait must not take the
            // recipe screen down with it. Logged once so it is not silent.
            bossFailed = true;
            Moveearth_addtional.LOGGER.warn("Warehouse reward category could not build its boss portrait",
                    failure);
            boss = null;
        }
        return boss;
    }
}
