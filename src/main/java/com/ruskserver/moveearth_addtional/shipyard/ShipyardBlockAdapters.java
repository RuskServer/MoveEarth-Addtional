package com.ruskserver.moveearth_addtional.shipyard;

import com.ruskserver.moveearth_addtional.industry.MachineTracking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Rebuild derived cannon connections; never copy ammunition, fuel or arbitrary block-entity NBT. */
public final class ShipyardBlockAdapters {
    private ShipyardBlockAdapters() { }
    public static void connected(ServerLevel level, BlockPos pos) {
        if (level.dimension().equals(ShipyardService.DESIGN)
                && level.getBlockEntity(pos) instanceof com.ruskserver.moveearth_addtional.tracks.TrackBlockEntity track)
            com.ruskserver.moveearth_addtional.tracks.TrackSystem.touch(track);
    }
    /** Complete only deferred structural bookkeeping; ordinary machine/BE ticks stay stopped. */
    /** Generated tracks retain the builder for the existing per-vehicle limit notices. */
    public static void built(ServerLevel level,BlockPos pos,java.util.UUID builder) {
        var entity = level.getBlockEntity(pos);
        MachineTracking.recordPlacement(entity, builder);
        if (entity instanceof com.ruskserver.moveearth_addtional.tracks.TrackBlockEntity track) {
            track.placer=builder;
            track.setChanged();
            com.ruskserver.moveearth_addtional.tracks.TrackSystem.placed(track,builder);
        }
    }
}
