package com.ruskserver.moveearth_addtional.compat.tacz;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.crafting.GunSmithTableIngredient;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Replaces TaCZ's inexpensive workbench recipes with industrialized MoveEarth recipes. */
@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class TaczWorkbenchRecipeHandler {
    private TaczWorkbenchRecipeHandler() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        replaceWorkbenchRecipes(event.getServer().getRecipeManager());
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            replaceWorkbenchRecipes(event.getPlayerList().getServer().getRecipeManager());
        }
    }

    private static void replaceWorkbenchRecipes(RecipeManager recipeManager) {
        Set<String> loadedReplacementPaths = recipeManager.getRecipes().stream()
                .map(RecipeHolder::id)
                .filter(id -> Moveearth_addtional.MODID.equals(id.getNamespace()))
                .map(ResourceLocation::getPath)
                .collect(Collectors.toUnmodifiableSet());

        Map<ResourceLocation, RecipeHolder<?>> recipes = new LinkedHashMap<>();
        int removed = 0;
        int discounted = 0;
        for (RecipeHolder<?> holder : recipeManager.getRecipes()) {
            ResourceLocation id = holder.id();
            if (TaczWorkbenchRecipePolicy.isLegacyRecipe(id.getNamespace(), id.getPath())
                    && TaczWorkbenchRecipePolicy.isReplacementRecipe(
                    id.getPath(), Moveearth_addtional.MODID, id.getPath())
                    && loadedReplacementPaths.contains(id.getPath())) {
                removed++;
                continue;
            }
            if (id.getNamespace().equals("tacz") && id.getPath().startsWith("ammo/")
                    && loadedReplacementPaths.contains("ammo_ap/" + id.getPath().substring("ammo/".length()))
                    && holder.value() instanceof GunSmithTableRecipe recipe
                    && !(recipe instanceof StandardBatch)
                    && recipe.getOutput().getItem() instanceof IAmmo
                    && !FieldEquipment.ap(recipe.getOutput())) {
                recipes.put(id, new RecipeHolder<>(id, new StandardBatch(recipe)));
                discounted++;
            } else {
                recipes.put(id, holder);
            }
        }
        if (removed == 0 && discounted == 0) {
            return;
        }
        recipeManager.replaceRecipes(recipes.values());
        Moveearth_addtional.LOGGER.info(
                "Replaced {} TaCZ workbench recipes and discounted {} standard batches", removed, discounted);
    }

    // Mark only this in-memory recipe generation so a repeat sync cannot halve costs again.
    private static final class StandardBatch extends GunSmithTableRecipe {
        StandardBatch(GunSmithTableRecipe original) {
            super(original.getResult(), original.getInputs().stream()
                    .map(input -> new GunSmithTableIngredient(input.getIngredient(),
                            TaczWorkbenchRecipePolicy.standardCost(input.getCount())))
                    .toList());
        }
    }
}
