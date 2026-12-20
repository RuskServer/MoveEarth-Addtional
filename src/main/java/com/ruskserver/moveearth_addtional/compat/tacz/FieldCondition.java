package com.ruskserver.moveearth_addtional.compat.tacz;

public record FieldCondition(int current, int maximum) {
    public static final int NEW = 1000;
    public FieldCondition {
        maximum = Math.clamp(maximum, 1, NEW);
        current = Math.clamp(current, 0, maximum);
    }

    public FieldCondition used() { return new FieldCondition(current - 1, maximum); }
    public FieldCondition death() {
        return death(0);
    }
    public FieldCondition death(int reduction) {
        int cost=Math.ceilDiv(maximum*(100-Math.clamp(reduction,0,100)),2000);
        return current <= 1 ? this : new FieldCondition(Math.max(1, current - cost), maximum);
    }
    public FieldCondition repaired() {
        return repaired(false);
    }
    public FieldCondition repaired(boolean engineer) {
        return repaired(engineer ? 10 : 20,400);
    }
    public FieldCondition repaired(com.ruskserver.moveearth_addtional.jobs.Soldier profile) {
        return repaired(profile.kitCost(),profile.kitRestore());
    }
    private FieldCondition repaired(int cost,int amount) {
        int limit = Math.min(maximum, Math.max(500, maximum - cost));
        int restored = Math.min(limit, current + amount);
        return restored > current ? new FieldCondition(restored, limit) : this;
    }
    public float penalty() { return Math.max(0, 1 - current / (maximum * .30f)); }
    public static int baseDamagePercent(boolean ap) { return ap ? 100 : 80; }
    public float damage(boolean ap) { return baseDamagePercent(ap) / 100f * (1 - .25f * penalty()); }
    public float recoil() { return 1 + .35f * penalty(); }
    public long interval(long base) { return Math.round(base / (1.0 - .25 * penalty())); }
}
