package com.ruskserver.moveearth_addtional.flight;

/** Presentation parameters shared by the cannon packet and its particle fallback. */
public record CannonShotProfile(int caliber, int casing, int muzzle, int action, int barrel) {
    static final CannonShotProfile LEGACY = new CannonShotProfile(73, 340, 2, 1, CannonDesign.DEFAULT.barrel());
    public static final double MAX_TRACE_RANGE = 384;

    public CannonShotProfile {
        caliber = Math.clamp(caliber, CannonDesign.MIN_CALIBER, CannonDesign.MAX_CALIBER);
        casing = Math.clamp(casing, CannonDesign.MIN_CASING, CannonDesign.MAX_CASING);
        muzzle = Math.clamp(muzzle, 0, 3);
        action = Math.clamp(action, 0, 3);
        barrel = Math.clamp(barrel, CannonDesign.MIN_BARREL, CannonDesign.MAX_BARREL);
    }

    static CannonShotProfile from(CannonDesign design) {
        return new CannonShotProfile(design.caliber(), design.casing(), design.muzzle(), design.action(), design.barrel());
    }

    private double bore() { return (caliber - CannonDesign.MIN_CALIBER) / (double) (CannonDesign.MAX_CALIBER - CannonDesign.MIN_CALIBER); }
    private double charge() { return Math.sqrt(casing / (double) CannonDesign.MAX_CASING); }

    public double flashScale() { return .56 + 3.25 * bore() + .74 * charge(); }
    public int flashMillis() { return (int) (90 + 145 * bore() + 38 * charge()); }
    public double smokeScale() { return .54 + 2.55 * bore() + .9 * charge(); }
    public int smokeMillis() { return (int) (1350 + 1350 * bore() + 750 * charge()); }
    public int smokePuffs() { return caliber >= 300 ? 5 : caliber >= 120 ? 3 : 2; }
    public double tracerWidthScale() { return Math.pow(caliber / 73., .65); }
    public double tracerLength() { return 2 + 9 * bore() + 7 * charge() + .42 * barrel; }
    public double tracerSpeed() { return .58 + .46 * charge() + .012 * barrel; }
    public boolean vented() { return muzzle == 1 || muzzle == 2; }

    public float volume() { return (float) (.81 + 1.30 * bore() + .36 * charge()); }
    public float pitch() {
        double sharper = action == 3 ? .08 : action == 2 ? .04 : 0;
        return (float) (1.11 - .24 * bore() - .15 * charge() + sharper);
    }
}
