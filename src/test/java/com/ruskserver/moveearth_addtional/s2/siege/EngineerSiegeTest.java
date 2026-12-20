package com.ruskserver.moveearth_addtional.s2.siege;

import com.ruskserver.moveearth_addtional.jobs.Soldier;
import com.ruskserver.moveearth_addtional.s2.reinforcement.ReinforcementEntry;
import com.ruskserver.moveearth_addtional.s2.reinforcement.ReinforcementMaterial;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EngineerSiegeTest {
    @Test void roleAndTradeoff() {
        for(int rank=0;rank<=3;rank++) {
            for(int role:new int[]{-1,Soldier.INFANTRY,Soldier.SUPPORT,Soldier.MEDIC})
                assertEquals(0,new Soldier(4,role,-rank).siegeDamage());
            var combat=new Soldier(4,Soldier.ENGINEER,-rank);
            assertEquals(8+4*rank,combat.siegeDamage());
            assertEquals(10+2*rank,combat.kitCost());
            assertEquals(400,combat.kitRestore());
            assertEquals(8,new Soldier(4,Soldier.ENGINEER,rank).siegeDamage());
        }
        var entry=ReinforcementEntry.full(ReinforcementMaterial.COBBLESTONE);
        var max=new Soldier(4,Soldier.ENGINEER,-3);
        assertEquals(12,entry.damage(max.siegeDamage()).durability());
        assertEquals(0,entry.damage(max.siegeDamage()).damage(max.siegeDamage()).durability());
    }

    @Test void lookupCannotOpenSiegeOrBorrowAnotherCoresSiege() {
        var attacker=UUID.randomUUID();
        var defender=UUID.randomUUID();
        var core=core(defender);
        var tag=new CompoundTag();
        var record=new CompoundTag();
        var id=UUID.randomUUID();
        record.putUUID("Id",id);
        record.putUUID("Attacker",attacker);
        record.putUUID("Defender",defender);
        record.putUUID("Core",core.id());
        record.putString("Dimension","minecraft:overworld");
        record.putLong("Remaining",100);
        record.putString("Phase","ROLLING");
        var list=new ListTag();
        list.add(record);
        tag.put("Active",list);
        var data=SiegeSavedData.load(tag,null);
        assertEquals(id,data.activeNationAttack(attacker,core).id());
        assertNull(data.activeNationAttack(null,core));
        assertNull(data.activeNationAttack(attacker,null));
        assertNull(data.activeNationAttack(attacker,core(defender)));
        assertNull(data.activeNationAttack(UUID.randomUUID(),core));
        assertEquals(1,data.activeFor(defender).size());
        record.putBoolean("IndividualAttacker",true);
        assertNull(SiegeSavedData.load(tag,null).activeNationAttack(attacker,core));
    }
    private static TerritorySavedData.CoreRecord core(UUID defender) {
        return new TerritorySavedData.CoreRecord(UUID.randomUUID(),defender,UUID.randomUUID(),
                ResourceLocation.parse("minecraft:overworld"),BlockPos.ZERO,TerritorySavedData.CoreType.CAPITAL,
                5,TerritorySavedData.CoreState.ACTIVE,100,100,0,0);
    }
}
