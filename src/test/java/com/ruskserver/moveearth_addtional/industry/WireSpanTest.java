package com.ruskserver.moveearth_addtional.industry;

import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WireSpanTest {
    @Test void costIncludesHeightButNotSag() {
        assertEquals(24,new WireSpan(Vec3.ZERO,new Vec3(24,0,0)).cost());
        assertEquals(25,new WireSpan(Vec3.ZERO,new Vec3(24,.1,0)).cost());
        assertEquals(5,new WireSpan(Vec3.ZERO,new Vec3(3,4,0)).cost());
        assertEquals(1,new WireSpan(Vec3.ZERO,new Vec3(.3,0,0)).cost());
    }
    @Test void wireHangsBetweenContacts() {
        var s=new WireSpan(new Vec3(1,5,1),new Vec3(21,7,1));
        assertEquals(s.start(),s.point(0));
        assertEquals(s.end(),s.point(1));
        assertEquals(4.5,s.point(.5).y,1e-6);
        assertEquals(4,new WireSpan(Vec3.ZERO,new Vec3(0,8,0)).point(.5).y,1e-6);
    }
}
