package com.ruskserver.moveearth_addtional;

import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.api.event.common.GunShootEvent;
import com.tacz.guns.api.event.common.GunMeleeEvent;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.util.function.Supplier;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public class CompatEventHandler {

    private static boolean reflectionInitialized = false;
    private static Method isBleedingMethod = null;
    private static Method reviveMethod = null;
    private static Method knockOutMethod = null;
    private static Method downedTimeMethod = null;
    private static Method getDataMethod = null;
    private static Object bleedingAttachment = null;

    /**
     * リフレクションを用いてPlayerReviveのダウン状態を取得します。
     * 依存関係のコンパイルエラーを避けるための安全なアプローチです。
     */
    public static boolean isPlayerDown(Player player) {
        if (!reflectionInitialized) {
            try {
                // team.creative.playerrevive.cap.Bleeding クラスを探す
                Class<?> bleedingClass = Class.forName("team.creative.playerrevive.cap.Bleeding");
                
                // メソッドの引数型を柔軟に解決するため、メソッド一覧から検索
                Class<?> playerReviveClass = Class.forName("team.creative.playerrevive.PlayerRevive");
                Field attachmentField = playerReviveClass.getField("BLEEDING");
                Object supplier = attachmentField.get(null);
                bleedingAttachment = ((Supplier<?>) supplier).get();
                Class<?> attachmentTypeClass = Class.forName("net.neoforged.neoforge.attachment.AttachmentType");
                getDataMethod = Player.class.getMethod("getData", attachmentTypeClass);
                isBleedingMethod = bleedingClass.getMethod("isBleeding");
                reviveMethod = bleedingClass.getMethod("revive", Player.class);
                knockOutMethod = bleedingClass.getMethod("knockOut", Player.class,
                        net.minecraft.world.damagesource.DamageSource.class);
                downedTimeMethod = bleedingClass.getMethod("downedTime");
            } catch (Exception e) {
                System.err.println("[MoveEarth-Addtional] PlayerRevive Bleeding class reflection failed: " + e.getMessage());
            }
            reflectionInitialized = true;
        }

        if (getDataMethod != null && bleedingAttachment != null && isBleedingMethod != null) {
            try {
                Object bleedingCap = getDataMethod.invoke(player, bleedingAttachment);
                if (bleedingCap != null) {
                    return (boolean) isBleedingMethod.invoke(bleedingCap);
                }
            } catch (Exception e) {
                System.err.println("[MoveEarth-Addtional] PlayerRevive Bleeding invoke failed: " + e.getMessage());
            }
        }
        
        // フォールバック1: NBTから読み取る (PlayerReviveがNBTに書き込んでいる場合)
        if (player.getPersistentData().contains("bleeding")) {
            return player.getPersistentData().getBoolean("bleeding");
        }

        return false;
    }

    /** Completes PlayerRevive's downed state without taking a hard dependency on the mod. */
    public static boolean revivePlayer(Player player) {
        if (!isPlayerDown(player) || getDataMethod == null || bleedingAttachment == null || reviveMethod == null) {
            return false;
        }
        try {
            Object bleedingCap = getDataMethod.invoke(player, bleedingAttachment);
            if (bleedingCap == null) return false;
            reviveMethod.invoke(bleedingCap, player);
            return true;
        } catch (Exception exception) {
            System.err.println("[MoveEarth-Addtional] PlayerRevive revive invoke failed: "
                    + exception.getMessage());
            return false;
        }
    }

    /** Restores a persisted combat-logout body to PlayerRevive's downed state. */
    public static boolean knockOutPlayer(Player player) {
        isPlayerDown(player); // Initializes the optional reflection bridge.
        if (getDataMethod == null || bleedingAttachment == null || knockOutMethod == null) return false;
        try {
            Object bleedingCap = getDataMethod.invoke(player, bleedingAttachment);
            if (bleedingCap == null || (isBleedingMethod != null
                    && (boolean) isBleedingMethod.invoke(bleedingCap))) return bleedingCap != null;
            knockOutMethod.invoke(bleedingCap, player, player.damageSources().generic());
            return true;
        } catch (Exception exception) {
            System.err.println("[MoveEarth-Addtional] PlayerRevive knockOut invoke failed: "
                    + exception.getMessage());
            return false;
        }
    }

    public static int playerDownedTicks(Player player) {
        if (!isPlayerDown(player) || getDataMethod == null || bleedingAttachment == null
                || downedTimeMethod == null) return -1;
        try {
            Object bleedingCap = getDataMethod.invoke(player, bleedingAttachment);
            return bleedingCap == null ? -1 : (int) downedTimeMethod.invoke(bleedingCap);
        } catch (Exception exception) {
            return -1;
        }
    }

    /**
     * ダウン中のプレイヤーがメインハンドにTaCZの銃を持てないように強制的にスロットを変更する
     */
    @SubscribeEvent
    public static void onPlayerTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        // Runs for every player every tick: the cheap item check goes first, so the reflective
        // downed check and the prisoner lookup only run for someone actually holding TaCZ gear.
        var mainHandStack = player.getMainHandItem();
        if (mainHandStack.isEmpty()
                || !mainHandStack.getItem().builtInRegistryHolder().key().location().getNamespace().equals("tacz")) {
            return;
        }
        if (!gunRestricted(player)) return;
        for (int i = 0; i < 9; i++) {
            var stack = player.getInventory().getItem(i);
            if (stack.isEmpty() || !stack.getItem().builtInRegistryHolder().key().location().getNamespace().equals("tacz")) {
                player.getInventory().selected = i;
                break;
            }
        }
    }

    private static boolean gunRestricted(Player player) {
        return (player instanceof net.minecraft.server.level.ServerPlayer server
                && com.ruskserver.moveearth_addtional.s2.siege.PrisonerService.isMovementRestricted(server))
                || isPlayerDown(player);
    }

    private static void restrictGun(net.minecraft.world.entity.Entity shooter, Object event) {
        if (shooter instanceof Player player && event instanceof net.neoforged.bus.api.ICancellableEvent cancellable
                && gunRestricted(player)) cancellable.setCanceled(true);
    }

    @SubscribeEvent
    public static void onGunFire(GunFireEvent event) {
        restrictGun(event.getShooter(), event);
    }

    @SubscribeEvent
    public static void onGunShoot(GunShootEvent event) {
        restrictGun(event.getShooter(), event);
    }

    @SubscribeEvent
    public static void onGunMelee(GunMeleeEvent event) {
        restrictGun(event.getShooter(), event);
    }

    @SubscribeEvent
    public static void onPlayerInteract(PlayerInteractEvent.RightClickItem event) {
        if (event.getItemStack().getItem().builtInRegistryHolder().key().location().getNamespace().equals("tacz")) {
            restrictGun(event.getEntity(), event);
        }
    }
}
