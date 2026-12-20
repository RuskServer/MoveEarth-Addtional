package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData.DiplomacyRelation;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TurretCombatTest {
    @Test void onlyExplicitEnemiesAreEligible() {
        var own = UUID.randomUUID();
        var other = UUID.randomUUID();
        for (var relation : DiplomacyRelation.values()) {
            assertEquals(relation == DiplomacyRelation.HOSTILE, TurretCombat.hostile(own, other, relation));
            assertFalse(TurretCombat.hostile(own, own, relation));
            assertFalse(TurretCombat.hostile(own, null, relation));
            assertFalse(TurretCombat.hostile(null, other, relation));
        }
    }
}
