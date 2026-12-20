package com.ruskserver.moveearth_addtional.jobs;

import com.ruskserver.moveearth_addtional.compat.tacz.FieldCondition;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruskserver.moveearth_addtional.jobs.Soldier.*;
import static com.ruskserver.moveearth_addtional.jobs.SkillCatalog.SOLDIER;

class SoldierTrackTest {
    @Test void allForksEnforceBudgetExclusionHistoryAndRole() {
        for(int role=0;role<4;role++) for(int direction:new int[]{1,-1}) {
            int root=124+role*4;
            int first=direction>0 ? root+1 : 160+role*3;
            assertEquals(root,SkillCatalog.NODES.get(first).parent());
            int opposite=direction<0 ? root+1 : 160+role*3;
            var book=new SkillBook();
            for(int id=120;id<=123;id++) assertTrue(book.learn(SOLDIER,29,id,false));
            assertTrue(book.learn(SOLDIER,29,root,false));
            assertFalse(book.learn(SOLDIER,50,first+1,false));
            for(int i=0;i<3;i++) {
                int level=36+i*7;
                assertEquals(SOLDIER,SkillCatalog.actionJob(first+i));
                assertFalse(book.learn(SOLDIER,level-1,first+i,false));
                assertTrue(book.learn(SOLDIER,level,first+i,false));
                assertEquals(direction*(i+1),book.track());
                assertFalse(book.learn(SOLDIER,50,opposite,false));
            }
            book.leave();
            assertEquals(NONE,book.soldier());
            var tag=new CompoundTag();
            book.save(tag);
            var copy=new SkillBook();
            copy.load(tag,SOLDIER);
            assertEquals(25,copy.resume(50));
            assertEquals(new Soldier(4,-1),copy.soldier());
            assertTrue(copy.learn(SOLDIER,29,root,false));
            assertEquals(0,copy.track());
            assertFalse(copy.learn(SOLDIER,50,opposite,false));
            for(int i=0;i<3;i++) assertTrue(copy.learn(SOLDIER,50,first+i,false));
            assertEquals(new Soldier(4,42+role,3*direction),copy.soldier());
        }
    }
    @Test void supportBandsUseHalfOpenIntervalsAndMatchingCategories() {
        var middle=new Soldier(4,SUPPORT,3);
        var far=new Soldier(4,SUPPORT,-3);
        assertEquals(76,middle.damagePercent("mg",255));
        assertEquals(115,middle.damagePercent("mg",256));
        assertEquals(100,middle.damagePercent("mg",48*48));
        assertEquals(100,middle.damagePercent("sniper",1));
        assertEquals(76,far.damagePercent("dmr",1));
        assertEquals(100,far.damagePercent("sniper",32*32));
        assertEquals(115,far.damagePercent("dmr",64*64));
        assertEquals(100,far.damagePercent("mg",16*16));
        assertEquals(100,new Soldier(4,SUPPORT).damagePercent("mg",256));
    }
    @Test void tradeoffsStayBounded() {
        for(int d=-3;d<=3;d++) {
            var infantry=new Soldier(4,INFANTRY,d);
            assertEquals(50+d*10,infantry.wearReduction());
            assertEquals(90-d*15,infantry.supplyCap(30));
            var medic=new Soldier(4,MEDIC,d);
            assertEquals(d<0 ? 24+3*d : 24+8*d,medic.radius());
            assertEquals(1+Math.max(0,d),medic.interval());
            assertEquals(1-Math.min(0,d),medic.patients());
            var engineer=new Soldier(4,ENGINEER,d);
            var result=new FieldCondition(100,1000).repaired(engineer);
            assertEquals(990+d*2,result.maximum());
            assertEquals(500-Math.max(0,d)*60,result.current());
            assertEquals(500,new FieldCondition(50,500).repaired(engineer).maximum());
        }
    }
}
