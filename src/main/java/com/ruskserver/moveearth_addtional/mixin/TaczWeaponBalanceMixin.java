package com.ruskserver.moveearth_addtional.mixin;

import com.google.gson.JsonElement;
import com.ruskserver.moveearth_addtional.compat.tacz.TaczWeaponBalance;
import com.tacz.guns.resource.manager.CommonDataManager;
import com.tacz.guns.resource.network.DataType;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Map;

/** Runs before both JSON parsing and network-cache serialization, exclusively on server reloads. */
@Mixin(value = CommonDataManager.class, remap = false)
public abstract class TaczWeaponBalanceMixin {
    @Shadow @Final private DataType type;

    @ModifyVariable(method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false)
    private Map<ResourceLocation, JsonElement> moveearth$balanceBeforeParseAndSync(Map<ResourceLocation, JsonElement> resources) {
        return TaczWeaponBalance.apply(type.name(), resources);
    }
}
