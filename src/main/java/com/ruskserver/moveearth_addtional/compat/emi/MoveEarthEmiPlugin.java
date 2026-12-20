package com.ruskserver.moveearth_addtional.compat.emi;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.compat.viewer.HiddenIngredientPolicy;
import com.ruskserver.moveearth_addtional.flight.AmmunitionDesign;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import com.ruskserver.moveearth_addtional.industry.CokeOvenEntity;
import com.ruskserver.moveearth_addtional.industry.OrdnanceEntity;
import com.ruskserver.moveearth_addtional.industry.SteamOrdnance;
import com.ruskserver.moveearth_addtional.industry.SteamAge;
import com.ruskserver.moveearth_addtional.industry.SteamComplex;
import com.ruskserver.moveearth_addtional.industry.SteamMachineEntity;
import com.ruskserver.moveearth_addtional.industry.SteamProcessing;
import com.ruskserver.moveearth_addtional.industry.StoneAge;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.ruskserver.moveearth_addtional.nether.KineticWork;
import com.ruskserver.moveearth_addtional.nether.NetherGateConfig;
import com.ruskserver.moveearth_addtional.nether.NetherGateRegistry;
import com.ruskserver.moveearth_addtional.plant.PlantConfig;
import com.ruskserver.moveearth_addtional.plant.PlantService;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiInitRegistry;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.Comparison;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluids;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;

@EmiEntrypoint
public final class MoveEarthEmiPlugin implements EmiPlugin {
    @Override public void initialize(EmiInitRegistry registry) {
        registry.addIngredientSerializer(AssemblyStack.class, AssemblyStack.SERIALIZER);
        registry.addIngredientSerializer(SteamEmiStack.class, SteamEmiStack.SERIALIZER);
    }

    @Override public void register(EmiRegistry registry) {
        registry.addGenericExclusionArea((screen, exclude) -> {
            if (screen instanceof com.ruskserver.moveearth_addtional.client.SteamModuleScreen<?> steam) {
                var area = steam.moduleArea();
                exclude.accept(new dev.emi.emi.api.widget.Bounds(area.x(), area.y(), area.width(), area.height()));
            }
        });
        registry.removeEmiStacks(stack -> HiddenIngredientPolicy.isHidden(
                stack.getId().getNamespace(), stack.getId().getPath()));
        var assembly = category(registry, "assembly", ModItems.MAINTENANCE_WRENCH.get(), false);
        for (var guide : AssemblyStack.guides()) {
            var stack = new AssemblyStack(guide);
            registry.addEmiStack(stack);
            registry.addRecipe(new AssemblyRecipe(assembly, stack));
        }
        registerStoneAge(registry);
        registerSteamAge(registry);
        registerOrdnance(registry, false, AmmunitionDesign.DEFAULT.blueprint());
        registerOrdnance(registry, true, CannonDesign.DEFAULT.blueprint());
        registerNether(registry);
        registerPlantOutputs(registry);
        var warehouse = category(registry, "warehouse_reward", ModItems.PRECISION_FIRING_ASSEMBLY.get(), false);
        registry.addRecipe(new WarehouseEmiRecipe(warehouse));
    }

    private static void registerStoneAge(EmiRegistry registry) {
        var pan = EmiStack.of(item("wooden_washing_pan"));
        var washing = category(registry, "washing_pan", item("wooden_washing_pan"), true);
        registry.addRecipe(new ProcessEmiRecipe(washing, "stone_age/wash_gravel",
                List.of(EmiStack.of(Items.GRAVEL, StoneAge.GRAVEL_PER_WASH)),
                List.of(pan), List.of(EmiStack.of(item("tin_dust"))),
                List.of(text("washing_pan.water")), false));

        var firebox = item("coke_oven_firebox");
        var oven = category(registry, "coke_oven", firebox, true);
        var casing = item("coke_oven_casing");
        var chimney = item("coke_oven_exhaust");
        registry.addWorkstation(oven, EmiStack.of(casing));
        registry.addWorkstation(oven, EmiStack.of(chimney));
        var station = AssemblyStack.ofGuide("coke_oven");
        registry.addWorkstation(oven, station);
        registry.addRecipe(IndustryEmiRecipe.batchOven(oven, "stone_age/coke",
                List.of(EmiStack.of(Items.COAL, CokeOvenEntity.COAL_PER_BATCH),
                        EmiStack.of(Items.CHARCOAL, CokeOvenEntity.CHARCOAL_PER_BATCH)),
                List.of(station),
                EmiStack.of(StoneAge.COKE.get(), CokeOvenEntity.COKE_PER_BATCH),
                List.of(text("coke_oven.structure")),
                CokeOvenEntity.BATCH_TICKS));
    }

