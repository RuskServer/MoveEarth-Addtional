package com.ruskserver.moveearth_addtional.jobs;

import com.ruskserver.moveearth_addtional.compat.tacz.FieldCondition;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruskserver.moveearth_addtional.jobs.SkillCatalog.SOLDIER;
import static com.ruskserver.moveearth_addtional.jobs.Soldier.*;

class SoldierTest {
    @Test void choiceRequiresTrainingAndRestoresOnlyAfterRetraining() {
        for(int id=124;id<=136;id+=4) {
            var book=new SkillBook();
            assertFalse(book.learn(SOLDIER,50,id,false));
            for(int i=120;i<=123;i++) assertTrue(book.learn(SOLDIER,50,i,false));
            assertEquals(new Soldier(4,-1),book.soldier());
            assertFalse(book.learn(SOLDIER,28,id,false));
            assertTrue(book.learn(SOLDIER,29,id,false));
            var expected=new Soldier(4,42+(id-124)/4);
            assertEquals(expected,book.soldier());
            assertFalse(book.learn(SOLDIER,35,id+1,true));
            for(int other=124;other<=136;other+=4) assertFalse(book.learn(SOLDIER,50,other,true));
            book.leave();
            assertEquals(NONE,book.soldier());
            var tag=new CompoundTag();
            book.save(tag);
            book=new SkillBook();
            book.load(tag,SOLDIER);
            assertEquals(25,book.resume(50));
            assertEquals(new Soldier(2,-1),book.soldier());
            for(int i=122;i<=123;i++) assertTrue(book.learn(SOLDIER,50,i,false));
            assertFalse(book.learn(SOLDIER,50,id==124?128:124,false));
            assertTrue(book.learn(SOLDIER,50,id,false));
            assertEquals(expected,book.soldier());
        }
    }
    @Test void categoriesAndWear() {
        assertTrue(allows(-1,"custom"));
        for(int role=42;role<=45;role++) {
            assertTrue(allows(role,"pistol"));
            assertFalse(allows(role,"custom"));
            assertEquals(role==SUPPORT,allows(role,"dmr"));
            assertEquals(role==INFANTRY,allows(role,"rifle"));
            assertEquals(role==ENGINEER,allows(role,"rpg"));
            assertEquals(role==ENGINEER||role==MEDIC,allows(role,"smg"));
        }
        var state=new FieldCondition(500,1000);
        assertEquals(475,state.death(new Soldier(4,INFANTRY).wearReduction()).current());
        assertEquals(460,state.death(new Soldier(4,MEDIC).wearReduction()).current());
        assertEquals(990,state.repaired(true).maximum());
        assertEquals(980,state.repaired().maximum());
    }
}
