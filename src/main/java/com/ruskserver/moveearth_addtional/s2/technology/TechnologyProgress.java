package com.ruskserver.moveearth_addtional.s2.technology;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.industry.api.MachineActivity;
import com.ruskserver.moveearth_addtional.industry.api.MachineActivityEvent;
import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.ruskserver.moveearth_addtional.s2.S2HubTab;
import com.ruskserver.moveearth_addtional.s2.S2NationViewService;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class TechnologyProgress extends SavedData {
    private static final String COMMAND = "moveearthtech";
    private record Criterion(String key, String prefix, String suffix) {
        static Criterion parse(String key) {
            int star = key.indexOf('*');
            return star < 0 ? new Criterion(key, null, null)
                    : new Criterion(key, key.substring(0, star), key.substring(star + 1));
        }

        boolean matches(String signal) {
            return prefix == null ? key.equals(signal) : signal.startsWith(prefix) && signal.endsWith(suffix);
        }
    }

    private static final Map<TechnologyCatalog.Quest, List<Criterion>> RULES = new HashMap<>();
    private static final Map<String, List<Criterion>> BY_EVENT = new HashMap<>();
    static {
        List<Criterion> all = TechnologyCatalog.QUESTS.stream()
                .flatMap(quest -> Arrays.stream(quest.criteria().split(",")))
                .distinct().map(Criterion::parse).toList();
        for (Criterion criterion : all) {
            BY_EVENT.computeIfAbsent(criterion.key().substring(0, 2), ignored -> new java.util.ArrayList<>()).add(criterion);
        }
        for (var quest : TechnologyCatalog.QUESTS) {
            List<String> keys = List.of(quest.criteria().split(","));
            RULES.put(quest, all.stream().filter(criterion -> keys.contains(criterion.key())).toList());
        }
    }

    private final Map<UUID, Set<String>> evidence = new HashMap<>();

    public static int workshopTier(ServerPlayer player) {
        if (player.isCreative()) return 2;
        UUID id = nation(player.serverLevel(), player.getUUID());
        if (id == null) return 0;
        var known = get(player.server).completed(id);
        if (!known.contains(TechnologyCatalog.Age.STEAM.gate())) return 0;
        return known.contains(TechnologyCatalog.Age.EARLY_ELECTRICAL.gate()) ? 2 : 1;
    }

    public static boolean steamUnlocked(MinecraftServer server, UUID nation) {
        return nation != null && get(server).completed(nation).contains("stone_boiler");
    }

    static TechnologyProgress get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(TechnologyProgress::new, TechnologyProgress::load, null), "moveearth_technology");
    }

    Set<String> completed(UUID nation) {
        Set<String> known = evidence.get(nation);
        if (known == null) return Set.of();
        Set<String> completed = new HashSet<>();
        RULES.forEach((quest, criteria) -> {
            if (criteria.stream().allMatch(criterion -> known.contains(criterion.key()))) completed.add(quest.id());
        });
        return completed;
    }

    public static void record(ServerPlayer player, String action) {
        recordPlayer(player, "a:" + action);
    }

    public static void recordNation(ServerLevel level, UUID nation, String action) {
        record(level, nation, "a:" + action, null);
    }

    public static void recordMachine(BlockEntity machine, String action) {
        if (!(machine.getLevel() instanceof ServerLevel level)) return;
        MachineActivity.inspect(machine).flatMap(MachineActivity.Snapshot::placedBy)
                .ifPresent(player -> record(level, nation(level, player), "a:" + action, null));
    }

    private static UUID nation(ServerLevel level, UUID player) {
        return NationSavedData.get(level.getServer()).nationIdFor(player).orElse(null);
    }

    private static void recordPlayer(ServerPlayer player, String signal) {
        if (player instanceof FakePlayer || player.isCreative() || player.isSpectator()) return;
        var level = player.serverLevel();
        record(level, nation(level, player.getUUID()), signal, player);
    }

    private static void record(ServerLevel level, UUID nation, String signal, ServerPlayer actor) {
        if (nation == null || level.dimension().equals(ShipyardService.DESIGN)
                || level.dimension().equals(PvpMatchManager.ARENA)) return;
        List<Criterion> candidates = BY_EVENT.getOrDefault(signal.substring(0, 2), List.of());
        TechnologyProgress data = null;
        Set<String> before = null;
        for (Criterion criterion : candidates) {
            if (!criterion.matches(signal)) continue;
            if (data == null) data = get(level.getServer());
            Set<String> known = data.evidence.computeIfAbsent(nation, ignored -> new HashSet<>());
            if (known.contains(criterion.key())) continue;
            if (before == null) before = data.completed(nation);
            known.add(criterion.key());
            data.setDirty();
            if (criterion.key().equals("c:steam_boiler")) announce(level.getServer(), nation, TechnologyCatalog.Age.STEAM);
            if ((criterion.key().equals("c:steam_boiler") || criterion.key().equals("a:electricity"))
                    && known.contains("c:steam_boiler") && known.contains("a:electricity")) {
                announce(level.getServer(), nation, TechnologyCatalog.Age.EARLY_ELECTRICAL);
            }
        }
        if (before == null) return;
        var completed = data.completed(nation);
        for (var quest : TechnologyCatalog.QUESTS) {
            if (quest.unlocks() != null || before.contains(quest.id()) || !completed.contains(quest.id())) continue;
            if (quest.age() == TechnologyCatalog.Age.STEAM && !completed.contains("stone_boiler")) continue;
            // The persisted national evidence above is the receipt, including across restarts.
            if (actor != null && quest.firstReward() > 0) {
                var reward = new ItemStack(BuiltInRegistries.ITEM.get(quest.icon()), quest.firstReward());
                var message = Component.translatable(TechnologyCatalog.TEXT + "reward_received",
                        reward.getHoverName(), reward.getCount());
                actor.getInventory().placeItemBackInInventory(reward);
                actor.sendSystemMessage(MoveEarthMessage.success(message));
            }
            if (quest.id().equals("steam_fire") || quest.id().equals("steam_turbine")) {
                for (ServerPlayer member : level.getServer().getPlayerList().getPlayers()) {
                    if (nation.equals(nation(member.serverLevel(),member.getUUID())))
                        ProgressCelebrations.technology(member,quest,true);
                }
            } else if (actor != null) ProgressCelebrations.technology(actor,quest,false);
        }
    }

    @SubscribeEvent
    public static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getCrafting().is(net.minecraft.world.item.Items.GRAVEL)) {
            boolean hammer = false;
            var container = event.getInventory();
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                if (itemKey(container.getItem(slot)).equals("stone_hammer")) {
                    hammer = true;
                    break;
                }
            }
            if (!hammer) return;
        }
        recordPlayer(player, "c:" + itemKey(event.getCrafting()));
    }

    @SubscribeEvent
    public static void smelted(PlayerEvent.ItemSmeltedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) recordPlayer(player, "s:" + itemKey(event.getSmelting()));
    }

    private static String itemKey(ItemStack stack) {
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key.getNamespace().equals(Moveearth_addtional.MODID) ? key.getPath() : key.toString();
    }

    @SubscribeEvent
    public static void industry(MachineActivityEvent event) {
        String signal;
        UUID actor;
        boolean manual;
        var placedBy = event.activity().placedBy().orElse(null);
        if (event.phase() == MachineActivityEvent.Phase.PLACED) {
            if (!event.block().getNamespace().equals(Moveearth_addtional.MODID)) return;
            signal = "p:" + event.block().getPath();
            actor = placedBy;
            manual = true;
        } else {
            if (event.phase() != MachineActivityEvent.Phase.COMPLETED) return;
            var operation = event.operation().orElseThrow();
            signal = "r:" + operation.recipe();
            manual = operation.actor().playerId().isPresent();
            actor = operation.actor().playerId().orElse(placedBy);
        }
        if (actor == null) return;
        var online = event.level().getServer().getPlayerList().getPlayer(actor);
        if (online != null && (online.isCreative() || online.isSpectator())) return;
        record(event.level(), nation(event.level(), actor), signal, manual ? online : null);
    }

    private static void announce(MinecraftServer server, UUID nation, TechnologyCatalog.Age age) {
        var info = Component.translatable(TechnologyCatalog.TEXT + "unlocked", age.title());
        var action = Component.translatable(TechnologyCatalog.TEXT + "open")
                .withStyle(style -> style.withColor(0x5DCBFF).withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/" + COMMAND + " " + age.ordinal())));
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (nation.equals(nation(player.serverLevel(), player.getUUID()))) {
                ProgressCelebrations.age(player,age);
                if (!TechnologyPackets.supported(player)) continue;
                player.sendSystemMessage(MoveEarthMessage.success(info.copy().append(" ").append(action)));
            }
        }
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(COMMAND)
                .then(Commands.argument("age", IntegerArgumentType.integer(0, TechnologyCatalog.Age.values().length - 1))
                        .executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            if (!TechnologyPackets.supported(player) || nation(player.serverLevel(), player.getUUID()) == null) return 0;
                            S2NationViewService.INSTANCE.sendHub(player, S2HubTab.OVERVIEW);
                            TechnologyPackets.send(player, IntegerArgumentType.getInteger(context, "age"));
                            return 1;
                        })));
    }

    private static TechnologyProgress load(CompoundTag root, HolderLookup.Provider registries) {
        var data = new TechnologyProgress();
        ListTag rows = root.getList("Nations", Tag.TAG_COMPOUND);
        for (int index = 0; index < rows.size(); index++) {
            CompoundTag row = rows.getCompound(index);
            Set<String> signals = new HashSet<>();
            for (Tag value : row.getList("Evidence", Tag.TAG_STRING)) signals.add(value.getAsString());
            if (row.hasUUID("Nation")) data.evidence.put(row.getUUID("Nation"), signals);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        ListTag rows = new ListTag();
        evidence.forEach((nation, known) -> {
            CompoundTag row = new CompoundTag();
            row.putUUID("Nation", nation);
            ListTag signals = new ListTag();
            known.stream().sorted().map(StringTag::valueOf).forEach(signals::add);
            row.put("Evidence", signals);
            rows.add(row);
        });
        root.put("Nations", rows);
        return root;
    }
}
