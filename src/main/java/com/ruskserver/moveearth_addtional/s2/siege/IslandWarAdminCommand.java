package com.ruskserver.moveearth_addtional.s2.siege;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.ruskserver.moveearth_addtional.flight.FlightSeat;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import static com.ruskserver.moveearth_addtional.s2.siege.IslandWarService.text;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class IslandWarAdminCommand {
    private IslandWarAdminCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var root = Commands.literal("islandwar").requires(source -> source.hasPermission(2))
                .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
                .then(Commands.literal("influence").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 100))
                                .executes(ctx -> grant(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        IntegerArgumentType.getInteger(ctx, "amount"))))));
        for (boolean cancel : new boolean[]{false, true}) {
            root.then(Commands.literal(cancel ? "cancel" : "skip")
                    .then(Commands.argument("island", IntegerArgumentType.integer(1))
                            .suggests((ctx, builder) -> {
                                var state = EconomyLedgerSavedData.get(ctx.getSource().getServer()).islandWars();
                                for (var war : state.adminWars()) {
                                    if (!cancel && !IslandWarState.canSkip(IslandWarState.stage(war, state.opening()))) continue;
                                    String id = Integer.toString(war.getInt("Island"));
                                    if (id.startsWith(builder.getRemaining())) builder.suggest(id);
                                }
                                return builder.buildFuture();
                            })
                            .executes(ctx -> act(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "island"), cancel))));
        }
        root.then(Commands.literal("cleartruce")
                .then(Commands.argument("first", EntityArgument.player())
                .then(Commands.argument("second", EntityArgument.player()).executes(ctx ->
                        clearTruce(ctx.getSource(), EntityArgument.getPlayer(ctx, "first"),
                                EntityArgument.getPlayer(ctx, "second"))))));
        root.then(Commands.literal("carrier")
                .then(Commands.argument("island", IntegerArgumentType.integer(1))
                .then(Commands.argument("pilot", EntityArgument.player())
                .then(Commands.argument("enabled", BoolArgumentType.bool()).executes(ctx ->
                        carrier(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "island"),
                                EntityArgument.getPlayer(ctx, "pilot"), BoolArgumentType.getBool(ctx, "enabled")))))));
        event.getDispatcher().register(root);
    }

    private static int clearTruce(CommandSourceStack source, ServerPlayer first, ServerPlayer second) {
        var nations = NationSavedData.get(source.getServer());
        var a = nations.nationFor(first.getUUID()).orElse(null);
        var b = nations.nationFor(second.getUUID()).orElse(null);
        if (a == null || b == null || a.id().equals(b.id())) {
            source.sendFailure(MoveEarthMessage.error(net.minecraft.network.chat.Component.translatableWithFallback(
                    "screen.moveearth_addtional.island_war.truce_pair", "異なる国家のプレイヤーを1人ずつ指定してください。")));
            return 0;
        }
        var sieges = SiegeSavedData.get(source.getServer());
        boolean removed = sieges.endPeaceTruce(a.id(), b.id());
        boolean pact = sieges.isPeaceTruceActive(a.id(), b.id());
        var message = net.minecraft.network.chat.Component.translatableWithFallback(
                "screen.moveearth_addtional.island_war." + (removed ? "truce_removed" : "truce_missing"),
                removed ? "%s と %s の停戦を解除しました。" : "%s と %s の間に解除できる停戦はありません。",
                a.name(), b.name());
        if (pact) message.append(net.minecraft.network.chat.Component.translatableWithFallback(
                "screen.moveearth_addtional.island_war.truce_pact", " 不可侵条約は引き続き有効です。"));
        if (!removed) {
            source.sendFailure(MoveEarthMessage.error(message));
            return 0;
        }
        source.sendSuccess(() -> MoveEarthMessage.success(message), true);
        return 1;
    }

    private static int carrier(CommandSourceStack source, int island, ServerPlayer pilot, boolean enabled) {
        var server = source.getServer();
        var ledger = EconomyLedgerSavedData.get(server);
        var state = ledger.islandWars();
        var wars = state.adminWars().stream().filter(w -> w.getInt("Island") == island
                && IslandWarState.stage(w, state.opening()) == IslandWarState.Stage.FIGHTING).toList();
        if (wars.size() != 1) {
            source.sendFailure(MoveEarthMessage.error(text("admin_missing")));
            return 0;
        }
        var war = wars.getFirst();
        var ship = pilot.getVehicle() instanceof FlightSeat seat ? seat.shipId() : null;
        var core = ship == null ? null : VehicleSavedData.get(server).onBody(pilot.level().dimension().location(), ship).orElse(null);
        if (pilot.serverLevel() != server.overworld() || core == null || core.health() <= 0
                || !NationSavedData.get(server).nationIdFor(pilot.getUUID()).filter(core.nationId()::equals).isPresent()
                || !IslandWarState.markCarrier(war, core.nationId(), ship, core.id(), enabled)) {
            source.sendFailure(MoveEarthMessage.error(text("carrier_invalid")));
            return 0;
        }
        ledger.setDirty();
        source.sendSuccess(() -> MoveEarthMessage.success(text(enabled ? "carrier_on" : "carrier_off",
                pilot.getDisplayName(), island)), true);
        return 1;
    }

    private static int list(CommandSourceStack source) {
        var state = EconomyLedgerSavedData.get(source.getServer()).islandWars();
        var nations = NationSavedData.get(source.getServer());
        var wars = state.adminWars();
        if (wars.isEmpty()) source.sendSuccess(() -> MoveEarthMessage.info(text("admin_missing")), false);
        for (var war : wars) {
            var attacker = nations.nation(war.getUUID("Attacker")).map(NationSavedData.Nation::name).orElse("—");
            var defender = nations.nation(war.getUUID("Defender")).map(NationSavedData.Nation::name).orElse("—");
            source.sendSuccess(() -> MoveEarthMessage.info(text("admin_row", war.getInt("Island"), attacker,
                    defender, text("stage_" + IslandWarState.stage(war, state.opening()).name().toLowerCase(java.util.Locale.ROOT)))), false);
        }
        return wars.size();
    }

    private static int act(CommandSourceStack source, int island, boolean cancel) {
        String error = IslandWarService.adminAction(source.getServer(), island, cancel);
        if (!error.isEmpty()) {
            source.sendFailure(MoveEarthMessage.error(text(error)));
            return 0;
        }
        source.sendSuccess(() -> MoveEarthMessage.success(text(cancel ? "admin_cancelled" : "battle_begin", island)), true);
        return 1;
    }

    private static int grant(CommandSourceStack source, ServerPlayer player, int amount) {
        var nation = NationSavedData.get(source.getServer()).nationFor(player.getUUID()).orElse(null);
        if (nation == null) {
            source.sendFailure(MoveEarthMessage.error(text("admin_no_nation")));
            return 0;
        }
        var ledger = EconomyLedgerSavedData.get(source.getServer());
        int added = ledger.islandWars().grantInfluence(nation.id(), amount);
        if (added > 0) ledger.setDirty();
        int total = ledger.islandWars().influence(nation.id());
        source.sendSuccess(() -> MoveEarthMessage.success(text("admin_granted", nation.name(), added, total)), true);
        return added;
    }
}
