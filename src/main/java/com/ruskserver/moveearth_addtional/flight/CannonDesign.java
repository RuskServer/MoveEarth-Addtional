package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.item.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** The server derives all gameplay values from the same bounded design used by the editor. */
public record CannonDesign(int caliber, int casing, int barrel, int reinforcement, int action,
                           int feed, int barrels, int profile, int muzzle, boolean rifling) {
    public static final int MIN_CALIBER = 20, MAX_CALIBER = 460, MIN_CASING = 60, MAX_CASING = 2400;
    public static final int MIN_BARREL = 1, MAX_BARREL = 20;
    public static final CannonDesign DEFAULT = new CannonDesign(73, 340, 4, 50, 1, 0, 1, 0, 2, true);
    static final String KEY = "CannonDesign";

    public CannonDesign {
        if (!validCartridge(caliber, casing) || barrel < MIN_BARREL || barrel > MAX_BARREL
                || reinforcement < 0 || reinforcement > 100 || action < 0 || action > 3
                || feed < 0 || feed > 2 || barrels < 1 || barrels > 8 || profile < 0 || profile > 3
                || muzzle < 0 || muzzle > 3 || (action < 2 ? feed != 0 : feed == 0)
                || (action == 3 ? barrels < 2 || feed != 2 || muzzle != 0 : barrels != 1)) {
            throw new IllegalArgumentException("Invalid cannon design");
        }
    }

    static boolean validCartridge(int caliber, int casing) {
        return caliber >= MIN_CALIBER && caliber <= MAX_CALIBER && casing >= MIN_CASING && casing <= MAX_CASING;
    }

    public double boreHeight() { return .30 + caliber * .00196; }
    public int chamber() {
        double mechanism = switch (action) {
            case 2 -> .32;
            case 3 -> .42;
            default -> 0;
        };
        return Math.clamp((int) Math.ceil(1.04 + casing / 820. + caliber / 620. + mechanism), 2, 4);
    }

    int legacyLength() { return 1 + (casing - 1) / 650 + barrel; }
    public int length() { return chamber() + barrel; }

    int placedLength(int storedLength) {
        return storedLength == length() ? storedLength : legacyLength();
    }
    public boolean manufacturable() { return action < 2 || caliber * casing <= (action == 3 ? 15000 : 45000); }
    public int magazine() { return switch (feed) { case 1 -> 16; case 2 -> 64; default -> 1; }; }
    int spinUp() { return action == 3 ? 5 + barrels * 2 : 0; }
    public int interval() {
        return switch (action) {
            case 0 -> 34 + casing / 28 + caliber / 7;
            case 1 -> 24 + casing / 33 + caliber / 9;
            case 2 -> 4 + casing / 85;
            default -> Math.max(1, 9 - barrels + casing / 120);
        };
    }

    double recoilImpulse() { return 35 + caliber * casing * (1 - muzzle * .11) / 420.; }
    public double breechMass() {
        double scale = Math.pow(caliber / 75.0, 1.45);
        return Math.max(0.5, 2.5 * scale * (0.7 + casing / 1200.0) * (1.0 + reinforcement * 0.004) * (action >= 2 ? 1.25 : 1.0));
    }
    public double barrelBlockMass() {
        double scale = Math.pow(caliber / 75.0, 1.45);
        return Math.max(0.2, 1.0 * scale * (0.7 + profile * 0.15) * (0.8 + barrels * 0.2));
    }
    double range() { return Math.clamp(45 + barrel * 9 + casing * .065 - caliber * .1, 32, CannonShotProfile.MAX_TRACE_RANGE); }
    double spread() { return (.022 + caliber / 30000.) / (1 + barrel * .11 + reinforcement * .008 + (rifling ? .55 : 0)); }
    float damage() { return Math.clamp(3 + caliber / 14f + casing / 200f, 3, 40); }

    double obstructionRisk() {
        // Narrow bores, abrupt transitions and short barrels give a constrained shot a chance to fail.
        double clearance = caliber * (1 - (profile == 1 ? .14 : 0) - (muzzle == 3 ? .10 : 0));
        double stress = casing / (clearance * (1 + barrel * .17 + reinforcement * .009));
        return Math.clamp((stress - 5) * .0012, 0, .018);
    }

    boolean acceptsRound(ItemStack stack) {
        if (!stack.is(ModItems.CHAIN_GUN_ROUND.get()) || ammoKey(stack) != ammoKey()) return false;
        var round = AmmunitionDesign.fromRounds(stack);
        return round == null || round.caliber() == caliber && round.casing() == casing;
    }

    long nextShotAt(long now) { return now + interval(); }

    int ammoKey() { return caliber * 4096 + casing; }
    static int ammoKey(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : data.getUnsafe().getInt("CannonAmmo");
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putIntArray("Dimensions", new int[]{caliber, casing, barrel, reinforcement, action, feed, barrels, profile, muzzle});
        tag.putBoolean("Rifling", rifling);
        return tag;
    }

    static CannonDesign read(CompoundTag tag) {
        int[] v = tag.getIntArray("Dimensions");
        if (v.length != 9) return null;
        try {
            return new CannonDesign(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], tag.getBoolean("Rifling"));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    public static CannonDesign fromItem(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? null : read(data.copyTag().getCompound(KEY));
    }

    public void applyTo(ItemStack stack) {
        writeTo(stack);
        stack.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.translatable(
                "cannon.moveearth_addtional.gun", caliber, casing));
    }

    public ItemStack blueprint() {
        var stack = new ItemStack(ModItems.CANNON_BLUEPRINT.get());
        writeTo(stack);
        stack.set(DataComponents.CUSTOM_NAME, Component.translatable(
                "cannon.moveearth_addtional.blueprint_name", caliber, casing));
        return stack;
    }

    void writeTo(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(KEY, save()));
    }
}
