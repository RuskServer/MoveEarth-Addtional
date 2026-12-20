package com.ruskserver.moveearth_addtional.industry;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AccumulatorShapeTest {
    @Test void onlyFullSquaresJoin() {
        for (int x=1; x<=5; x++) for (int y=1; y<=5; y++) for (int z=1; z<=17; z++) {
            var shape = AccumulatorShape.fit(x,y,z,x*y*z);
            if (x==y && x<=4 && z<=16) {
                assertEquals(x,shape.width());
                assertEquals(z,shape.length());
                assertEquals(1600*x*y*z,shape.capacity());
            } else assertEquals(AccumulatorShape.SINGLE,shape);
            assertEquals(AccumulatorShape.SINGLE,AccumulatorShape.fit(x,y,z,x*y*z-1));
        }
    }

    @Test void onlyCenterOfRearFaceAcceptsPipes() {
        for (int w=1; w<=4; w++) for (int l=1; l<=16; l++) {
            var shape = new AccumulatorShape(w,l);
            int count = 0;
            for (int x=0;x<w;x++) for (int y=0;y<w;y++) for (int z=0;z<l;z++) {
                if (!shape.port(x,y,z)) continue;
                assertEquals(l-1,z);
                assertTrue(x >= (w-1)/2 && x <= w/2);
                assertTrue(y >= (w-1)/2 && y <= w/2);
                count++;
            }
            assertEquals(w%2==0 ? 4 : 1,count);
        }
    }
}
