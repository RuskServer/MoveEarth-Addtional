package com.ruskserver.moveearth_addtional.shipyard;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import java.util.*;

/** Capture normal BlockItem placement, including secondary parts, inside one bounded design edit. */
public final class ShipyardEditTransaction implements AutoCloseable {
    private static final ThreadLocal<ShipyardEditTransaction> CURRENT=new ThreadLocal<>();
    private final ServerLevel level;
    private final BlockPos origin;
    private final ShipBlueprint design;
    private final ShipyardPaletteSettings palette;
    private final net.minecraft.server.level.ServerPlayer actor;
    private final BlockPos brokenTarget;
    private final List<net.minecraft.network.protocol.Packet<?>> ownEffects=new ArrayList<>();
    private final Map<BlockPos,BlockSnapshot> originals=new LinkedHashMap<>();
    private boolean denied,committed,reverting;
    private String rejectionKey;
    public static final class Rejected extends IllegalArgumentException {
        public final String messageKey;
        public Rejected(String key){super(key);messageKey=key;}
    }
    private void reject(String key){denied=true;if(rejectionKey==null)rejectionKey=key;}
    private int writes;
    public ShipyardEditTransaction(ServerLevel level,BlockPos origin,ShipBlueprint design) {
        this(level,origin,design,null,null);
    }
    public ShipyardEditTransaction(ServerLevel level,BlockPos origin,ShipBlueprint design,
                                  net.minecraft.server.level.ServerPlayer actor,BlockPos brokenTarget) {
        this.actor=actor;this.brokenTarget=brokenTarget==null?null:brokenTarget.immutable();
        if(CURRENT.get()!=null||!level.dimension().equals(ShipyardService.DESIGN))throw new IllegalStateException("Invalid design edit scope");
        this.level=level;this.origin=origin.immutable();this.design=design;
        this.palette=ShipyardStore.get(level.getServer()).palette();CURRENT.set(this);
    }
    /** Only the server-authorized edit transaction may place an unregistered template core.
     * Design-world membership alone must never bypass real vehicle ownership checks.
     */
    public static boolean isTemplatePlacement(ServerLevel level,BlockPos pos,
                                             net.minecraft.server.level.ServerPlayer player) {
        var edit=CURRENT.get();
        return edit!=null && edit.level==level && edit.actor==player && !edit.reverting
                && !edit.denied && !edit.committed && edit.originals.containsKey(pos);
    }

    /** Called before Level.setBlock so callbacks cannot modify another plot or the design floor. */
    public static boolean beforeSet(ServerLevel level,BlockPos pos,BlockState state) {
        var edit=CURRENT.get();if(edit==null)return true;
        if(edit.reverting){var old=edit.originals.get(pos);return level==edit.level&&old!=null&&old.getState().equals(state);}
        var rel=pos.subtract(edit.origin);
        if(level!=edit.level||rel.getX()<0||rel.getY()<0||rel.getZ()<0
                ||rel.getX()>=edit.design.width()||rel.getY()>=edit.design.height()||rel.getZ()>=edit.design.depth()){
            edit.reject("edit_outside");return false;
        }
        if (!state.isAir() && !ShipyardPalette.allowed(state, edit.palette)
                && !level.getBlockState(pos).is(state.getBlock())) {
            edit.reject("part_excluded");return false;
        }
        if(++edit.writes>32_768){edit.reject("limit");return false;}
        edit.originals.computeIfAbsent(pos.immutable(),p->BlockSnapshot.create(level.dimension(),level,p,18));
        return true;
    }
    public static boolean active(ServerLevel level) {
        var edit=CURRENT.get();return edit!=null&&edit.level==level&&!edit.reverting;
    }
    public boolean breakBlock(net.minecraft.server.level.ServerPlayer player,BlockPos pos) {
        if(!beforeSet(level,pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()))return false;
        var state=level.getBlockState(pos);if(state.isAir())return false;
        state.getBlock().playerWillDestroy(level,pos,state,player);
        return level.getBlockState(pos).isAir()||level.setBlock(pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3);
    }
    public void settle() {
        for(var pos:changedPositions())ShipyardBlockAdapters.connected(level,pos);
    }
    public static void rejectEntitySpawn(ServerLevel level) {
        var edit=CURRENT.get();if(edit!=null&&edit.level==level&&!edit.reverting)edit.reject("entity_part");
    }
    /** Native broadcasts exclude the actor because ordinary clients predict their own effects. */
    public static void relayOwnEffect(ServerLevel level,net.minecraft.world.entity.player.Player excluded,
                                      net.minecraft.network.protocol.Packet<?> packet) {
        var edit=CURRENT.get();
        if(edit==null||edit.level!=level||edit.actor==null||excluded!=edit.actor||edit.committed||edit.reverting)return;
        boolean relevant=packet instanceof net.minecraft.network.protocol.game.ClientboundSoundPacket
                ||(packet instanceof net.minecraft.network.protocol.game.ClientboundLevelEventPacket event
                    &&event.getType()==2001&&event.getPos().equals(edit.brokenTarget));
        if(relevant){if(edit.ownEffects.size()>=128)edit.reject("limit");else edit.ownEffects.add(packet);}
    }
    public ShipBlueprint result() {
        if(denied)throw new Rejected(rejectionKey);
        Map<BlockPos,BlockState> blocks=new LinkedHashMap<>(design.blocks());
        for(var pos:originals.keySet()) {
            var state=level.getBlockState(pos);var rel=pos.subtract(origin);
            if(state.isAir())blocks.remove(rel);else blocks.put(rel,state);
        }
        if(blocks.size()>ShipBlueprint.MAX_BLOCKS)throw new Rejected("limit");
        return new ShipBlueprint(design.id(),design.nation(),design.name(),design.width(),design.height(),design.depth(),
                Math.addExact(design.revision(),1),blocks,design.glue());
    }
    public Set<BlockPos> changedPositions(){return Set.copyOf(originals.keySet());}
    public void commit(){
        if(denied)throw new Rejected(rejectionKey);committed=true;
        // Reuse the actual native packets after all sound-event hooks and custom item sound overrides.
        for(var packet:ownEffects){
            if(packet instanceof net.minecraft.network.protocol.game.ClientboundSoundPacket sound)actor.connection.send(sound);
            else if(packet instanceof net.minecraft.network.protocol.game.ClientboundLevelEventPacket event)actor.connection.send(event);
        }
        ownEffects.clear();
    }
    @Override public void close() {
        try{if(!committed)rollback();}finally{ownEffects.clear();CURRENT.remove();}
    }
    private void rollback() {
        reverting=true;
        boolean capturing=level.captureBlockSnapshots,restoring=level.restoringBlockSnapshots;
        int start=level.capturedBlockSnapshots.size();
        level.captureBlockSnapshots=true;level.restoringBlockSnapshots=true;
        try {
            var snapshots=new ArrayList<>(originals.values());Collections.reverse(snapshots);
            for(var snapshot:snapshots){
                var pos=snapshot.getPos();var current=level.getBlockState(pos);
                level.setBlock(pos,snapshot.getState(),18);
                snapshot.restoreBlockEntity(level,pos);
                level.sendBlockUpdated(pos,current,snapshot.getState(),2);
            }
        }finally{
            level.capturedBlockSnapshots.subList(start,level.capturedBlockSnapshots.size()).clear();
            level.captureBlockSnapshots=capturing;level.restoringBlockSnapshots=restoring;
        }
    }
}
