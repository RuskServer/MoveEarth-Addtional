package com.ruskserver.moveearth_addtional.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ruskserver.moveearth_addtional.jobs.SkillEffects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Animal.class)
abstract class SkillBreedingMixin {
    @WrapOperation(method="mobInteract",at=@At(value="INVOKE",ordinal=0,
            target="Lnet/minecraft/world/entity/animal/Animal;usePlayerItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)V"),require=0)
    private void moveearth$feed(Animal animal,Player player,InteractionHand hand,ItemStack stack,Operation<Void> original) {
        if(player instanceof ServerPlayer p && SkillEffects.roll(p,16)) return;
        original.call(animal,player,hand,stack);
    }
}