    private static void registerSteamAge(EmiRegistry registry) {
        var firebox = item("primitive_blast_furnace_firebox");
        var furnace = category(registry, "primitive_blast_furnace", firebox, true);
        var casing = item("primitive_blast_furnace_casing");
        var charge = item("primitive_blast_furnace_charge");
        registry.addWorkstation(furnace, EmiStack.of(casing));
        registry.addWorkstation(furnace, EmiStack.of(charge));
        var station = AssemblyStack.ofGuide("primitive_blast_furnace");
        registry.addWorkstation(furnace, station);
        registry.addRecipe(IndustryEmiRecipe.batchOven(furnace, "steam/steel",
                List.of(EmiStack.of(Items.IRON_INGOT, CokeOvenEntity.IRON_PER_BATCH),
                        EmiStack.of(StoneAge.COKE.get(), CokeOvenEntity.COKE_PER_STEEL_BATCH)),
                List.of(station),
                EmiStack.of(item("steel_ingot"), CokeOvenEntity.STEEL_PER_BATCH),
                List.of(text("blast_furnace.structure")),
                CokeOvenEntity.STEEL_BATCH_TICKS));


        var categories = new EnumMap<SteamAge.Kind, EmiRecipeCategory>(SteamAge.Kind.class);
        SteamAge.MACHINES.forEach((kind, block) -> categories.put(kind,
                category(registry, block.getId().getPath(), block.get().asItem(), true)));
        var boiler = categories.get(SteamAge.Kind.BOILER);
        var boilerStack = EmiStack.of(SteamAge.MACHINES.get(SteamAge.Kind.BOILER).get());
        for (var fuel : List.of(Items.COAL, Items.CHARCOAL, StoneAge.COKE.get())) {
            int ticks = SteamProcessing.fuelTicks(fuel.getDefaultInstance());
            int steam = ticks * SteamMachineEntity.STEAM_PER_WATER;
            registry.addRecipe(IndustryEmiRecipe.steam(boiler,
                    "steam/boiler/" + BuiltInRegistries.ITEM.getKey(fuel).getPath(), SteamAge.Kind.BOILER,
                    List.of(EmiStack.of(fuel), EmiStack.of(Fluids.WATER, ticks)), boilerStack,
                    new SteamEmiStack(steam),
                    List.of(text("steam_boiler.pipes")), ticks, ticks));
        }

        registry.addEmiStack(new SteamEmiStack(1));
        var complexCategories = new EnumMap<SteamComplex, EmiRecipeCategory>(SteamComplex.class);
        for (var type : SteamComplex.values()) {
            var complexStation = AssemblyStack.ofGuide("complex_" + type.id());
            var category = new EmiRecipeCategory(id("complex_" + type.id()), complexStation) {
                @Override public Component getName() { return type.title(); }
            };
            complexCategories.put(type, category);
            registry.addCategory(category);
            registry.addWorkstation(category, complexStation);
        }
        var batches=new ArrayList<>(SteamComplex.recipes());
        for(var recipe:SteamProcessing.recipes())batches.add(new SteamComplex.Batch(null,recipe,null));
        for (var batch : batches) {
            var process=batch.process();
            var inputs = new ArrayList<EmiIngredient>();
            for (var input : process.inputs()) inputs.add(EmiStack.of(input.item(), input.count()));
            inputs.add(new SteamEmiStack((long) process.ticks() * process.steamPerTick()));
            var notes = new ArrayList<Component>();
            if (process.water() > 0) inputs.add(EmiStack.of(Fluids.WATER, process.water()));
            if(batch.type()!=null){
                var t=batch.type();
                notes.add(t.title());
                notes.add(Component.translatable("industrial.moveearth_addtional.complex.layout", t.size, t.frames()));
                for(var k:t.machines)notes.add(SteamAge.MACHINES.get(k).get().getName());
            }
            var equipment = batch.type() == null ? EmiStack.of(SteamAge.MACHINES.get(process.kind()).get())
                    : AssemblyStack.ofGuide("complex_" + batch.type().id());
            var recipe=IndustryEmiRecipe.steam(batch.type() == null ? categories.get(process.kind()) : complexCategories.get(batch.type()), "steam/" + process.id(),
                    process.kind(), inputs, equipment,
                    EmiStack.of(process.output()), notes, process.ticks(), process.water());
            if(batch.bonus()!=null)recipe.withBonus(EmiStack.of(batch.bonus()));
            registry.addRecipe(recipe);
        }
    }

