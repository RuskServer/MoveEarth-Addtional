package com.ruskserver.moveearth_addtional.flight;

/** The zero encoding preserves pre-settings controls and old saves. */
public record CockpitSettings(boolean aircraft, boolean returnRoll, boolean levelPitch, boolean inverted,
                              int assist, int sensitivity) {
    public static final CockpitSettings DEFAULT = new CockpitSettings(false, false, false, false, 100, 100);

    public CockpitSettings {
        if (assist < 25 || assist > 100 || sensitivity < 25 || sensitivity > 200
                || assist % 25 != 0 || sensitivity % 25 != 0) throw new IllegalArgumentException("Invalid cockpit settings");
    }

    public boolean autoLevel() { return returnRoll && levelPitch; }

    public CockpitSettings toggle(boolean mode) {
        return mode ? new CockpitSettings(!aircraft, returnRoll, levelPitch, inverted, assist, sensitivity)
                : new CockpitSettings(aircraft, !autoLevel(), !autoLevel(), inverted, assist, sensitivity);
    }

    public int encode() {
        return (aircraft ? 1 : 0) | (returnRoll ? 2 : 0) | (levelPitch ? 4 : 0) | (inverted ? 8 : 0)
                | ((100 - assist) / 25 << 4) | (((sensitivity / 25 + 4) % 8) << 6);
    }

    public static CockpitSettings decode(int bits) {
        if ((bits & ~511) != 0) return DEFAULT;
        return new CockpitSettings((bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0, (bits & 8) != 0,
                100 - ((bits >> 4) & 3) * 25, (((bits >> 6) + 3) % 8 + 1) * 25);
    }
}
