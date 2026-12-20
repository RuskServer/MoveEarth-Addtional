package com.ruskserver.moveearth_addtional.client.flight;
import com.ruskserver.moveearth_addtional.flight.VoxelStyle;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VoxelSettingsTest {
    @Test void settingsPersistAndRespectTier(){
        var base=VoxelStyle.ALDER;
        assertTrue(base.exportable(1));
        assertFalse(base.exportable(0));
        var json=new com.google.gson.Gson();
        for(int side=0;side<4;side++)for(int type=0;type<3;type++)for(int mode=0;mode<3;mode++){
            var value=base.settings(side,type,mode).dimensions(750,450,21).with(0,base.panels().get(0));
            assertEquals(side,value.magSide());
            assertEquals(type,value.action());
            assertEquals(type==0?0:mode,value.fireMode());
            assertEquals(type==0,value.exportable(2));
            assertEquals(value,VoxelStyle.decode(value.pack()));
            assertEquals(value,json.fromJson(json.toJson(value),VoxelStyle.class));
        }
        assertEquals(base,VoxelStyle.decode(java.util.Arrays.copyOf(base.pack(),19)));
        for(int bad:new int[]{12,16,48,64,-1}){
            var packed=base.pack();packed[19]=bad;
            assertNull(VoxelStyle.decode(packed));
        }
    }
    @Test void fourSidesAndContact(){
        var base=VoxelStyle.ALDER;
        for(int side=0;side<4;side++){
            var value=base.settings(side,0,0);
            var bounds=VoxelView.Bounds.of(VoxelModel.boxes(value),4);
            assertTrue(switch(side){
                case 0->bounds.low()<0;
                case 1->bounds.high()>8;
                case 2->bounds.near()<-3;
                default->bounds.far()>3;
            });
            var layout=VoxelLayout.inspect(value);
            assertTrue(layout.contact().get(4)>0,layout.toString());
            assertEquals(-1,layout.contact().get(2));
        }
        var loose=base.with(1,base.panels().get(1).adjust(3,-8));
        assertEquals(0,VoxelLayout.inspect(loose).contact().get(1));
        var half=base.with(3,base.panels().get(3).adjust(5,2));
        int pct=VoxelLayout.inspect(half).contact().get(3);
        assertTrue(pct>0&&pct<100,"percent="+pct);
    }
}
