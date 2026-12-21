package com.ruskserver.moveearth_addtional.flight;

import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BraceJointTest {
    private static Brace.End foot(int x, int z) {
        return new Brace.End(new BlockPos(x,0,z),Direction.UP,new Vec3(.5,1,.5));
    }
    private final Brace beam = new Brace(foot(0,0),foot(6,0),false);
    private final Brace branch = beam.join(foot(2,3),true,64);
    private static BraceData.Link link(Brace b) { return new BraceData.Link(b,null,"stone","stone",true); }

    @Test void aimRequiresAnExposedShaftInReach() {
        var a=beam.a().visual();
        var b=beam.b().visual();
        var eye=branch.visualTip().add(0,0,4);
        var look=new Vec3(0,0,-1);
        assertEquals(64,Brace.aim(eye,look,5,a,b));
        assertEquals(-1,Brace.aim(eye,look,3,a,b));
        assertEquals(-1,Brace.aim(eye,look.reverse(),5,a,b));
        assertEquals(-1,Brace.aim(eye.add(0,.22,0),look,5,a,b));
        assertEquals(-1,Brace.aim(a.add(.1,0,4),look,5,a,b));
        assertTrue(branch.fits());
        assertFalse(beam.join(foot(2,3),true,2).fits());
        assertFalse(beam.join(foot(2,3),true,257).fits());
        assertFalse(beam.join(foot(2,14),true,128).fits());
    }

    @Test void reactionAndWeightAreSplitWithoutDoublingCapacity() {
        var load = new BraceLoad(branch);
        assertTrue(load.paths(null).isEmpty());
        var support = new BraceLoad(beam);
        var paths=load.paths(support);
        assertEquals(2,paths.size());
        assertEquals(.75,paths.getFirst().share);
        assertEquals(.25,paths.getLast().share);
        assertEquals(beam.b(),paths.getLast().destination);
        assertEquals(branch.mass(),branch.feet().stream().mapToDouble(branch::weight).sum(),1e-9);
        double max=paths.stream().mapToDouble(path->path.crossing(Vec3.ZERO,true).limit(2000)).sum();
        assertEquals(beam.capacity(true),max,1e-9);
        assertTrue(load.peak()>1 && support.peak()>1);
    }

    @Test void saveAssembleAndSnapPreserveOnlyAttachedChildren() {
        var data=new BraceData();
        var crossing=new Brace(foot(2,-2),foot(2,2),true);
        data.add(link(branch));
        data.add(link(beam));
        data.add(link(crossing));
        data=BraceData.load(data.save(new CompoundTag(),null),null);
        assertEquals(link(branch),data.branches(link(beam)).getFirst());
        assertEquals(link(beam),data.nearest(beam.a(),null));
        assertEquals(link(branch),data.nearest(branch.a(),null));
        var p=new BlockPos(24000000,32,-24000000);
        data.assembled(Map.of(beam.a().pos(),p,beam.b().pos(),p.east(6),branch.a().pos(),p.offset(2,0,3)),UUID.randomUUID());
        assertEquals(branch,data.at(p.offset(2,0,3)).getFirst().brace().local(p));
        data.snap(beam,p);
        assertTrue(data.at(p.offset(2,0,3)).isEmpty());
        assertEquals(java.util.Set.of(link(crossing)),data.links);
    }

    @Test void missingSupportCannotLeaveAPhantomBrace() {
        var data=new BraceData();
        data.add(link(branch));
        assertTrue(BraceData.load(data.save(new CompoundTag(),null),null).links.isEmpty());
        data.add(link(beam));
        data.assembled(Map.of(beam.a().pos(),BlockPos.ZERO,beam.b().pos(),BlockPos.ZERO.east(6)),UUID.randomUUID());
        assertEquals(1,data.links.size());
        assertFalse(data.links.iterator().next().brace().branch());
    }
}
