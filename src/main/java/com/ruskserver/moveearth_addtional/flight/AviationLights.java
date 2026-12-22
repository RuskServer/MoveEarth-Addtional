package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.Direction;

public final class AviationLights {
    private AviationLights() {}

    static boolean transparentToWind(net.minecraft.world.level.block.state.BlockState state) {
        return state != null && state.getBlock() instanceof AviationLightBlock;
    }

    public enum Kind {
        AUTO, PORT, STARBOARD, TAIL, BEACON, STROBE, LANDING;
        public int color() {
            return switch(this) {
                case PORT, BEACON -> 0xff3022;
                case STARBOARD -> 0x36ff72;
                case LANDING -> 0xffdfa1;
                default -> 0xf5faff;
            };
        }
        // Optical direction changes flare visibility, never the glass color or flash timing.
        public double lensBrightness(double ticks,boolean on) {
            return on ? .14 + .86*Math.min(1,intensity(ticks,1)/.78) : .14;
        }
        public double intensity(double ticks, double cosine) {
            if (cosine <= -.75) return 0;
            double edge = Math.min(1,(cosine+.75)*2.5);
            return edge*switch(this) {
                case BEACON -> Math.pow(Math.max(0,Math.cos(ticks*Math.TAU/24)),4);
                case STROBE -> Math.max(flash(ticks%30),flash(ticks%30-4));
                case LANDING -> 1.7*Math.pow(Math.max(0,cosine),12);
                default -> .78;
            };
        }
    }
    private static double flash(double t) { return Math.max(0,1-Math.abs(t-1.25)/1.25)*2; }

    public static double lensScale(double distance,double cosine) {
        // Bound the offset to the lens itself. Keep depth testing against the hull and terrain.
        double side = Math.sqrt(Math.max(0,1-cosine*cosine));
        double bias = .02 + side * (Math.sqrt(2)*3/16);
        return Math.max(.5,1-bias/distance);
    }

    public static Kind resolve(Kind setting,Direction face,Direction front) {
        if (setting != Kind.AUTO) return setting;
        if (face==Direction.UP) return Kind.BEACON;
        if (face==Direction.DOWN) return Kind.STROBE;
        if (front==null || !front.getAxis().isHorizontal()) return Kind.TAIL;
        if (face==front) return Kind.LANDING;
        if (face==front.getOpposite()) return Kind.TAIL;
        return face==front.getCounterClockWise() ? Kind.PORT : Kind.STARBOARD;
    }
}
