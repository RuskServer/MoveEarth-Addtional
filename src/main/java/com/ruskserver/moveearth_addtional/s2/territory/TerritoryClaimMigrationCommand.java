package com.ruskserver.moveearth_addtional.s2.territory;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class TerritoryClaimMigrationCommand {
    private TerritoryClaimMigrationCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("claimmigration")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("preview").executes(context -> preview(context.getSource())))
                .then(Commands.literal("apply").executes(context -> apply(context.getSource()))));
    }

    private static int apply(CommandSourceStack source) {
        var server = source.getServer();
        var result = TerritorySavedData.get(server).migrateChunkClaims(server);
        return TerritoryClaimCommands.reply(source, result);
    }

    private static int preview(CommandSourceStack source) {
        var server = source.getServer();
        var territories = TerritorySavedData.get(server);
        if (territories.usesChunkClaims())
            return TerritoryClaimCommands.reply(source, TerritorySavedData.ChunkClaimResult.ALREADY_MIGRATED);
        var rows = territories.previewClaimMigration(server);
        try {
            Path directory = Files.createDirectories(Path.of("logs", "claim-migration"));
            Path pending = Files.createTempFile(directory, "preview-", ".part");
            Path report = pending.resolveSibling(pending.getFileName().toString().replace(".part", ".tsv"));
            long matches;
            try {
                try (var writer = Files.newBufferedWriter(pending)) {
                    matches = writeReport(writer, source, territories, rows);
                }
                Files.move(pending, report);
            } finally {
                Files.deleteIfExists(pending);
            }
            source.sendSuccess(() -> MoveEarthMessage.success(Component.translatableWithFallback(
                    "message.moveearth_addtional.claimmigration.preview",
                    "領土移行の試算を出力しました。候補一致 %s件、要確認 %s件。レポート %s",
                    matches, rows.size() - matches, report.toString())), false);
            return 1;
        } catch (IOException exception) {
            Moveearth_addtional.LOGGER.warn("Could not write territory claim migration preview", exception);
            source.sendFailure(MoveEarthMessage.error(Component.translatableWithFallback(
                    "message.moveearth_addtional.claimmigration.write_failed",
                    "領土移行の試算を保存できませんでした。サーバーログを確認してください。")));
            return 0;
        }
    }

    private static long writeReport(BufferedWriter writer, CommandSourceStack source, TerritorySavedData territories,
                                    List<TerritoryClaimMigration.Row> rows) throws IOException {
        writer.write("dimension\tchunk_x\tchunk_z\tstatus\tlegacy_owner\tlegacy_core_at_y64"
                + "\tproposed_owner\tproposed_core\teffective_cores\treserved_cores\tvault_owners\n");
        long matches = 0;
        for (var row : rows) {
            var chunk = row.chunk();
            var center = new BlockPos(chunk.x() * 16 + 8, 64, chunk.z() * 16 + 8);
            var dimension = ResourceLocation.parse(chunk.dimension());
            var owner = territories.controllingNation(source.getServer(), dimension, center).orElse(null);
            var core = territories.controllingCore(source.getServer(), dimension, center)
                    .map(TerritorySavedData.CoreRecord::id).orElse(null);
            var proposed = row.proposed();
            String status = row.status().name();
            if (proposed != null) {
                if (proposed.nation().equals(owner) && proposed.core().equals(core)) matches++;
                else status = "LEGACY_MISMATCH";
            }
            writer.write(String.join("\t", chunk.dimension(), Integer.toString(chunk.x()),
                    Integer.toString(chunk.z()), status, Objects.toString(owner, ""), Objects.toString(core, ""),
                    proposed == null ? "" : proposed.nation().toString(), proposed == null ? "" : proposed.core().toString(),
                    claims(row.effective()), claims(row.reserved()),
                    row.vaultOwners().stream().map(Object::toString).sorted().collect(Collectors.joining(","))));
            writer.newLine();
        }
        return matches;
    }

    private static String claims(List<TerritoryClaimMigration.Claim> claims) {
        return claims.stream().map(claim -> claim.nation() + "/" + claim.core()).sorted()
                .collect(Collectors.joining(","));
    }
}
