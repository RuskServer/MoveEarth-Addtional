package com.ruskserver.moveearth_addtional.s2.siege;

import net.minecraft.nbt.CompoundTag;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.UUID;
import java.util.Arrays;
import java.util.List;

import static com.ruskserver.moveearth_addtional.ServerSchedule.OPEN_HOUR;
import static com.ruskserver.moveearth_addtional.ServerSchedule.SIEGE_START_CUTOFF_HOUR;

/** The preview, claim and guarantee journal shares the ledger's save with treasury transfers. */
public final class IslandWarState {
    static final int NEGOTIATION_OPENINGS = 3;
    static final int CLAIM_OPENINGS = 14;
    static final int PREPARATION_MINUTES = 10;

    private final CompoundTag data;

    public IslandWarState(CompoundTag data) { this.data = data; }

    public CompoundTag save() { return data.copy(); }

    CompoundTag section(String key) {
        if (!data.contains(key, net.minecraft.nbt.Tag.TAG_COMPOUND)) data.put(key, new CompoundTag());
        return data.getCompound(key);
    }

    long opening() { return data.getLong("Opening"); }

    boolean observeOpening(LocalDate date, boolean open) {
        long today = date.toEpochDay();
        if (!open || (data.contains("OpeningDate") && today <= data.getLong("OpeningDate"))) return false;
        data.putLong("OpeningDate", today);
        data.putLong("Opening", opening() + 1L);
        return true;
    }

    int influence(UUID nation) {
        var score = section("Influence");
        String key = nation.toString();
        return score.contains(key) ? score.getInt(key) : 30;
    }

    void setInfluence(UUID nation, int score) {
        section("Influence").putInt(nation.toString(), Math.clamp(score, 0, 100));
    }

    int grantInfluence(UUID nation, int amount) {
        int before = influence(nation);
        setInfluence(nation, before + Math.clamp(amount, 0, 100));
        return influence(nation) - before;
    }

    static boolean canFileAt(ZonedDateTime now, boolean operator) {
        return operator || com.ruskserver.moveearth_addtional.ServerSchedule.isOpenHour(now.getHour());
    }

    static boolean canAnnounceStart(ZonedDateTime now) {
        var start = now.toLocalDate().atTime(OPEN_HOUR, 0).atZone(now.getZone());
        var cutoff = now.toLocalDate().atTime(SIEGE_START_CUTOFF_HOUR, 0).atZone(now.getZone());
        return !now.isBefore(start) && now.plusMinutes(PREPARATION_MINUTES).isBefore(cutoff);
    }

    static long guarantee(int chunks) { return 1_000L + 25L * chunks; }

    static int claimCost(double blocks) {
        return 60 + Math.clamp((int) Math.floor((blocks - 2_000d) / 256d), 0, 30);
    }

    enum Stage { NEGOTIATING, READY, PREPARING, BATTLE_READY, FIGHTING, INTERMISSION, ATTACK_SETTLEMENT, DEFENSE_SETTLEMENT, WON, LOST, REFUNDED, FORFEITED }

    static Stage stage(CompoundTag war, long opening) {
        Stage stage = Stage.valueOf(war.getString("Stage"));
        return stage == Stage.NEGOTIATING && opening >= war.getLong("ReadyOpening") ? Stage.READY : stage;
    }

    static boolean canSkip(Stage stage) {
        return switch (stage) {
            case NEGOTIATING, READY, PREPARING, BATTLE_READY, INTERMISSION -> true;
            default -> false;
        };
    }

    static boolean canCancel(Stage stage) {
        return canSkip(stage) || stage == Stage.FIGHTING;
    }

    List<CompoundTag> adminWars() {
        var wars = section("Wars");
        return wars.getAllKeys().stream().map(wars::getCompound)
                .filter(war -> canCancel(stage(war, opening())))
                .sorted(java.util.Comparator.comparingInt(war -> war.getInt("Island"))).toList();
    }

    // Temporary HUD designation only. Bind both IDs so a replacement core or hull cannot inherit it.
    static boolean markCarrier(CompoundTag war, UUID nation, UUID ship, UUID core, boolean enabled) {
        if (!nation.equals(war.getUUID("Attacker")) && !nation.equals(war.getUUID("Defender"))) return false;
        var carriers = war.getCompound("HudCarriers");
        String key = ship.toString();
        if (enabled) {
            var marker = new CompoundTag();
            marker.putUUID("Core", core);
            marker.putUUID("Nation", nation);
            carriers.put(key, marker);
        } else {
            if (!carriers.contains(key)) return false;
            carriers.remove(key);
        }
        war.put("HudCarriers", carriers);
        return true;
    }

    static boolean isCarrier(CompoundTag war, UUID nation, UUID ship, UUID core) {
        var marker = war.getCompound("HudCarriers").getCompound(ship.toString());
        return marker.hasUUID("Core") && marker.hasUUID("Nation")
                && marker.getUUID("Core").equals(core) && marker.getUUID("Nation").equals(nation);
    }

    boolean reservesCore(UUID core) {
        return forCore(core) != null;
    }

    CompoundTag forCore(UUID core) {
        if (!data.contains("Wars")) return null;
        var wars = section("Wars");
        for (String key : wars.getAllKeys()) {
            var war = wars.getCompound(key);
            if (war.hasUUID("Core") && core.equals(war.getUUID("Core")) && ongoing(stage(war, opening()))) return war;
        }
        return null;
    }

    List<Long> flags(UUID core) {
        return Arrays.stream(section("DefenseFlags").getLongArray(core.toString())).boxed().toList();
    }

    boolean putFlag(UUID core, long pos) {
        var flags = section("DefenseFlags");
        String key = core.toString();
        long[] current = flags.getLongArray(key);
        if (current.length >= IslandSiegeBattle.MAX_FLAGS || Arrays.stream(current).anyMatch(value -> value == pos)) {
            return false;
        }
        long[] next = Arrays.copyOf(current, current.length + 1);
        next[current.length] = pos;
        flags.putLongArray(key, next);
        return true;
    }

    boolean removeFlag(long pos) {
        var flags = section("DefenseFlags");
        boolean changed = false;
        for (String key : List.copyOf(flags.getAllKeys())) {
            long[] current = flags.getLongArray(key);
            long[] next = Arrays.stream(current).filter(value -> value != pos).toArray();
            if (current.length == next.length) continue;
            if (next.length == 0) flags.remove(key);
            else flags.putLongArray(key, next);
            changed = true;
        }
        return changed;
    }

    public boolean blocksDisband(UUID nation) {
        var wars = section("Wars");
        for (String key : wars.getAllKeys()) {
            var war = wars.getCompound(key);
            if (ongoing(stage(war, opening()))
                    && (nation.equals(war.getUUID("Attacker")) || nation.equals(war.getUUID("Defender")))) return true;
        }
        return false;
    }

    static boolean ongoing(Stage stage) {
        return stage != Stage.REFUNDED && stage != Stage.FORFEITED && stage != Stage.WON && stage != Stage.LOST;
    }
}
