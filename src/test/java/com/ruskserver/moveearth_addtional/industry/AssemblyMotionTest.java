package com.ruskserver.moveearth_addtional.industry;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AssemblyMotionTest {
    @Test void stages(){
        assertEquals(new AssemblyMotion(0,0,0,0),AssemblyMotion.sample(0,false));
        assertEquals(new AssemblyMotion(1,0,0,0),AssemblyMotion.sample(15,false));
        assertEquals(new AssemblyMotion(1,1,0,0),AssemblyMotion.sample(26,false));
        assertEquals(new AssemblyMotion(1,1,1,1),AssemblyMotion.sample(52,false));
    }

    @Test void dismantlingRetracesAssemblyIncludingLatePackets(){
        for(int i=-8;i<=216;i++){
            float t=i*.25f;
            var m=AssemblyMotion.sample(t,false);
            assertEquals(m,AssemblyMotion.sample(52-t,true));
            assertTrue(0<=m.fade() && m.fade()<=m.build() && m.build()<=m.dissolve() && m.dissolve()<=m.field() && m.field()<=1);
        }
    }
}
