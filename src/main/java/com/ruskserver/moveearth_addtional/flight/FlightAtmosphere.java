package com.ruskserver.moveearth_addtional.flight;

/** World Y stays in blocks. Only the atmosphere uses the compressed vertical scale. */
public final class FlightAtmosphere {
    private static final int[] Y = {63, 111, 192, 320, 512, 768, 1024, 1263, 2048};
    private static final double[] RHO = {1, .96, .88, .78, .64, .48, .35, .25, .08};

    private FlightAtmosphere() {}

    public static double density(double y) {
        if (y <= Y[0]) return RHO[0];
        for (int i = 1; i < Y.length; i++) {
            if (y <= Y[i]) {
                double fraction = (y - Y[i - 1]) / (Y[i] - Y[i - 1]);
                return RHO[i - 1] + fraction * (RHO[i] - RHO[i - 1]);
            }
        }
        return RHO[RHO.length - 1];
    }

    public static String band(double y) {
        if (y < 63) return "below";
        if (y < 110) return "very_low";
        if (y < 192) return "low";
        if (y < 220) return "cloud";
        if (y < 400) return "middle";
        if (y < 700) return "high";
        if (y < 1200) return "very_high";
        return "stratosphere";
    }
}
