package com.ruskserver.moveearth_addtional.s2.governance;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.Government;

/** Durations in four-hour opening days. Each government retains its own last approved values. */
public record OfficeTiming(int termDays, int absenceDays) {
    public static final int MIN_TERM = 2, MIN_ABSENCE = 1, MAX_DAYS = 30;
    static final OfficeTiming DEFAULT = new OfficeTiming(7, 3);

    public OfficeTiming {
        if (termDays < MIN_TERM || termDays > MAX_DAYS || absenceDays < MIN_ABSENCE || absenceDays > MAX_DAYS)
            throw new IllegalArgumentException("Invalid leadership duration");
    }

    long termTicks() { return termDays * LeadershipTerm.DAY; }
    long absenceTicks() { return absenceDays * LeadershipTerm.DAY; }

    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putInt("TermDays",termDays);
        tag.putInt("AbsenceDays",absenceDays);
        return tag;
    }

    public static OfficeTiming read(CompoundTag tag) {
        return new OfficeTiming(tag.getInt("TermDays"),tag.getInt("AbsenceDays"));
    }

    public Component description(Government mode) {
        return mode == Government.MONARCHY ? GovernanceService.text("timing_king",absenceDays)
                : GovernanceService.text("timing_dem",termDays,absenceDays);
    }
}
