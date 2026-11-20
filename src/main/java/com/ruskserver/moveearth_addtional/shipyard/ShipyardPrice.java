package com.ruskserver.moveearth_addtional.shipyard;

/** Fixed tenths of TC. Jobs income is a balancing reference, never an input to a quote. */
public final class ShipyardPrice {
    public enum Grade {
        STRUCTURAL(1), FUNCTIONAL(10), EXPENSIVE(50);
        public final int tenths;
        Grade(int tenths) { this.tenths=tenths; }
    }
    public record Breakdown(int structural, int functional, int expensive) {
        public Breakdown {
            if(structural<0 || functional<0 || expensive<0) throw new IllegalArgumentException("Negative count");
        }
        public long tenths() { return (long)structural+10L*functional+50L*expensive; }
        public long total() { return (tenths()+9)/10; }
    }
    private ShipyardPrice() { }
}
