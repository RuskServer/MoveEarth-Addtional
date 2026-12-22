package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PaintAreaTest {
    @Test void allFacesAndQuadrantsKeepOriginAndStayInPlane() {
        var pos = new BlockPos(-42, 19, -4);
        for (var face : Direction.values()) for (int width=1;width<=5;width++) {
            for(int bits=0;bits<8;bits++) {
                var hit = pos.getCenter().add((bits&1)==0?-.25:.25,(bits&2)==0?-.25:.25,(bits&4)==0?-.25:.25);
                var area = PaintArea.at(pos,face,hit,width);
                assertTrue(area.contains(pos));
                assertFalse(area.contains(pos.relative(face)));
                assertFalse(area.contains(pos.relative(face.getOpposite())));
                int count = 0;
                for(var q:BlockPos.betweenClosed(area.min(),area.max())) {
                    assertTrue(area.contains(q));
                    count++;
                }
                assertEquals(width*width,count);
                for (var axis:Direction.Axis.values()) if(axis!=face.getAxis()) {
                    int neg=pos.get(axis)-area.min().get(axis);
                    int posSide=area.max().get(axis)-pos.get(axis);
                    assertEquals(width%2==1?0:hit.get(axis)>pos.get(axis)+.5?1:-1,posSide-neg);
                }
            }
        }
    }
}
