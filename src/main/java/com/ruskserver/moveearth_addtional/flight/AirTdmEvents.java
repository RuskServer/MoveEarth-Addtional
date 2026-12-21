package com.ruskserver.moveearth_addtional.flight;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class AirTdmEvents {
    private AirTdmEvents() {}

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        var root = literal("airtdm").executes(c -> status(c.getSource()))
                .then(literal("status").executes(c -> status(c.getSource())))
                .then(literal("prepare").requires(s -> s.hasPermission(2)).executes(c -> prepare(c.getSource())))
                .then(literal("join")
                        .then(literal("red").executes(c -> join(c.getSource().getPlayerOrException(), true)))
                        .then(literal("blue").executes(c -> join(c.getSource().getPlayerOrException(), false))))
                .then(literal("leave").executes(c -> {
                    var p = c.getSource().getPlayerOrException();
                    boolean left = AirTdm.get(p.server).leave(p, false);
                    return reply(c.getSource(), left, left ? "空戦から退出しました。" : "参加していません。");
                }))
                .then(literal("start").requires(s -> s.hasPermission(2)).executes(c -> start(c.getSource(), 10))
                        .then(argument("minutes", IntegerArgumentType.integer(1, 60)).executes(c ->
                                start(c.getSource(), IntegerArgumentType.getInteger(c, "minutes")))))
                .then(literal("stop").requires(s -> s.hasPermission(2)).executes(c -> {
                    AirTdm.get(c.getSource().getServer()).stop("管理者が空戦を中止しました。");
                    return reply(c.getSource(), true, "空戦を終了しました。");
                }));
        event.getDispatcher().register(root);
    }

    private static int reply(CommandSourceStack src, boolean ok, String text) {
        if (ok) src.sendSuccess(() -> MoveEarthMessage.info(text), false);
        else src.sendFailure(MoveEarthMessage.error(text));
        return ok ? 1 : 0;
    }
    private static int status(CommandSourceStack src) {
        return reply(src, true, AirTdm.get(src.getServer()).status() + "  /airtdm join red|blue ・ /airtdm leave");
    }
    private static int start(CommandSourceStack src, int minutes) {
        String error = AirTdm.get(src.getServer()).start(minutes);
        return reply(src, error == null, error == null ? "空戦開始  " + minutes + "分" : error);
    }
    private static int join(ServerPlayer player, boolean red) {
        if (AirTdm.get(player.server).join(player, red)) return 1;
        player.sendSystemMessage(MoveEarthMessage.error("参加できません。通常ワールドの操縦席から試合前に参加してください。各色4隻まで、戦闘中・拘束中・ダウン中は参加できません。"));
        return 0;
    }
    private static int prepare(CommandSourceStack src) {
        var arena = src.getServer().getLevel(AirTdmMap.KEY);
        if (arena == null) return reply(src, false, "空戦ワールドがありません。サーバーを再起動してください。");
        try {
            AirTdmMap.get(arena).begin();
            return status(src);
        } catch (java.io.IOException ex) {
            Moveearth_addtional.LOGGER.error("Air TDM map loading failed", ex);
            return reply(src, false, "空戦マップを読み込めません。");
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        var arena = server.getLevel(AirTdmMap.KEY);
        if (arena == null) return;
        var map = AirTdmMap.get(arena);
        try {
            if (map.generating()) {
                map.tick(arena);
                if (map.ready()) {
                    var msg = MoveEarthMessage.success("空戦マップの準備が完了しました。/airtdm start で開始できます。");
                    server.sendSystemMessage(msg);
                    for (var p : server.getPlayerList().getPlayers()) if (p.hasPermissions(2)) p.sendSystemMessage(msg);
                }
            }
            AirTdm.get(server).tick(arena);
        } catch (Exception ex) {
            map.close();
            Moveearth_addtional.LOGGER.error("Air TDM tick failed", ex);
            AirTdm.get(server).stop("空戦を中断しました。");
        }
    }

    // A death forced by another mod may bypass incoming damage cancellation.
    @SubscribeEvent
    public static void clone(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer original && AirTdm.isolated(original))
            event.getEntity().getPersistentData().put(AirTdm.RETURN,
                    original.getPersistentData().getCompound(AirTdm.RETURN).copy());
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && AirTdm.isolated(p))
            AirTdm.get(p.server).leave(p, false);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) AirTdm.restore(p);
    }
    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) AirTdm.get(p.server).leave(p, true);
    }
    @SubscribeEvent
    public static void starting(ServerStartedEvent event) {
        var arena = event.getServer().getLevel(AirTdmMap.KEY);
        if (arena != null) AirTdm.cleanup(arena);
    }
    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        var server = event.getServer();
        AirTdm.get(server).stop("サーバー停止のため空戦を終了しました。");
        var arena = server.getLevel(AirTdmMap.KEY);
        if (arena != null) AirTdmMap.get(arena).close();
    }
    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { AirTdm.forget(event.getServer()); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void damage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !AirTdm.arena(p.level()) || !AirTdm.isolated(p)) return;
        event.setCanceled(true);
        if (event.getSource().getEntity() instanceof ServerPlayer attacker)
            AirTdm.hurt(p, attacker, event.getAmount());
        else if (!p.isInvulnerableTo(event.getSource())) AirTdm.hurt(p, null, event.getAmount());
    }

    @SubscribeEvent
    public static void pickup(ItemEntityPickupEvent.Pre event) {
        if (event.getPlayer() instanceof ServerPlayer p && AirTdm.isolated(p)) event.setCanPickup(TriState.FALSE);
    }
    @SubscribeEvent
    public static void drop(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof ItemEntity && AirTdm.arena(event.getLevel())) event.setCanceled(true);
    }
    @SubscribeEvent
    public static void mobs(MobSpawnEvent.PositionCheck event) {
        if (AirTdm.arena(event.getLevel().getLevel())) event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }
    @SubscribeEvent
    public static void use(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer p && AirTdm.isolated(p)
                && !AirTdm.seatAllowed(p, event.getPos())) event.setCanceled(true);
    }
    @SubscribeEvent
    public static void command(CommandEvent event) {
        var parse = event.getParseResults().getContext();
        if (!(parse.getSource().getEntity() instanceof ServerPlayer p) || !AirTdm.isolated(p)) return;
        if (!parse.getNodes().isEmpty() && parse.getNodes().getFirst().getNode().getName().equals("airtdm")) return;
        event.setCanceled(true);
        p.sendSystemMessage(MoveEarthMessage.warning("試合中は /airtdm のみ使用できます。退出は /airtdm leave"));
    }
}
