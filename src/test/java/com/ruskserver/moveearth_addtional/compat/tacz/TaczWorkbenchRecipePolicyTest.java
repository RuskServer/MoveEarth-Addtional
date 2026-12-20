package com.ruskserver.moveearth_addtional.compat.tacz;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaczWorkbenchRecipePolicyTest {
    @Test
    void standardBatchesRoundEachInputUp() {
        assertEquals(1, TaczWorkbenchRecipePolicy.standardCost(1));
        assertEquals(1, TaczWorkbenchRecipePolicy.standardCost(2));
        assertEquals(5, TaczWorkbenchRecipePolicy.standardCost(10));
        assertEquals(13, TaczWorkbenchRecipePolicy.standardCost(25));
    }

    @Test
    void identifiesOnlyTheThreeOriginalWorkbenchRecipes() {
        assertTrue(TaczWorkbenchRecipePolicy.isLegacyRecipe("tacz", "gun_smith_table"));
        assertTrue(TaczWorkbenchRecipePolicy.isLegacyRecipe("tacz", "ammo_workbench"));
        assertTrue(TaczWorkbenchRecipePolicy.isLegacyRecipe("tacz", "attachment_workbench"));
        assertFalse(TaczWorkbenchRecipePolicy.isLegacyRecipe("tacz", "iron_ammo_box"));
        assertFalse(TaczWorkbenchRecipePolicy.isLegacyRecipe("other", "gun_smith_table"));
    }

    @Test
    void pairsEachLegacyRecipeWithItsMoveEarthReplacement() {
        assertTrue(TaczWorkbenchRecipePolicy.isReplacementRecipe(
                "ammo_workbench", "moveearth_addtional", "ammo_workbench"));
        assertFalse(TaczWorkbenchRecipePolicy.isReplacementRecipe(
                "ammo_workbench", "moveearth_addtional", "attachment_workbench"));
        assertFalse(TaczWorkbenchRecipePolicy.isReplacementRecipe(
                "ammo_workbench", "tacz", "ammo_workbench"));
    }
}
