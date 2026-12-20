package com.ruskserver.moveearth_addtional.compat.emi;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.client.Minecraft;

import java.util.Comparator;
import java.util.Map;

public final class MoveEarthRecipeTree {
    private MoveEarthRecipeTree() {}

    public static void fillMissingDefaults(Map<EmiIngredient, EmiRecipe> defaults) {
        if (Minecraft.getInstance().level == null) return;
        EmiApi.getRecipeManager().getRecipes().stream()
                .filter(recipe -> recipe.getId() != null && owned(recipe.getId().getNamespace()))
                .filter(EmiRecipe::supportsRecipeTree)
                .sorted(Comparator.comparing((EmiRecipe recipe) -> recipe.getInputs().isEmpty())
                        .thenComparing(EmiRecipe::getId))
                .forEach(recipe -> {
                    for (EmiStack output : recipe.getOutputs()) {
                        if (output.isEmpty() || !owned(output.getId().getNamespace())) continue;
                        defaults.putIfAbsent(output, recipe);
                    }
                });
    }

    private static boolean owned(String namespace) {
        return Moveearth_addtional.MODID.equals(namespace);
    }
}
