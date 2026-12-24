package com.ruskserver.moveearth_addtional.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.flight.HullClipboard;
import com.ruskserver.lunar.api.ShipTransform;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Admin hull clipboard: copy a looked-at ship, paste it elsewhere, export/import .nbt files. */
@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class LunarshipCommand {
    private static final int ADMIN_PERMISSION_LEVEL = 2;
    private static final double REACH = 64;
    private static final String EXPORT_DIRECTORY = "lunar_exports";
    private static final Pattern EXPORT_NAME = Pattern.compile("[A-Za-z0-9._-]{1,64}");
    private static final Map<UUID, HullClipboard> CLIPBOARDS = new ConcurrentHashMap<>();

    private LunarshipCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("lunarship")
                .requires(source -> source.hasPermission(ADMIN_PERMISSION_LEVEL))
                .then(Commands.literal("copy")
                        .executes(context -> copy(context.getSource())))
                .then(Commands.literal("paste")
                        .executes(context -> paste(context.getSource(), null))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(context -> paste(context.getSource(),
                                        BlockPosArgument.getBlockPos(context, "pos")))))
                .then(Commands.literal("export")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(context -> export(context.getSource(),
                                        StringArgumentType.getString(context, "name")))))
                .then(Commands.literal("import")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .executes(context -> importCapture(context.getSource(),
                                        StringArgumentType.getString(context, "name")))))
                .then(Commands.literal("list")
                        .executes(context -> list(context.getSource())))
                .then(Commands.literal("clear")
                        .executes(context -> clear(context.getSource()))));
    }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        CLIPBOARDS.remove(event.getEntity().getUUID());
    }

    private static int copy(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        var capture = LunarShips.capture(level, eye, eye.add(player.getViewVector(1).scale(REACH)));
        if (capture.isEmpty()) {
            source.sendFailure(MoveEarthMessage.error(Component.translatableWithFallback(
                    "message.moveearth_addtional.lunarship.no_ship", "視線の先にLunar船体がありません。")));
            return 0;
        }
        var clip = HullClipboard.copy(level, capture.get());
        CLIPBOARDS.put(player.getUUID(), clip);
        var captured = capture.get();
        source.sendSuccess(() -> MoveEarthMessage.success(Component.translatableWithFallback(
                "message.moveearth_addtional.lunarship.copied", "船体をコピーしました（%sブロック・ブロックエンティティ%s個・ブレース%s本）。",
                captured.blocks().size(), captured.tiles().size(), clip.braces().size())), false);
        return 1;
    }

    private static int paste(CommandSourceStack source, BlockPos pos) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        var clip = CLIPBOARDS.get(player.getUUID());
        if (clip == null) {
            source.sendFailure(MoveEarthMessage.error(Component.translatableWithFallback(
                    "message.moveearth_addtional.lunarship.no_clipboard",
                    "クリップボードが空です。先に /lunarship copy を実行してください。")));
            return 0;
        }
        var capture = clip.hull();
        BlockPos target = pos != null ? pos : lookedAt(player);
        Vec3 center = new Vec3(target.getX() + .5, target.getY(), target.getZ() + .5);
        var transform = ShipTransform.at(center.subtract(capture.center()));
        ServerLevel level = player.serverLevel();
        if (LunarShips.pasteBlocked(level, capture, transform)) {
            source.sendFailure(MoveEarthMessage.warning(Component.translatableWithFallback(
                    "message.moveearth_addtional.lunarship.blocked",
                    "貼り付け先が地形・エンティティ・別の船体と重なっています。別の場所を指定してください。")));
            return 0;
        }
        try {
            clip.paste(level, transform);
        } catch (IllegalArgumentException | IllegalStateException failure) {
            source.sendFailure(MoveEarthMessage.error(Component.translatableWithFallback(
                    "message.moveearth_addtional.lunarship.paste_failed", "貼り付けに失敗しました: %s",
                    failure.getMessage())));
            return 0;
        }
        source.sendSuccess(() -> MoveEarthMessage.success(Component.translatableWithFallback(
                "message.moveearth_addtional.lunarship.pasted", "船体を貼り付けました（%sブロック・ブレース%s本）。",
                capture.blocks().size(), clip.braces().size())), false);
        return 1;
    }

    private static BlockPos lookedAt(ServerPlayer player) {
        if (player.pick(REACH, 1, false) instanceof BlockHitResult hit) return hit.getBlockPos();
        return player.blockPosition();
    }

    private static int export(CommandSourceStack source, String name) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        var clip = CLIPBOARDS.get(player.getUUID());
        if (clip == null) {
            source.sendFailure(MoveEarthMessage.error(Component.translatableWithFallback(
                    "message.moveearth_addtional.lunarship.no_clipboard",
                    "クリップボードが空です。先に /lunarship copy を実行してください。")));
            return 0;
        }
        if (!validExportName(name)) {
            source.sendFailure(MoveEarthMessage.error(Component.translatableWithFallback(
                    "message.moveearth_addtional.lunarship.invalid_name",
                    "名前は64文字以内の英数字・._-のみ使用できます。")));
            return 0;
        }
        Path path = exportPath(source, name);
        try {
            Files.createDirectories(path.getParent());
            NbtIo.writeCompressed(clip.save(), path);
        } catch (IOException failure) {
            source.sendFailure(MoveEarthMessage.error(Component.translatableWithFallback(
                    "message.moveearth_addtional.lunarship.io_error", "ファイルの読み書きに失敗しました: %s",
                    failure.getMessage())));
            return 0;
        }
        source.sendSuccess(() -> MoveEarthMessage.success(Component.translatableWithFallback(
                "message.moveearth_addtional.lunarship.exported", "書き出しました: lunar_exports/%s.nbt", name)), false);
        return 1;
    }

    private static int importCapture(CommandSourceStack source, String name) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!validExportName(name)) {
            source.sendFailure(MoveEarthMessage.error(Component.translatableWithFallback(
                    "message.moveearth_addtional.lunarship.invalid_name",
                    "名前は64文字以内の英数字・._-のみ使用できます。")));
            return 0;
        }
        Path path = exportPath(source, name);
        if (!Files.isRegularFile(path)) {
            source.sendFailure(MoveEarthMessage.error(Component.translatableWithFallback(
                    "message.moveearth_addtional.lunarship.not_found",
                    "ファイルが見つかりません: lunar_exports/%s.nbt", name)));
            return 0;
        }
        try {
            var tag = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
            CLIPBOARDS.put(player.getUUID(), HullClipboard.load(tag, player.serverLevel().registryAccess()));
        } catch (IOException | IllegalArgumentException failure) {
            source.sendFailure(MoveEarthMessage.error(Component.translatableWithFallback(
                    "message.moveearth_addtional.lunarship.io_error", "ファイルの読み書きに失敗しました: %s",
                    failure.getMessage())));
            return 0;
        }
        source.sendSuccess(() -> MoveEarthMessage.success(Component.translatableWithFallback(
                "message.moveearth_addtional.lunarship.imported",
                "読み込みました: %s（/lunarship paste で貼り付けできます）", name)), false);
        return 1;
    }

    private static int list(CommandSourceStack source) {
        Path directory = source.getServer().getWorldPath(new LevelResource(EXPORT_DIRECTORY));
        if (!Files.isDirectory(directory)) {
            source.sendSuccess(() -> MoveEarthMessage.info(Component.translatableWithFallback(
                    "message.moveearth_addtional.lunarship.empty_list", "エクスポートファイルはありません。")), false);
            return 0;
        }
        try (var stream = Files.list(directory)) {
            var names = stream
                    .map(path -> path.getFileName().toString())
                    .filter(file -> file.endsWith(".nbt"))
                    .map(file -> file.substring(0, file.length() - 4))
                    .sorted()
                    .limit(20)
                    .toList();
            if (names.isEmpty()) {
                source.sendSuccess(() -> MoveEarthMessage.info(Component.translatableWithFallback(
                        "message.moveearth_addtional.lunarship.empty_list", "エクスポートファイルはありません。")), false);
                return 0;
            }
            source.sendSuccess(() -> MoveEarthMessage.info(Component.translatableWithFallback(
                    "message.moveearth_addtional.lunarship.listed", "エクスポート一覧: %s",
                    String.join(", ", names))), false);
            return names.size();
        } catch (IOException failure) {
            source.sendFailure(MoveEarthMessage.error(Component.translatableWithFallback(
                    "message.moveearth_addtional.lunarship.io_error", "ファイルの読み書きに失敗しました: %s",
                    failure.getMessage())));
            return 0;
        }
    }

    private static int clear(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        CLIPBOARDS.remove(player.getUUID());
        source.sendSuccess(() -> MoveEarthMessage.info(Component.translatableWithFallback(
                "message.moveearth_addtional.lunarship.cleared", "クリップボードを空にしました。")), false);
        return 1;
    }

    static boolean validExportName(String name) {
        return EXPORT_NAME.matcher(name).matches() && !name.contains("..");
    }

    private static Path exportPath(CommandSourceStack source, String name) {
        return source.getServer().getWorldPath(new LevelResource(EXPORT_DIRECTORY)).resolve(name + ".nbt");
    }
}
