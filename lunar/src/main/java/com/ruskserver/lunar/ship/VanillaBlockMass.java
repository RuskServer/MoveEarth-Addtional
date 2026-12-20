package com.ruskserver.lunar.ship;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.GrowingPlantBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.material.MapColor;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Relative mass units calibrated to one oak plank block. */
final class VanillaBlockMass {
    private static final Map<Block, Profile> PROFILES = new ConcurrentHashMap<>();
    private static final Profile DEFAULT = new Profile(1, false);

    private VanillaBlockMass() {}

    static double of(BlockState state) {
        if (state.isAir() || state.getBlock() instanceof LiquidBlock) return 0;
        Profile profile = PROFILES.computeIfAbsent(state.getBlock(), VanillaBlockMass::profile);
        if (!profile.vanilla) return profile.mass;
        if (state.hasProperty(BlockStateProperties.SLAB_TYPE)
            && state.getValue(BlockStateProperties.SLAB_TYPE) == SlabType.DOUBLE) return profile.mass * 2;
        if (state.hasProperty(BlockStateProperties.LAYERS)) {
            return profile.mass * state.getValue(BlockStateProperties.LAYERS) / 8;
        }
        return profile.mass;
    }

    static boolean includesDecorations(BlockState state) {
        return PROFILES.computeIfAbsent(state.getBlock(), VanillaBlockMass::profile).vanilla;
    }

    private static Profile profile(Block block) {
        var id = BuiltInRegistries.BLOCK.getKey(block);
        if (!id.getNamespace().equals("minecraft")) return DEFAULT;
        String name = id.getPath();
        double mass = material(block, name) * form(name);
        return new Profile(mass, true);
    }

    private static double material(Block block, String name) {
        if (name.endsWith("_leaves") || name.equals("azalea") || name.equals("flowering_azalea")) return .22;
        if (name.endsWith("_wool") || name.endsWith("_carpet")) return .5;
        if (name.equals("snow") || name.equals("snow_block") || name.equals("powder_snow")) return .32;
        if (name.equals("ice") || name.endsWith("_ice")) return .92;
        if (name.contains("glass")) return 1.18;
        if (name.equals("gold_block") || name.equals("netherite_block")) return 4;
        if (name.equals("iron_block") || name.startsWith("iron_") || name.equals("chain")
            || name.endsWith("anvil") || name.equals("heavy_weighted_pressure_plate")) return 3.2;
        if (name.contains("copper") && !name.endsWith("_ore")) return 3;
        if (name.equals("diamond_block") || name.equals("emerald_block") || name.equals("lapis_block")
            || name.equals("amethyst_block") || name.equals("budding_amethyst")) return 2.35;
        if (name.contains("obsidian") || name.contains("deepslate") || name.contains("blackstone")
            || name.contains("basalt") || name.equals("bedrock")) return 2.45;
        if (name.contains("terracotta") || name.contains("brick") || name.endsWith("_concrete")
            || name.contains("quartz") || name.endsWith("_ore")) return 2;
        if (name.endsWith("_concrete_powder") || name.contains("sand") || name.endsWith("gravel")) {
            return name.contains("sandstone") ? 1.85 : 1.5;
        }

        String wood = name.startsWith("stripped_") ? name.substring("stripped_".length()) : name;
        double woodMass = woodMass(wood);
        if (woodMass > 0) {
            return name.endsWith("_log") || name.endsWith("_wood") || name.endsWith("_stem") || name.endsWith("_hyphae")
                ? woodMass * 1.15 : woodMass;
        }
        if (block instanceof BushBlock || block instanceof GrowingPlantBlock || name.equals("vine")
            || name.endsWith("_roots") || name.equals("bamboo") || name.endsWith("_bamboo")) return .10;
        if (name.equals("tnt") || name.endsWith("_bed")) return .7;
        if (name.equals("bookshelf") || name.equals("chiseled_bookshelf") || name.equals("barrel")
            || name.endsWith("chest") || name.endsWith("_shulker_box") || name.equals("shulker_box")) return .85;
        if (name.endsWith("furnace") || name.equals("smoker") || name.equals("dispenser")
            || name.equals("dropper") || name.equals("observer") || name.endsWith("piston")) return 1.85;

        MapColor color = block.defaultBlockState().getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        if (color == MapColor.STONE || color == MapColor.QUARTZ || color == MapColor.NETHER) return 2;
        if (color == MapColor.METAL) return 2.6;
        if (color == MapColor.DIRT || color == MapColor.CLAY || color == MapColor.PODZOL || color == MapColor.GRASS) return 1.45;
        if (color == MapColor.PLANT) return .25;
        if (color == MapColor.WOOD) return 1;
        return block.defaultBlockState().getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) == 0 ? .12 : 1;
    }

    private static double woodMass(String name) {
        if (name.startsWith("dark_oak_") || name.startsWith("mangrove_")) return 1.12;
        int separator = name.indexOf('_');
        if (separator < 0) return 0;
        return switch (name.substring(0, separator)) {
            case "spruce", "bamboo" -> .85;
            case "birch", "cherry" -> .95;
            case "oak", "jungle", "acacia" -> 1;
            case "crimson", "warped" -> 1.06;
            default -> 0;
        };
    }

    private static double form(String name) {
        if (name.endsWith("_slab")) return .5;
        if (name.endsWith("_stairs")) return .75;
        if (name.endsWith("_wall")) return .65;
        if (name.endsWith("_door") || name.endsWith("_trapdoor") || name.endsWith("_fence_gate")) return .23;
        if (name.endsWith("_fence")) return .36;
        if (name.endsWith("_sign") || name.endsWith("_carpet") || name.endsWith("_pane")
            || name.endsWith("_pressure_plate") || name.endsWith("_button") || name.equals("iron_bars")) return .10;
        return 1;
    }

    private record Profile(double mass, boolean vanilla) {}
}
