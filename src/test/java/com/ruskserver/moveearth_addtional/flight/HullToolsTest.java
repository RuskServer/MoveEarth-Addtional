package com.ruskserver.moveearth_addtional.flight;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HullToolsTest {
    @Test void planeCrossesCornersButCannotFoldOntoAdjacentFaces() {
        var o=BlockPos.ZERO;
        var material=Set.of(o,o.east(),o.north().west(),o.south().south(),o.above(),o.below());
        assertEquals(Set.of(o,o.east(),o.north().west()),Set.copyOf(BuildersWand.plane(o,Direction.UP,material::contains)));
        assertEquals(Set.of(o,o.above(),o.below()),Set.copyOf(BuildersWand.plane(o,Direction.EAST,material::contains)));
        assertTrue(BuildersWand.plane(o,Direction.WEST,p->false).isEmpty());
    }

    @Test void allFacesHaveBoundedConnectedBreadthFirstOrder() {
        var root=new BlockPos(-16,72,31);
        for(var face:Direction.values()) {
            var plane=BuildersWand.plane(root,face,p->true);
            assertEquals(64,Set.copyOf(plane).size());
            int previous=0;
            for(var cell:plane) {
                assertEquals(root.get(face.getAxis()),cell.get(face.getAxis()));
                var delta=cell.subtract(root);
                int radius=Math.max(Math.abs(delta.getX()),Math.max(Math.abs(delta.getY()),Math.abs(delta.getZ())));
                assertTrue(radius>=previous);
                previous=radius;
            }
        }
    }

    @Test void scannerKeepsOnlyTheWorstLoadPerBlockAndBoundsThePacket() {
        var sample=new StressGoggles.Sample();
        sample.record(BlockPos.ZERO,.4999);
        assertTrue(sample.points().isEmpty());
        sample.record(BlockPos.ZERO,.75);
        sample.record(BlockPos.ZERO,1.10);
        sample.record(BlockPos.ZERO,.50);
        assertEquals(1,sample.points().size());
        assertEquals(110,sample.points().getFirst().percent());
        for(int x=1;x<=100;x++) sample.record(new BlockPos(x,0,0),x*.05);
        var points=sample.points();
        assertEquals(48,points.size());
        assertEquals(255,points.getFirst().percent());
        assertTrue(points.getLast().percent()>110);
    }

    @Test void previewPreservesBackingCoordinatesFacesAndHands() {
        var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            for(var hand:net.minecraft.world.InteractionHand.values()) for(var face:Direction.values()) {
                var aim=new WandPreview.Aim(new BlockPos(-1000392,240,168),face,hand);
                WandPreview.Aim.CODEC.encode(buf,aim);
                assertEquals(aim,WandPreview.Aim.CODEC.decode(buf));
                assertFalse(buf.isReadable());
            }
        } finally { buf.release(); }
    }

    @Test void rejectOversizedPreviewBeforeReadingBlocks() {
        var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            var aim=new WandPreview.Aim(BlockPos.ZERO,Direction.WEST,net.minecraft.world.InteractionHand.MAIN_HAND);
            WandPreview.Aim.CODEC.encode(buf,aim);
            buf.writeResourceLocation(net.minecraft.resources.ResourceLocation.withDefaultNamespace("overworld"));
            buf.writeVarInt(12).writeVarInt(64).writeByte(65);
            assertThrows(IllegalArgumentException.class,()->WandPreview.View.CODEC.decode(buf));
        } finally { buf.release(); }
    }
}
