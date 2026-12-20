package com.ruskserver.moveearth_addtional.region;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.ruskserver.moveearth_addtional.region.worldgen.RegionFeatureAudit;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Operator commands for the region resource system.
 *
 * <p>{@code probe} comes first and on purpose. The design's central bet is that
 * convention tags alone can name every ore in the pack, and that bet is only
 * worth making if it can be checked against the running server rather than
 * argued about. The dump goes to a file because the interesting part is the
 * list of things that failed to resolve, and chat truncates exactly the case
 * that matters.
 */
@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class RegionCommands {

    private RegionCommands() { }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("moveearth")
                .then(Commands.literal("region")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("probe")
                                .executes(context -> probe(context.getSource())))
                        .then(Commands.literal("features")
                                .executes(context -> features(context.getSource(), null))
                                .then(Commands.argument("biome", ResourceLocationArgument.id())
                                        .executes(context -> features(context.getSource(),
                                                ResourceLocationArgument.getId(context, "biome")))))
                        .then(Commands.literal("info")
                                .executes(context -> infoHere(context.getSource()))
                                .then(Commands.argument("x", IntegerArgumentType.integer())
                                        .then(Commands.argument("z", IntegerArgumentType.integer())
                                                .executes(context -> info(
                                                        context.getSource(),
                                                        IntegerArgumentType.getInteger(context, "x"),
                                                        IntegerArgumentType.getInteger(context, "z"))))))));
    }

    private static int features(CommandSourceStack source, ResourceLocation biome) {
        List<RegionFeatureAudit.Entry> entries = RegionFeatureAudit.run(source.getServer(), biome);
        if (entries.isEmpty()) {
            source.sendFailure(Component.literal(biome == null
                    ? "No biome carries an ore feature."
                    : "No such biome, or it has no ore features: " + biome));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("--- ore features "
                + (biome == null ? "(all biomes)" : "in " + biome) + " ---")
                .withStyle(ChatFormatting.AQUA), false);
        for (RegionFeatureAudit.Entry entry : entries) {
            String reason = entry.reason() == null ? "" : " - " + entry.reason();
            source.sendSuccess(() -> Component.literal(entry.featureId() + " / " + entry.material() + reason)
                    .withStyle(entry.suspectOre() && entry.reason() != null
                            ? ChatFormatting.YELLOW : ChatFormatting.GRAY), false);
        }
        return entries.size();
    }

    private static int infoHere(CommandSourceStack source) {
        var position = source.getPosition();
        return info(source, (int) Math.floor(position.x), (int) Math.floor(position.z));
    }

    private static int info(CommandSourceStack source, int x, int z) {
        if (SkyIslandDensity.isSky(source.getLevel())) {
            RegionSnapshot view = RegionViewService.build(source.getLevel(), x, z);
            if (!view.known()) {
                source.sendFailure(MoveEarthMessage.warning(Component.translatable(
                        "screen.moveearth_addtional.region.none")));
                return 0;
            }
            source.sendSuccess(() -> MoveEarthMessage.info(Component.translatable(
                    "message.moveearth_addtional.region.sky_info",
                    Component.translatable("message.moveearth_addtional.region.name", view.id()), x, z)), false);
            source.sendSuccess(() -> MoveEarthMessage.info(view.exclusives().isEmpty()
                    ? Component.translatable("screen.moveearth_addtional.region.no_plants")
                    : Component.translatable("screen.moveearth_addtional.region.plants_here",
                            RegionMaterialNames.list(view.exclusives()))), false);
            return 1;
        }
        source.sendFailure(MoveEarthMessage.warning(Component.translatable(
                "screen.moveearth_addtional.region.none")));
        return 0;
    }

    private static int probe(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        RegionProbe.Report report = RegionProbe.run(server);

        List<String> lines = format(report);
        Path path = server.getServerDirectory()
                .resolve("moveearth_region_probe-" + Util.getFilenameFormattedDateTime() + ".txt");
        try {
            Files.write(path, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            source.sendFailure(Component.literal("Could not write the probe dump: " + e.getMessage()));
            return 0;
        }

        long unresolved = report.unresolvedCount();
        source.sendSuccess(() -> Component.literal("--- region probe ---")
                .withStyle(ChatFormatting.AQUA), false);
        source.sendSuccess(() -> Component.literal("  ore features: " + report.oreFeatures().size()
                + ", named: " + report.resolvedCount()
                + ", unnamed: " + unresolved
                + ", conflicting tags: " + report.ambiguousCount()), false);
        source.sendSuccess(() -> Component.literal("  c:ores/* tags: " + report.oreTags().size()), false);
        source.sendSuccess(() -> Component.literal("  written to " + path)
                .withStyle(unresolved == 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW), false);
        return 1;
    }

    private static List<String> format(RegionProbe.Report report) {
        List<String> lines = new ArrayList<>();
        lines.add("# MoveEarth region probe");
        lines.add("# Facts read from the running server. Nothing here is configuration.");
        lines.add("");

        lines.add("## ore features in UNDERGROUND_ORES (" + report.oreFeatures().size() + ")");
        for (RegionProbe.OreFeature feature : report.oreFeatures()) {
            String material = feature.resolution().material()
                    .orElse("UNNAMED");
            lines.add("  " + feature.featureId() + "  -> " + material);
            lines.add("      blocks: " + String.join(", ", feature.blocks()));
            if (feature.resolution().material().isEmpty()) {
                lines.add("      c: tags: " + (feature.conventionTags().isEmpty()
                        ? "(none -- nothing to go on)"
                        : String.join(", ", feature.conventionTags())));
            }
            if (feature.resolution().ambiguous()) {
                lines.add("      CONFLICT: tags also suggest "
                        + String.join(", ", feature.resolution().candidates()));
            }
        }
        lines.add("");

        lines.add("## c:ores/* tags (" + report.oreTags().size() + ")");
        report.oreTags().forEach((tag, members) -> {
            lines.add("  " + tag);
            members.forEach(m -> lines.add("      " + m));
        });
        lines.add("");

        return lines;
    }
}
