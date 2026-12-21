package com.ruskserver.moveearth_addtional.command;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.NationUpkeepService;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.UUID;

/** Operator-only ledger diagnostics for pre-opening economy tests. */
@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class EconomyAdminCommand {
    private EconomyAdminCommand() { }

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("moveeartheconomy")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("treasurybypass")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> depositBypass(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), true))
                                .then(Commands.argument("enabled", BoolArgumentType.bool())
                                        .executes(ctx -> depositBypass(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                BoolArgumentType.getBool(ctx, "enabled"))))))
                .then(Commands.literal("cleardebt")
                        .executes(context -> clearOwnDebt(context.getSource()))
                        .then(Commands.argument("nation", StringArgumentType.greedyString())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        NationSavedData.get(context.getSource().getServer()).nations().values().stream()
                                                .flatMap(nation -> java.util.stream.Stream.of(nation.name(), nation.tag(), nation.id().toString())), builder))
                                .executes(context -> clearDebt(context.getSource(), StringArgumentType.getString(context, "nation")))))
                .then(Commands.literal("balance")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> {
                                    ServerPlayer target = EntityArgument.getPlayer(context, "player");
                                    long balance = EconomyLedgerSavedData.get(context.getSource().getServer())
                                            .balance(EconomyLedgerSavedData.Account.player(target.getUUID()));
                                    context.getSource().sendSuccess(() -> MoveEarthMessage.info(
                                            target.getScoreboardName() + ": " + balance), false);
                                    return 1;
                                })))
                .then(Commands.literal("grant")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", LongArgumentType.longArg(1L, 1_000_000L))
                                        .executes(context -> {
                                            ServerPlayer target = EntityArgument.getPlayer(context, "player");
                                            long amount = LongArgumentType.getLong(context, "amount");
                                            UUID txId = UUID.randomUUID();
                                            var result = EconomyLedgerSavedData.get(context.getSource().getServer())
                                                    .transfer(txId, null,
                                                            EconomyLedgerSavedData.Account.player(target.getUUID()),
                                                            amount, "admin_grant");
                                            if (result != EconomyLedgerSavedData.Result.APPLIED) return 0;
                                            Moveearth_addtional.LOGGER.info("Economy admin grant: actor={} target={} amount={} tx={}",
                                                    context.getSource().getTextName(), target.getUUID(), amount, txId);
                                            context.getSource().sendSuccess(() -> MoveEarthMessage.success(
                                                    target.getScoreboardName() + " に " + amount + " を付与しました"), true);
                                            return 1;
                                        })))));
    }
    private static int depositBypass(CommandSourceStack source, ServerPlayer player, boolean enabled) {
        NationUpkeepService.setDepositBypass(player, enabled);
        Moveearth_addtional.LOGGER.info("Treasury deposit bypass: actor={} target={} enabled={}",
                source.getTextName(), player.getUUID(), enabled);
        var message = MoveEarthMessage.info(Component.translatableWithFallback(
                "command.moveearth_addtional.economy.treasurybypass." + (enabled ? "on" : "off"),
                enabled ? "%s の国庫入金上限をログアウトまで解除しました。" : "%s の国庫入金上限を通常設定に戻しました。",
                player.getScoreboardName()));
        source.sendSuccess(() -> message, true);
        if (source.getEntity() != player) player.sendSystemMessage(message);
        return 1;
    }

    private static int clearOwnDebt(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var nation=NationSavedData.get(source.getServer()).nationFor(source.getPlayerOrException().getUUID());
        if(nation.isEmpty()){
            source.sendFailure(MoveEarthMessage.error(Component.translatableWithFallback(
                    "command.moveearth_addtional.economy.cleardebt.no_nation", "所属国家がありません。国家名・タグ・UUIDを指定してください。")));
            return 0;
        }
        return clearDebt(source,nation.get());
    }

    private static int clearDebt(CommandSourceStack source,String query){
        var nations=NationSavedData.get(source.getServer());
        try{
            var exact=nations.nation(UUID.fromString(query.trim()));
            if(exact.isPresent())return clearDebt(source,exact.get());
        }catch(IllegalArgumentException ignored){ }
        var matches=nations.nations().values().stream().filter(nation ->
                nation.name().equalsIgnoreCase(query.trim())||nation.tag().equalsIgnoreCase(query.trim())).toList();
        if(matches.size()!=1){
            source.sendFailure(MoveEarthMessage.error(matches.isEmpty()
                    ? Component.translatableWithFallback("command.moveearth_addtional.economy.cleardebt.not_found", "国家が見つかりません: %s",query)
                    : Component.translatableWithFallback("command.moveearth_addtional.economy.cleardebt.ambiguous", "複数の国家が一致します。国家UUIDで指定してください: %s",query)));
            return 0;
        }
        return clearDebt(source,matches.getFirst());
    }

    private static int clearDebt(CommandSourceStack source,NationSavedData.Nation nation){
        var cleared=NationUpkeepService.clearDebt(source.getServer(),nation.id(),System.currentTimeMillis());
        if(cleared==null)return 0;
        Moveearth_addtional.LOGGER.info("Nation upkeep debug reset: actor={} nation={} failures={} overdueSince={} previousDue={} nextDue={}",
                source.getTextName(),nation.id(),cleared.failedPayments(),cleared.overdueSince(),cleared.previousDueAt(),cleared.nextDueAt());
        source.sendSuccess(() -> MoveEarthMessage.success(Component.translatableWithFallback(
                "command.moveearth_addtional.economy.cleardebt.success",
                "国家「%s」の維持費滞納を解除しました（未払回数 %s → 0、次回請求は %s 時間後）。国庫残高は変更していません。",
                nation.name(),cleared.failedPayments(),com.ruskserver.moveearth_addtional.config.S2TerritoryConfig.upkeepCycleHours())),true);
        return 1;
    }

}
