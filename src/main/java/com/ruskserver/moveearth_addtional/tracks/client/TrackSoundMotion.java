package com.ruskserver.moveearth_addtional.tracks.client;

public final class TrackSoundMotion {
    private TrackSoundMotion() { }

    public static float volume(float speed) {
        if (!Float.isFinite(speed)) return 0;
        float magnitude = Math.abs(speed);
        if (magnitude <= 0.15F) return 0;
        return Math.min(0.65F, (magnitude - 0.15F) * 0.10F);
    }

    public static float pitch(float speed) {
        if (!Float.isFinite(speed)) return 0.75F;
        return 0.75F + Math.min(0.60F, Math.abs(speed) * 0.04F);
    }
}
