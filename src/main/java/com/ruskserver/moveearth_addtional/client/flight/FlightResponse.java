package com.ruskserver.moveearth_addtional.client.flight;

/** Speed in blocks/sec, time in game ticks. Keep the optical response independent of frame rate. */
public record FlightResponse(double fov, double fringe, double boost, double shake, double pull, double yaw) {
    static final FlightResponse NONE = new FlightResponse(0,0,0,0,0,0);
    private static final double[] SPEED = {40,60,100,150,200};
    private static final double[] ANGLE = {0,3,6,10,14};
    private static final double[] SPLIT = {0,.3,.8,1.5,2.5};

    private static double curve(double v, double[] values) {
        if (v <= SPEED[0]) return 0;
        for (int i=1;i<SPEED.length;i++) {
            if (v <= SPEED[i]) {
                double t = (v-SPEED[i-1])/(SPEED[i]-SPEED[i-1]);
                return values[i-1]+t*(values[i]-values[i-1]);
            }
        }
        return values[values.length-1];
    }

    public static double launchPulse(double ticks) {
        if (ticks < 0 || ticks >= 20) return 0;
        double t = Math.clamp((ticks - 6) / 14, 0, 1);
        return 1 - t*t*(3-2*t);
    }

    static FlightResponse at(double speed, double density, double ignitionAge, double burn,
                             double impulse, double yaw, double strength) {
        if (strength <= 0) return NONE;
        double t = Math.clamp((ignitionAge-1.4)/2.6,0,1);
        double ramp = t*t*(3-2*t);
        double kick = 1-Math.clamp((ignitionAge-4)/6,0,1);
        double boost = burn*ramp*(.55+.45*kick);
        double dip = Math.sin(Math.PI*Math.clamp(ignitionAge/1.8,0,1));
        double flow = curve(speed,SPLIT);
        return new FlightResponse(strength*(curve(speed,ANGLE)+6*boost-1.6*dip),
                strength*(flow+2*boost), strength*boost,
                strength*(flow*.035*density+burn*(.06+.24*kick)),
                strength*(.08*boost+.045*impulse), strength*yaw);
    }
}
