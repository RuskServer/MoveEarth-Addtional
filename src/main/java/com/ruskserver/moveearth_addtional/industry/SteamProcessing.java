package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.*;

/** バッチ単位で材料と出力を精算する。装填位置は画面にも表示する。 */
public final class SteamProcessing {
    public static final int STEAM_BUFFER_TICKS = 40;
    public record Input(Item item, int count) {}
    public record Process(String id, SteamAge.Kind kind, List<Input> inputs, Item result, int count,
                          int ticks, int steamPerTick, int water) {
        public boolean matches(Container inventory) {
            for (int i = 0; i < inputs.size(); i++) {
                Input input = inputs.get(i);
                if (!inventory.getItem(i).is(input.item()) || inventory.getItem(i).getCount() < input.count()) return false;
            }
            return true;
        }
        public ItemStack output() { return new ItemStack(result, count); }
    }
    static Item item(ResourceLocation id) {
        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == Items.AIR) throw new IllegalStateException("Missing steam processing item " + id);
        return item;
    }
    static Item own(String path) {
        return item(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, path));
    }
    private static final class Catalog {
        static final List<Process> RECIPES = build();
        static final Map<SteamAge.Kind, Integer> STEAM_SCALES = steamScales();
    }
    public static List<Process> recipes() { return Catalog.RECIPES; }
    public static int steamGaugeMaximum(SteamAge.Kind kind) {
        return Catalog.STEAM_SCALES.getOrDefault(kind, SteamMachineEntity.STEAM_CAPACITY);
    }
    private static Map<SteamAge.Kind, Integer> steamScales() {
        var scales = new EnumMap<SteamAge.Kind, Integer>(SteamAge.Kind.class);
        for (Process process : Catalog.RECIPES) {
            scales.merge(process.kind(), process.steamPerTick() * STEAM_BUFFER_TICKS, Math::max);
        }
        return scales;
    }
    private static List<Process> build() {
        var recipes = new ArrayList<Process>();
        for (IndustrialOre ore : IndustrialOre.values()) {
            String metal = ore.material();
            Item dirty = own(ore.dirtyDust());
            recipes.add(single(metal + "_crushing", SteamAge.Kind.CRUSHER, item(ore.rawItem()), 1, dirty, 2, 400, 4, 0));
            if (ore.hasOreBlocks()) {
                for (String oreBlock : List.of(metal + "_ore", "deepslate_" + metal + "_ore")) {
                    recipes.add(single(oreBlock + "_crushing", SteamAge.Kind.CRUSHER,
                            item(ResourceLocation.withDefaultNamespace(oreBlock)), 1, dirty, 2, 400, 4, 0));
                }
            }
            recipes.add(single(metal + "_washing", SteamAge.Kind.WASHER, dirty, 1, own(ore.dust()), 1, 100, 2, 250));
        }
        recipes.add(single("stone_gravel", SteamAge.Kind.CRUSHER, Items.COBBLESTONE, 1, Items.GRAVEL, 1, 200, 4, 0));
        recipes.add(single("stone_gravel_smooth", SteamAge.Kind.CRUSHER, Items.STONE, 1, Items.GRAVEL, 1, 200, 4, 0));
        recipes.add(new Process("bronze_mixing", SteamAge.Kind.MIXER,
                List.of(new Input(own("copper_dust"), 3), new Input(own("tin_dust"), 1)), own("bronze_dust"), 4, 160, 5, 0));
        recipes.add(single("bronze_smelting", SteamAge.Kind.ALLOY_SMELTER, own("bronze_dust"), 2, own("bronze_ingot"), 3, 300, 7, 0));
        for (String metal : List.of("iron", "copper", "bronze", "steel")) {
            Item ingot = switch (metal) {
                case "bronze", "steel" -> own(metal + "_ingot");
                default -> item(ResourceLocation.withDefaultNamespace(metal + "_ingot"));
            };
            int ticks = metal.equals("steel") ? 288 : 240;
            recipes.add(single(metal + "_compressing", SteamAge.Kind.COMPRESSOR, ingot, 1, own(metal + "_plate"), 1, ticks, 7, 0));
        }
        recipes.add(single("formed_shell_blank", SteamAge.Kind.COMPRESSOR, own("bronze_plate"), 2,
                own("formed_shell_blank"), 4, 432, 7, 0));
        recipes.add(new Process("rubber_sheet", SteamAge.Kind.MIXER,
                List.of(new Input(own("raw_resin"), 2),new Input(own("plant_oil"),1)),
                own("rubber_sheet"), 2, 360, 6, 0));
        recipes.add(new Process("compressed_charge", SteamAge.Kind.MIXER,
                List.of(new Input(own("coke"), 2), new Input(Items.PAPER, 1)),
                own("compressed_charge"), 2, 432, 7, 0));
        recipes.add(single("barrel_steel_tube", SteamAge.Kind.COMPRESSOR, own("steel_plate"), 2,
                own("barrel_steel_tube"), 1, 576, 8, 0));
        recipes.add(new Process("crude_solid_fuel", SteamAge.Kind.FUEL_FILLER,
                List.of(new Input(own("ship_booster_fuel"), 1), new Input(Items.GUNPOWDER, 1)),
                own("charged_booster_fuel"), 1, 400, 6, 0));
        return List.copyOf(recipes);
    }
    private static Process single(String id, SteamAge.Kind kind, Item input, int inputCount, Item result,
                                  int count, int ticks, int steam, int water) {
        return new Process(id, kind, List.of(new Input(input, inputCount)), result, count, ticks, steam, water);
    }
    public static boolean accepts(SteamAge.Kind kind, int slot, ItemStack stack) {
        if (slot == 2) return kind == SteamAge.Kind.WASHER && stack.is(Items.WATER_BUCKET);
        if (kind == SteamAge.Kind.BOILER) return slot == 1 ? stack.is(Items.WATER_BUCKET) : slot == 0 && fuelTicks(stack) > 0;
        return recipes().stream().anyMatch(recipe -> recipe.kind() == kind && slot < recipe.inputs().size()
                && stack.is(recipe.inputs().get(slot).item()));
    }
    public static int fuelTicks(ItemStack stack) {
        if (stack.is(StoneAge.COKE.get())) return 3200;
        if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL)) return 1600;
        return 0;
    }
    private SteamProcessing() {}
}
