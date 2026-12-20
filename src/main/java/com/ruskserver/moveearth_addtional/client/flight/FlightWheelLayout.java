package com.ruskserver.moveearth_addtional.client.flight;

/** Drawing and mouse hit testing use the same evenly spaced sector centers. */
record FlightWheelLayout(int mask) {
    int count() { return Integer.bitCount(mask); }
    double step() { return Math.TAU / Math.max(1,count()); }

    int action(int slot) {
        int remaining=mask;
        for (int i=0;i<slot;i++) remaining &= remaining-1;
        return remaining==0 ? -1 : Integer.numberOfTrailingZeros(remaining);
    }

    int select(double x, double y) {
        if (mask==0 || x*x+y*y<24*24) return -1;
        return Math.floorMod((int)Math.floor(Math.atan2(x,-y)/step()+.5),count());
    }
}
