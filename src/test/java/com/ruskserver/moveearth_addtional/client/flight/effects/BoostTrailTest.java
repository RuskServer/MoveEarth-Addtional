package com.ruskserver.moveearth_addtional.client.flight.effects;

import net.minecraft.client.ParticleStatus;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BoostTrailTest {
    @AfterEach void reset() { BoostTrail.clear(); }

    @Test void expiresEvenAfterLosingTheShip() {
        BoostTrail.begin(0,ParticleStatus.ALL);
        new BoostTrail().sample(Vec3.ZERO,0,1,-1,true);
        BoostTrail.begin(13,ParticleStatus.ALL);
        assertFalse(BoostTrail.empty());
        BoostTrail.begin(14,ParticleStatus.ALL);
        assertTrue(BoostTrail.empty());
    }

    @Test void teleportCannotDrawAcrossTheWorld() {
        BoostTrail.begin(0,ParticleStatus.ALL);
        var t = new BoostTrail();
        t.sample(new Vec3(0,1,0),0,1,-1,false);
        t.sample(new Vec3(50,1,0),1,1,-1,false);
        // No vertices should be submitted until another nearby sample arrives.
        BoostTrail.draw(null,new Matrix4f(),Vec3.ZERO,1);
        BoostTrail.begin(2,ParticleStatus.MINIMAL);
        assertTrue(BoostTrail.empty());
    }
}
