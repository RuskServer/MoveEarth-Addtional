package com.ruskserver.moveearth_addtional.s2.combat;

import java.util.UUID;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CombatAssistsTest {
    private static final Vec3 LOOK = new Vec3(0, 0, 1);

    @Test void onlySmallMisses() {
        var box = new AABB(.08, -1, 10, .68, 1, 10.6);
        assertTrue(box.contains(BulletMagnetism.correction(Vec3.ZERO, LOOK, box)));
        assertNull(BulletMagnetism.correction(Vec3.ZERO, LOOK, box.move(-.3, 0, 0)));
        assertNull(BulletMagnetism.correction(Vec3.ZERO, LOOK, box.move(.2, 0, 0)));
        assertNull(BulletMagnetism.correction(Vec3.ZERO, LOOK, box.move(0, 0, -9)));
        assertNull(BulletMagnetism.correction(Vec3.ZERO, LOOK, box.move(0, 0, 45)));
        assertNull(BulletMagnetism.correction(Vec3.ZERO, LOOK, box.move(0, 0, -20)));
    }

    @Test void strongestEligibleAllyOnly() {
        var credit = new AssistCredit();
        var a = new UUID(0, 1);
        var b = new UUID(0, 2);
        var killer = new UUID(0, 3);
        credit.add(killer, 10, .7f);
        credit.add(a, 10, .12f);
        credit.add(a, 10, .12f);
        assertNull(credit.best(10, killer, id -> true));
        credit.add(a, 11, .12f);
        credit.add(b, 11, .24f);
        assertEquals(a, credit.best(11, killer, id -> true));
        credit.add(b, 12, .1f);
        assertEquals(b, credit.best(12, killer, id -> true));
        assertEquals(a, credit.best(12, killer, a::equals));
        assertNull(credit.best(62, killer, id -> true));
    }
}
