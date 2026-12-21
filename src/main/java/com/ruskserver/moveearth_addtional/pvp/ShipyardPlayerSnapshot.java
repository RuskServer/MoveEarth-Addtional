package com.ruskserver.moveearth_addtional.pvp;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;

/** Uses the existing inventory/Curios snapshot code without sharing PvP session storage. */
public final class ShipyardPlayerSnapshot {
    private ShipyardPlayerSnapshot() { }
    public static CompoundTag capture(ServerPlayer p) {
        var snapshot=new PvpPlayerSnapshot(p);
        if(PvpCuriosInventoryCompat.isAvailable()&&snapshot.curiosInventory==null)throw new IllegalStateException("Curios snapshot failed");
        CompoundTag tag=snapshot.save(p.registryAccess());
        CompoundTag abilities=new CompoundTag();p.getAbilities().addSaveData(abilities);tag.put("Abilities",abilities);
        return tag;
    }
    public static void isolateForAirMatch(ServerPlayer p, CompoundTag tag) {
        if (!PvpPlayerSnapshot.load(tag,p.registryAccess()).enterIsolatedState(p))
            throw new IllegalStateException("Could not isolate Curios");
        p.getInventory().clearContent();
        p.inventoryMenu.setCarried(net.minecraft.world.item.ItemStack.EMPTY);
        p.removeAllEffects();
        p.setGameMode(GameType.ADVENTURE);
        if (p.gameMode.getGameModeForPlayer() != GameType.ADVENTURE)
            throw new IllegalStateException("Adventure mode was denied");
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        p.inventoryMenu.broadcastChanges();
    }

    public static void isolate(ServerPlayer p,CompoundTag tag) {
        var snapshot=PvpPlayerSnapshot.load(tag,p.registryAccess());
        if(!snapshot.enterIsolatedState(p))throw new IllegalStateException("Could not isolate Curios");
        p.closeContainer();p.getInventory().clearContent();p.inventoryMenu.setCarried(net.minecraft.world.item.ItemStack.EMPTY);
        p.setGameMode(GameType.CREATIVE);
        if(!p.isCreative())throw new IllegalStateException("Design creative mode was denied");
        p.getAbilities().mayfly=true;p.getAbilities().flying=true;p.getAbilities().invulnerable=true;
        p.onUpdateAbilities();p.inventoryMenu.broadcastChanges();
    }
    public static void restore(ServerPlayer p,CompoundTag tag) {
        var snapshot=PvpPlayerSnapshot.load(tag,p.registryAccess());
        p.closeContainer();snapshot.restoreState(p);
        if(snapshot.curiosInventory!=null&&!snapshot.curiosInventory.equals(PvpCuriosInventoryCompat.capture(p)))
            throw new IllegalStateException("Curios restore not confirmed; retaining original snapshot");
        p.setGameMode(GameType.byId(tag.getInt("GameMode")));
        p.getAbilities().loadSaveData(tag.getCompound("Abilities"));p.onUpdateAbilities();
        var level=p.server.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(tag.getString("Dimension"))));
        if(level==null)level=p.server.overworld();
        double x=tag.getDouble("X"),y=tag.getDouble("Y"),z=tag.getDouble("Z");
        var pos=net.minecraft.core.BlockPos.containing(x,y,z);
        var destinationBounds=p.getBoundingBox().move(x-p.getX(),y-p.getY(),z-p.getZ());
        if(!level.noCollision(p,destinationBounds)){
            pos=level.getSharedSpawnPos();x=pos.getX()+.5;y=pos.getY();z=pos.getZ()+.5;
        }
        p.teleportTo(level,x,y,z,tag.getFloat("Yaw"),tag.getFloat("Pitch"));
    }
}
