package com.ruskserver.moveearth_addtional;

import com.mojang.logging.LogUtils;
import com.ruskserver.moveearth_addtional.config.RegionResourceConfig;
import com.ruskserver.moveearth_addtional.config.DelayedChunkCacheConfig;
import com.ruskserver.moveearth_addtional.config.S2TerritoryConfig;
import com.ruskserver.moveearth_addtional.config.DiscordBotConfig;
import com.ruskserver.moveearth_addtional.config.TipConfig;
import com.ruskserver.moveearth_addtional.config.MarketConfig;
import com.ruskserver.moveearth_addtional.config.LocalChatConfig;
import com.ruskserver.moveearth_addtional.config.DispatchConfig;
import com.ruskserver.moveearth_addtional.config.StartupClientConfig;
import com.ruskserver.moveearth_addtional.config.ConfigFileLayout;
import com.ruskserver.moveearth_addtional.compat.mekanism.MekanismCompat;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

@Mod(Moveearth_addtional.MODID)
public class Moveearth_addtional {
    public static final String MODID = "moveearth_addtional";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Moveearth_addtional(IEventBus modEventBus, ModContainer modContainer) {
        // Before any registerConfig: startup configs are read the moment they are registered.
        ConfigFileLayout.migrateGameDirectories(FMLPaths.CONFIGDIR.get(),
                        FMLPaths.GAMEDIR.get().resolve("defaultconfigs"))
                .forEach(line -> LOGGER.info("[MoveEarth] Config layout: {}", line));
        modContainer.registerConfig(ModConfig.Type.SERVER, com.ruskserver.moveearth_addtional.industry.WireSpan.SPEC, ConfigFileLayout.WORLD + "overhead-lines.toml");
        modContainer.registerConfig(ModConfig.Type.SERVER, com.ruskserver.moveearth_addtional.plant.PlantConfig.SPEC, ConfigFileLayout.WORLD + "mining-plants.toml");
        modContainer.registerConfig(ModConfig.Type.SERVER, com.ruskserver.moveearth_addtional.terrain.SkyMonsterSpawns.SPEC, ConfigFileLayout.WORLD + "sky-monsters.toml");
        com.ruskserver.moveearth_addtional.tracks.TrackRegistry.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.SERVER,
                com.ruskserver.moveearth_addtional.tracks.TrackConfig.SPEC, ConfigFileLayout.WORLD + "tracks.toml");
        modEventBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                event.enqueueWork(() -> {
                    com.ruskserver.moveearth_addtional.flight.ChainGunBlock.registerMass();
                    com.ruskserver.moveearth_addtional.flight.FlightControl.register();
                    com.ruskserver.lunar.api.LunarShips.registerBlockMass(new com.ruskserver.moveearth_addtional.compat.vehicle.LunarArmorMass());
                    com.ruskserver.lunar.api.LunarShips.registerBlockTool(com.ruskserver.moveearth_addtional.item.ModItems.BUILDERS_WAND.get());
                    com.ruskserver.lunar.api.LunarShips.registerBlockTool(com.ruskserver.moveearth_addtional.item.ModItems.WELDING_TOOL.get());
                    com.ruskserver.lunar.api.LunarShips.registerBlockTool(com.ruskserver.moveearth_addtional.item.ModItems.WOODEN_BRACE.get());
                    com.ruskserver.lunar.api.LunarShips.registerBlockTool(com.ruskserver.moveearth_addtional.item.ModItems.STEEL_BRACE.get());
                    com.ruskserver.lunar.api.LunarShips.registerBlockMass(com.ruskserver.moveearth_addtional.flight.BraceData.MASS);
                    if (net.neoforged.fml.ModList.get().isLoaded("framedblocks")) {
                        com.ruskserver.lunar.api.LunarShips.registerBlockMass(
                                new com.ruskserver.moveearth_addtional.compat.framedblocks.FramedCamoMass());
                    }
                }));
        if (FMLEnvironment.dist == Dist.DEDICATED_SERVER) {
            // Before registering: a startup config is loaded on the spot.
            modEventBus.addListener(net.neoforged.fml.event.config.ModConfigEvent.Loading.class,
                    DiscordBotConfig::restrictOwnerAccess);
            modEventBus.addListener(net.neoforged.fml.event.config.ModConfigEvent.Reloading.class,
                    DiscordBotConfig::restrictOwnerAccess);
            modContainer.registerConfig(
                    ModConfig.Type.STARTUP,
                    DiscordBotConfig.SPEC,
                    ConfigFileLayout.SERVER_OPS + "discord.toml"
            );
        }
        if (FMLEnvironment.dist == Dist.CLIENT) {
            modContainer.registerConfig(ModConfig.Type.CLIENT,
                    com.ruskserver.moveearth_addtional.client.upscale.UpscaleClientConfig.SPEC,
                    ConfigFileLayout.CLIENT + "upscale.toml");
            modContainer.registerConfig(ModConfig.Type.CLIENT,
                    com.ruskserver.moveearth_addtional.client.scope.ScopePipConfig.SPEC,
                    ConfigFileLayout.CLIENT + "scope-pip.toml");
            modContainer.registerConfig(
                    ModConfig.Type.CLIENT,
                    StartupClientConfig.SPEC,
                    ConfigFileLayout.CLIENT + "startup.toml"
            );
            modContainer.registerConfig(ModConfig.Type.CLIENT,
                    com.ruskserver.moveearth_addtional.terrainlod.TerrainLodConfig.CLIENT_SPEC,
                    ConfigFileLayout.CLIENT + "terrain-lod.toml");
        }
        modContainer.registerConfig(ModConfig.Type.SERVER,
                com.ruskserver.moveearth_addtional.terrainlod.TerrainLodConfig.SERVER_SPEC,
                ConfigFileLayout.WORLD + "terrain-lod.toml");
        modContainer.registerConfig(
                ModConfig.Type.SERVER,
                DelayedChunkCacheConfig.SPEC,
                ConfigFileLayout.WORLD + "dcc.toml"
        );
        modContainer.registerConfig(
                ModConfig.Type.SERVER,
                RegionResourceConfig.SPEC,
                ConfigFileLayout.WORLD + "regions.toml"
        );
        modContainer.registerConfig(
                ModConfig.Type.SERVER,
                com.ruskserver.moveearth_addtional.config.VehicleDensityConfig.SPEC,
                ConfigFileLayout.WORLD + "lunar-density.toml"
        );
        modContainer.registerConfig(
                ModConfig.Type.SERVER,
                S2TerritoryConfig.SPEC,
                ConfigFileLayout.WORLD + "s2-territory.toml"
        );
        modContainer.registerConfig(
                ModConfig.Type.SERVER,
                TipConfig.SPEC,
                ConfigFileLayout.WORLD + "tips.toml"
        );
        modContainer.registerConfig(ModConfig.Type.SERVER, MarketConfig.SPEC,
                ConfigFileLayout.WORLD + "market.toml");
        modContainer.registerConfig(ModConfig.Type.SERVER,
                com.ruskserver.moveearth_addtional.config.EconomyGuardConfig.SPEC,
                ConfigFileLayout.WORLD + "economy-guard.toml");
        modContainer.registerConfig(ModConfig.Type.SERVER, LocalChatConfig.SPEC,
                ConfigFileLayout.WORLD + "chat.toml");
        modContainer.registerConfig(ModConfig.Type.SERVER,
                com.ruskserver.moveearth_addtional.config.ScheduleConfig.SPEC,
                ConfigFileLayout.WORLD + "schedule.toml");
        modContainer.registerConfig(ModConfig.Type.SERVER,
                com.ruskserver.moveearth_addtional.nether.NetherGateConfig.SPEC,
                ConfigFileLayout.WORLD + "nether-gate.toml");
        modContainer.registerConfig(
                ModConfig.Type.SERVER,
                DispatchConfig.SPEC,
                ConfigFileLayout.WORLD + "recovery-dispatch.toml"
        );
        MekanismCompat.register(modContainer);

        if (net.neoforged.fml.ModList.get().isLoaded("yigd")) {
            if (net.neoforged.fml.ModList.get().isLoaded("corpse")) {
                throw new IllegalStateException("MoveEarth: do not load Corpse and YIGD together. "
                        + "Recover existing Corpse inventories before switching.");
            }
            com.ruskserver.moveearth_addtional.compat.yigd.YigdTerritoryCompat.register();
        }
        modContainer.registerConfig(ModConfig.Type.SERVER, com.ruskserver.moveearth_addtional.shipyard.ShipyardConfig.SPEC,
                ConfigFileLayout.WORLD + "shipyard.toml");
        com.ruskserver.moveearth_addtional.advancement.PlayerReviveAdvancementCompat.registerIfPresent();

        // Register Sounds
        ModSounds.SOUND_EVENTS.register(modEventBus);
        com.ruskserver.moveearth_addtional.flight.AmmoStoreMenu.register(modEventBus);
        com.ruskserver.moveearth_addtional.vault.VaultMenu.register(modEventBus);
        com.ruskserver.moveearth_addtional.industry.StoneAge.register(modEventBus);
        com.ruskserver.moveearth_addtional.industry.SteamAge.register(modEventBus);
        com.ruskserver.moveearth_addtional.terrain.MidMonument.register();
        com.ruskserver.moveearth_addtional.industry.Utilities.register(modEventBus);
        com.ruskserver.moveearth_addtional.industry.SteamOrdnance.register(modEventBus);
        com.ruskserver.moveearth_addtional.industry.EarlyElectricalAge.register(modEventBus);
        com.ruskserver.moveearth_addtional.advancement.ModCriteria.TRIGGERS.register(modEventBus);

        // Register Blocks, Items, BlockEntities, CreativeModeTabs
        com.ruskserver.moveearth_addtional.block.ModBlocks.BLOCKS.register(modEventBus);
        com.ruskserver.moveearth_addtional.nether.NetherGateRegistry.register(modEventBus);
        com.ruskserver.moveearth_addtional.item.ModItems.ITEMS.register(modEventBus);
        com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        com.ruskserver.moveearth_addtional.item.ModCreativeModeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        com.ruskserver.moveearth_addtional.entity.ModEntities.ENTITY_TYPES.register(modEventBus);

        com.ruskserver.moveearth_addtional.terrain.TerrainRegistration.register(modEventBus);
        com.ruskserver.moveearth_addtional.worldgen.WorldgenRegistration.register(modEventBus);
        com.ruskserver.moveearth_addtional.terrain.TerrainEvents.register();

        // Register Config
        modContainer.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, com.ruskserver.moveearth_addtional.oxygen.OxygenConfig.SPEC,
                ConfigFileLayout.WORLD + "oxygen.toml");
    }
}
