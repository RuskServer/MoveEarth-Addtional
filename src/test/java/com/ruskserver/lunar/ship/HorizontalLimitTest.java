package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.physics.LunarPhysics.Vec;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HorizontalLimitTest {
    @Test void altitudeAndTouchingAreUnrestricted() {
        assertNull(HorizontalLimit.contact(new AABB(-400,-1000,-400,400,1500,400),400,new Vec(0,70,0)));
    }
    @Test void highSpeedCornerStopsOnlyOutwardComponents() {
        var hit = HorizontalLimit.contact(new AABB(-412,890,385,-391,904,404),400,new Vec(-60,4,25));
        assertEquals(new Vec(12,0,-4),hit.offset());
        assertEquals(new Vec(0,4,0),hit.velocity());
    }
    @Test void turningBackAndSlidingKeepSpeed() {
        var box = new AABB(397,12,-10,401,17,8);
        assertEquals(new Vec(0,-3,42), HorizontalLimit.contact(box,400,new Vec(20,-3,42)).velocity());
        var inward = new Vec(-20,7,42);
        assertEquals(inward, HorizontalLimit.contact(box,400,inward).velocity());
    }
}
