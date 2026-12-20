package com.ruskserver.moveearth_addtional.mixin.client.compat;

import com.ruskserver.moveearth_addtional.compat.emi.MoveEarthRecipeTree;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Pseudo
@Mixin(targets = "dev.emi.emi.data.RecipeDefaults", remap = false)
abstract class EmiRecipeDefaultsMixin {
    @Inject(method = "bake", at = @At("RETURN"), require = 0)
    private void moveearth$fillRecipeTree(CallbackInfoReturnable<Map<EmiIngredient, EmiRecipe>> callback) {
        MoveEarthRecipeTree.fillMissingDefaults(callback.getReturnValue());
    }
}
