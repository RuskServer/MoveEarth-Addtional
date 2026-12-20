package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.flight.VoxelStyle;
import com.ruskserver.moveearth_addtional.flight.VoxelStyle.Panel;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class VoxelStudioTest {
    @Test void independentDecorationPositions(@TempDir Path dir) throws Exception {
        var base=VoxelStyle.ALDER.with(5,VoxelStyle.defaults(5,13,9));
        var original=VoxelModel.boxes(base);
        var front=VoxelView.Bounds.of(original,5,true);
        var support=original.stream().filter(b->b.part()==0).findFirst().orElseThrow();
        assertEquals(support.x()+support.w(),front.right(),.0001);
        assertEquals(support.y()+support.h(),front.low(),.0001);
        var moved=base.position(-8,3,8);
        assertEquals(VoxelView.Bounds.of(original,5),VoxelView.Bounds.of(VoxelModel.boxes(moved),5));
        assertEquals(front.left()-8,VoxelView.Bounds.of(VoxelModel.boxes(moved),5,true).left(),.0001);
        var rear=moved.with(5,moved.panels().get(5).adjust(3,4));
        assertEquals(VoxelView.Bounds.of(VoxelModel.boxes(moved),5,true),VoxelView.Bounds.of(VoxelModel.boxes(rear),5,true));
        assertEquals(rear,VoxelStyle.decode(rear.pack()));
        var store=new DesignPresets<>(dir.resolve("pair.json"),VoxelStyle.class);
        store.write("pair",null,rear);
        assertEquals(rear,store.read().get("pair"));
        var invalid=base.pack();
        invalid[5]|=9<<16;
        assertNull(VoxelStyle.decode(invalid));
        var json=new com.google.gson.Gson();
        var legacy=json.toJsonTree(base).getAsJsonObject();
        legacy.remove("front");
        assertEquals(base,json.fromJson(legacy,VoxelStyle.class));
    }
    @Test void presetRoundTrip(@TempDir Path dir) throws Exception {
        var store=new DesignPresets<>(dir.resolve("voxel.json"),VoxelStyle.class);
        var custom=VoxelStyle.FINCH.with(0,new Panel(7,11,0)).with(4,new Panel(0,3,4));
        store.write("custom",null,custom);
        assertEquals(custom,store.read().get("custom"));
        assertEquals(1,VoxelStyle.FINCH.panels().getFirst().shape());
    }
    @Test void rejectUnknownIndices(){
        assertNull(VoxelStyle.decode(new int[0]));
        for(int invalid:new int[]{-1,6,12<<4,5<<8,13<<11,65535}){
            var bad=VoxelStyle.ALDER.pack();bad[1]=invalid;
            assertNull(VoxelStyle.decode(bad));
        }
    }
    @Test void everyPanelRoundTrips(){
        for(int i=0;i<8;i++)for(int shape=0;shape<VoxelStyle.variants(i);shape++)
            for(int color=0;color<12;color++)for(int size=0;size<=4;size++){
                var custom=VoxelStyle.ALDER.with(i,new Panel(VoxelStyle.variantId(i,shape),color,size));
                assertEquals(custom,VoxelStyle.decode(custom.pack()));
            }
    }
    @Test void sharedGeometryHasVisibleSections(){
        for(int i=0;i<8;i++)for(int v=0;v<VoxelStyle.variants(i);v++){
            var style=VoxelStyle.FINCH.with(i,new Panel(VoxelStyle.variantId(i,v),2,2));
            var mesh=VoxelModel.boxes(style);
            assertSame(mesh,VoxelModel.boxes(VoxelStyle.decode(style.pack())));
            final int part=i;
            assertTrue(mesh.stream().anyMatch(box->box.part()==part));
            assertTrue(mesh.stream().allMatch(box->box.w()>0&&box.h()>0&&box.d()>0));
        }
    }
    @Test void allSixCrestsRespectEraVisibilityAndPresetStorage(@TempDir Path dir) throws Exception {
        var store=new DesignPresets<>(dir.resolve("crests.json"),VoxelStyle.class);
        var outlines=new java.util.HashSet<java.util.List<VoxelModel.Box>>();
        for(int i:new int[]{6,7,9,11,12,13}){
            var panel=VoxelStyle.defaults(5,i,0);
            var style=VoxelStyle.ALDER.with(5,panel);
            int tier=1+(i-6)/3;
            assertEquals(tier,style.required());
            assertTrue(style.exportable(tier));
            assertFalse(style.exportable(tier-1));
            assertEquals(1,style.with(5,panel.appearance(i,0,0,true)).required());
            assertTrue(VoxelLayout.inspect(style).contact().get(5)>=VoxelLayout.MIN_CONTACT);
            var art=VoxelModel.boxes(style).stream().filter(b->b.part()==5).toList();
            assertTrue(outlines.add(art));
            assertEquals(switch(i){case 7,11->12;case 9->9;default->11;},art.size());
            assertTrue(art.stream().anyMatch(VoxelModel.Box::companion));
            assertTrue(art.stream().allMatch(b->b.tile()>=0&&b.tile()<VoxelTrim.ROWS));
            var hidden=style.with(5,panel.appearance(i,0,0,true));
            assertTrue(VoxelModel.boxes(hidden).stream().noneMatch(b->b.part()==5));
            assertEquals(tier==3,art.stream().anyMatch(b->b.rgb()==VoxelModel.CYAN));
            store.write("look"+i,null,style);
            assertEquals(style,store.read().get("look"+i));
        }
        int[] bad=VoxelStyle.ALDER.pack();
        bad[5]|=15;
        assertNull(VoxelStyle.decode(bad));
    }
    @Test void retiredCrestsMigrateWithoutChangingOtherPanelSettings(){
        assertArrayEquals(new int[]{0,1,2,3,4,5,6,7,9,11,12,13},
                java.util.stream.IntStream.range(0,VoxelStyle.variants(5)).map(i->VoxelStyle.variantId(5,i)).toArray());
        var json=new com.google.gson.Gson();
        for(int[] pair:new int[][]{{8,6},{10,9},{14,12}})for(boolean hidden:new boolean[]{false,true}){
            var expected=VoxelStyle.ALDER.with(5,new Panel(pair[1],4,3,2,1,-1,2,3,4,hidden));
            var packed=expected.pack();
            packed[5]=(packed[5]&~15)|pair[0];
            assertEquals(expected,VoxelStyle.decode(packed));
            var preset=json.toJsonTree(expected).getAsJsonObject();
            preset.getAsJsonArray("panels").get(5).getAsJsonObject().addProperty("shape",pair[0]);
            assertEquals(expected,json.fromJson(preset,VoxelStyle.class));
        }
    }
    @Test void oldDataStillLoads(){
        int[] legacy=VoxelStyle.ALDER.panels().stream().mapToInt(p->p.shape()|(p.color()<<3)|(p.size()<<7)).toArray();
        assertEquals(VoxelStyle.ALDER,VoxelStyle.decode(legacy));
        var json=new com.google.gson.Gson();
        var old=json.toJsonTree(VoxelStyle.FINCH).getAsJsonObject();
        old.remove("caliber");
        old.getAsJsonArray("panels").forEach(p->p.getAsJsonObject().keySet().removeIf(k->!java.util.Set.of("shape","color","size").contains(k)));
        assertEquals(VoxelStyle.FINCH,json.fromJson(old,VoxelStyle.class));
    }
    @Test void mixedStylesRequireHighestVisibleTier(){
        var basic=VoxelStyle.ALDER;
        var mixed=basic.with(1,VoxelStyle.FINCH.panels().get(1));
        assertEquals(1,basic.required());assertEquals(2,mixed.required());
        assertEquals(1,mixed.with(1,new Panel(1,2,1,0,0,0,0,0,0,true)).required());
        assertThrows(IllegalArgumentException.class,()->basic.with(2,new Panel(0,1,2,0,0,0,0,0,0,true)));
    }
    @Test void extendedControlsAreBoundedAndPersistent(){
        var style=new VoxelStyle(VoxelStyle.FINCH.panels(),1234).with(0,new Panel(11,5,3,12,-5,5,8,-8,1,false));
        assertEquals("12.34 mm",style.label());
        assertEquals(style,VoxelStyle.decode(style.pack()));
        assertNotEquals(VoxelModel.boxes(style),VoxelModel.boxes(new VoxelStyle(style.panels(),3000)));
        for(int i=0;i<VoxelStyle.WORDS;i++){
            var bad=style.pack();bad[i]=Integer.MAX_VALUE;
            assertNull(VoxelStyle.decode(bad));
        }
    }
    @Test void hiddenPanelDisappears(){
        var v=VoxelStyle.ALDER.with(4,new Panel(0,0,2,0,0,0,0,0,0,true));
        assertTrue(VoxelModel.boxes(v).stream().noneMatch(box->box.part()==4));
        assertEquals(v,VoxelStyle.decode(v.pack()));
    }
    @Test void studioZoomIndependentOfOrientation(){
        var b=VoxelView.Bounds.of(VoxelModel.boxes(VoxelStyle.ALDER),-1);
        var home=VoxelView.studio(b,10,10,300,220,0,0,1);
        for(float angle:new float[]{.5f,1.57f,2.8f}){
            assertEquals(home.scale(),VoxelView.studio(b,10,10,300,220,angle,angle,1).scale());
            assertEquals(home.scale()*2,VoxelView.studio(b,10,10,300,220,angle,angle,2).scale());
        }
    }
    @Test void fixedMeshFollowsBodyAndIgnoresLegacyOffsets(){
        for(int length:new int[]{-5,0,5}){
            var style=VoxelStyle.ALDER.with(2,new Panel(0,1,2,0,length,3,5,4,-3,false))
                .with(6,new Panel(0,2,2,0,-length,0,8,-8,6,false));
            var mesh=VoxelModel.boxes(style);
            var b=VoxelView.Bounds.of(mesh,6);
            assertEquals(VoxelView.Bounds.of(mesh,2).right(),b.left(),.001);
            assertEquals(9,(b.low()+b.high())/2,1.1);
            assertEquals(-3,(b.near()+b.far())/2,.001);
            assertEquals(b,VoxelView.Bounds.of(VoxelModel.boxes(style.with(0,new Panel(1,0,1,0,5,0,0,0,0,true))),6));
        }
    }
    @Test void classicDetailIsSeparateAndSelectableWithBody(){
        var boxes=VoxelModel.boxes(VoxelStyle.ALDER);
        assertTrue(boxes.stream().anyMatch(b->b.animated()&&b.part()==2));
        assertTrue(boxes.stream().anyMatch(b->!b.animated()&&b.part()==2));
        assertTrue(VoxelModel.boxes(VoxelStyle.FINCH).stream().noneMatch(VoxelModel.Box::animated));
    }
    @Test void muzzleOptionsAndLegacyPresets(){
        assertEquals(3,VoxelStyle.variants(7));
        var gson=new com.google.gson.Gson();
        for(int i=0;i<6;i++){
            var old=VoxelStyle.ALDER.pack();
            old[7]=(old[7]&~15)|i;
            var value=VoxelStyle.decode(old);
            assertNotNull(value);
            assertEquals(new int[]{0,1,2,1,2,1}[i],value.panels().get(7).shape());
            assertEquals(1+i%2,value.required());
            var preset=gson.toJsonTree(VoxelStyle.ALDER).getAsJsonObject();
            preset.getAsJsonArray("panels").get(7).getAsJsonObject().addProperty("shape",i);
            assertEquals(value,gson.fromJson(preset,VoxelStyle.class));
            old[7]|=32768;
            var hidden=VoxelStyle.decode(old);
            assertTrue(hidden.panels().get(7).hidden());
            assertNull(VoxelView.Bounds.of(VoxelModel.boxes(hidden),7));
        }
        var bad=VoxelStyle.ALDER.pack();
        bad[7]=6;
        assertNull(VoxelStyle.decode(bad));
    }
    @Test void displayInputsSurviveEditingAndLegacyData(){
        var old=VoxelStyle.ALDER;
        var current=new VoxelStyle(old.panels(),765,385,75).with(1,new Panel(1,2,2));
        assertEquals("7.65 × 38.5 mm",current.sizeLabel());
        assertEquals(75,current.rounds());
        assertEquals(current,VoxelStyle.decode(current.pack()));
        var gson=new com.google.gson.Gson();
        assertEquals(current,gson.fromJson(gson.toJson(current),VoxelStyle.class));
        var json=gson.toJsonTree(old).getAsJsonObject();
        json.remove("caseTenths");json.remove("rounds");
        assertEquals(old,gson.fromJson(json,VoxelStyle.class));
        assertEquals(old,VoxelStyle.decode(java.util.Arrays.copyOf(old.pack(),17)));
        for(int index:new int[]{17,18}){
            var invalid=current.pack();
            invalid[index]=0;
            assertNull(VoxelStyle.decode(invalid));
            invalid[index]=index==17?1001:101;
            assertNull(VoxelStyle.decode(invalid));
        }
    }
    @Test void magazineSilhouettes(){
        assertEquals(0,VoxelModel.silhouette(0,11));
        assertEquals(1,VoxelModel.silhouette(0,12));
        assertEquals(2,VoxelModel.silhouette(0,24));
        assertEquals(2,VoxelModel.silhouette(0,49));
        assertEquals(2,VoxelModel.silhouette(0,50));
        assertEquals(2,VoxelModel.silhouette(0,100));
        assertEquals(3,VoxelModel.silhouette(2,100));
        assertEquals(2,VoxelModel.silhouette(1,100));
        for(int i=0;i<6;i++){
            var base=VoxelStyle.ALDER.with(4,new Panel(i,2,2));
            for(int count:new int[]{1,12,24,40,50,100}){
                var mesh=VoxelModel.boxes(new VoxelStyle(base.panels(),3000,1000,count));
                assertNotNull(VoxelView.Bounds.of(mesh,4));
                assertTrue(mesh.stream().allMatch(b->b.w()>0&&b.h()>0&&b.d()>0));
            }
        }
        var panels=VoxelStyle.ALDER.panels();
        var dimensions=VoxelView.Bounds.of(VoxelModel.boxes(new VoxelStyle(panels,500,250,12)),4);
        assertNotEquals(dimensions,VoxelView.Bounds.of(VoxelModel.boxes(new VoxelStyle(panels,800,250,12)),4));
        assertNotEquals(dimensions,VoxelView.Bounds.of(VoxelModel.boxes(new VoxelStyle(panels,500,550,12)),4));
    }
    @Test void classicSideDetailStaysCenteredWhenResized(){
        for(int height:new int[]{-5,0,5}){
            var base=VoxelStyle.ALDER;
            var mesh=VoxelModel.boxes(base.with(2,base.panels().get(2).adjust(1,height).adjust(4,3)));
            var detail=VoxelView.Bounds.of(mesh.stream().filter(VoxelModel.Box::animated).toList(),2);
            var stripe=mesh.stream().filter(b->b.part()==6).findFirst().orElseThrow();
            assertEquals(stripe.y()+stripe.h()/2,(detail.low()+detail.high())/2,.001);
        }
    }
    @Test void layoutScoreAndFills(){
        for(var base:java.util.List.of(VoxelStyle.ALDER,VoxelStyle.FINCH)){
            assertEquals(-2,base.panels().get(5).height());
            assertEquals(100,VoxelLayout.inspect(base).score(),VoxelLayout.inspect(base).toString());
            for(int i:new int[]{3,4}){
                var lower=base.with(i,base.panels().get(i).adjust(4,-6));
                var b=VoxelView.Bounds.of(VoxelModel.boxes(lower),i);
                assertEquals(0,b.high(),.03);
                assertEquals(100,VoxelLayout.inspect(lower).score(),VoxelLayout.inspect(lower).toString());
                assertEquals(lower,VoxelStyle.decode(lower.pack()));
            }
            var oldHeight=base.with(5,base.panels().get(5).adjust(1,0));
            assertEquals(0,VoxelStyle.decode(oldHeight.pack()).panels().get(5).height());
            assertEquals(base,base.with(4,base.panels().get(4).adjust(5,7)));
            var shifted=base.with(2,base.panels().get(2).adjust(5,5));
            var mag=VoxelView.Bounds.of(VoxelModel.boxes(shifted),4);
            assertEquals(5,(mag.near()+mag.far())/2,.001);
            var crossing=base.with(3,base.panels().get(3).adjust(3,8)).with(4,base.panels().get(4).adjust(3,-8));
            assertTrue(VoxelLayout.inspect(crossing).issues().stream().anyMatch(issue->issue.reason().equals("overlap")));
            var bad=base.with(1,base.panels().get(1).adjust(3,-8));
            assertTrue(VoxelLayout.inspect(bad).score()<100);
            assertTrue(VoxelLayout.inspect(base.with(4,base.panels().get(4).adjust(4,7))).score()<100);
            assertTrue(VoxelLayout.inspect(base.with(6,new Panel(0,0,2,0,0,0,0,0,0,true))).score()<100);
        }
    }
}
