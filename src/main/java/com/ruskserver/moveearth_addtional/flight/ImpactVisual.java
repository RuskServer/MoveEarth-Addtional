package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.flight.CannonEffectPackets.HitEffect;

/** Cosmetic sizes in world blocks. A long penetration path is not a spherical blast. */
public record ImpactVisual(double flash, double dust, int flashMillis, int dustMillis, int puffs) {
    public static ImpactVisual of(HitEffect type,int caliber,int broken,double reach,boolean machine) {
        double bore=Math.clamp((caliber-20)/440.,0,1);
        double damage=Math.sqrt(Math.clamp(broken,0,255));
        double size=switch(type) {
            case ENTITY -> .20+.24*bore;
            case DEFLECT -> .24+.48*bore;
            case PIERCE -> .45+1.2*bore+.16*damage;
            case BREACH -> .55+1.35*bore+.22*damage+.20*reach;
            case SURFACE -> .65+1.65*bore+.32*reach+.12*damage;
            case BLAST -> .80+2.25*bore+.48*reach+.29*damage;
        };
        boolean compact=type==HitEffect.DEFLECT || type==HitEffect.ENTITY;
        boolean large=broken>=12 || machine;
        return new ImpactVisual(size, size*(large?1.22:.86),
                compact?55:85+(int)(bore*100),compact?320:
                Math.min(5500,750+(int)(size*270)+(large?1200:0)),
                compact?2:Math.min(16,3+(int)size+(large?4:0)));
    }
}