    private static void registerOrdnance(EmiRegistry registry, boolean forge, ItemStack blueprint) {
        String tablePath = forge ? "cannon_design_table" : "ammunition_design_table";
        String machinePath = forge ? "steam_cannon_fabricator" : "steam_ammunition_press";
        var table = item(tablePath);
        var machine = item(machinePath);
        var job = OrdnanceEntity.Job.read(blueprint, forge);
        var result = job.product();
        registry.setDefaultComparison(EmiStack.of(blueprint), Comparison.compareComponents());
        registry.setDefaultComparison(EmiStack.of(result), Comparison.compareComponents());

        var designCategory = category(registry, tablePath, table, true);
        var design = EmiStack.of(blueprint);
        registry.addRecipe(new ProcessEmiRecipe(designCategory, "design/" + tablePath,
                List.of(), List.of(EmiStack.of(table)), List.of(design), List.of(text("ordnance.initial_design")), false));

        var productionCategory = category(registry, machinePath, machine, true);
        var station = AssemblyStack.ofGuide(machinePath);
        registry.addWorkstation(productionCategory, station);
        var inputs = new ArrayList<EmiIngredient>();
        for (int port = 0; port < SteamOrdnance.materialPorts(forge); port++) {
            var material = OrdnanceEntity.materialIcon(forge, port);
            material.setCount(job.cost().required(port));
            inputs.add(EmiStack.of(material));
        }
        inputs.add(new SteamEmiStack((long) job.ticks() * job.steamPerTick()));
        var output = EmiStack.of(result);
        if (forge) output.setChance(1f / OrdnanceEntity.CANNON_SUCCESS_DENOMINATOR);
        registry.addRecipe(new ProcessEmiRecipe(productionCategory, "production/" + machinePath, inputs,
                List.of(design, station), List.of(output),
                List.of(text("ordnance.initial_design")), false,
                new RecipeHover.Batch(job.ticks(), (long) job.ticks() * job.steamPerTick(), false, 0, output.getChance())));
    }

    private static void registerNether(EmiRegistry registry) {
        var values = NetherGateConfig.display();
        var gate = NetherGateRegistry.GATE_GENERATOR_ITEM.get();
        var refiner = NetherGateRegistry.BLAZE_ROD_REFINER_ITEM.get();
        var gateCategory = category(registry, "nether_gate", gate, true);
        var refining = category(registry, "blaze_rod_refining", refiner, true);
        if (values.shards() > 0) {
            registry.addRecipe(new ProcessEmiRecipe(gateCategory, "nether/gate", List.of(), List.of(EmiStack.of(gate)),
                    List.of(EmiStack.of(NetherGateRegistry.NETHER_SHARD.get(), values.shards())),
                    List.of(text("nether_gate.charge", Math.ceilDiv(values.gateMinRpm(), 16),
                                    fullSignalMinutes(values.chargeMinutes())),
                            text("nether_gate.fight", values.waves(), decimal(values.fightSeconds() / 60.0)),
                            text("nether_gate.players"), text("nether_gate.territory")), false));
        }
        registry.addRecipe(new ProcessEmiRecipe(refining, "nether/refine_blaze_rod",
                List.of(EmiStack.of(Items.STICK), EmiStack.of(NetherGateRegistry.NETHER_SHARD.get())),
                List.of(EmiStack.of(refiner)), List.of(EmiStack.of(Items.BLAZE_ROD)),
                List.of(text("blaze_rod_refining.power", Math.ceilDiv(values.refinerMinRpm(), 16)),
                        text("blaze_rod_refining.time", fullSignalMinutes(values.refinerMinutes())),
                        text("blaze_rod_refining.heat")), true));
    }

    private static void registerPlantOutputs(EmiRegistry registry) {
        if (PlantConfig.SPEC.isLoaded() && !PlantConfig.ENABLED.get()) return;
        var plants = category(registry, "mining_plant", Items.MINECART, false);
        PlantService.resourceItems().values().stream().distinct().sorted().forEach(resource -> {
            var output = EmiStack.of(BuiltInRegistries.ITEM.get(resource));
            registry.addRecipe(new ProcessEmiRecipe(plants, "mining_plant/" + resource.getNamespace() + "/" + resource.getPath(),
                    List.of(), List.of(), List.of(output), List.of(text("mining_plant.delivery")), false));
        });
    }

    private static EmiRecipeCategory category(EmiRegistry registry, String path, ItemLike icon, boolean workstation) {
        var stack = EmiStack.of(icon);
        var category = new EmiRecipeCategory(id(path), stack);
        registry.addCategory(category);
        if (workstation) registry.addWorkstation(category, stack);
        return category;
    }

    private static String fullSignalMinutes(double minutes) {
        return decimal(KineticWork.minutesAt(15 * 16, KineticWork.required(minutes)));
    }

    static String decimal(double number) {
        var format = NumberFormat.getNumberInstance(Locale.ROOT);
        format.setMaximumFractionDigits(2);
        return format.format(number);
    }

    private static Item item(String path) {
        return BuiltInRegistries.ITEM.get(id(path));
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, path);
    }

    static Component text(String path, Object... arguments) {
        return Component.translatable("gui.moveearth_addtional.emi." + path, arguments);
    }
}
