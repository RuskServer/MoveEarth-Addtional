package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class OverheadNode extends BlockEntity {
    public record Link(BlockPos peer,int socket,long id,int paid) {}
    private final List<Link> links = new ArrayList<>(4);
    public OverheadNode(BlockPos pos,BlockState state) { super(Utilities.OVERHEAD.get(),pos,state); }

    public static OverheadNode at(Level level,BlockPos pos) {
        if (!level.hasChunkAt(pos)) return null;
        var s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof OverheadBlock b)) return null;
        var head = pos.above(b.height-1-s.getValue(OverheadBlock.PART));
        return level.getBlockEntity(head) instanceof OverheadNode node ? node : null;
    }

    public List<Link> links() { return Collections.unmodifiableList(links); }
    public Link link(BlockPos pos) {
        for (var l : links) if (l.peer.equals(pos)) return l;
        return null;
    }
    public OverheadNode peer(Link edge) {
        if (!level.hasChunkAt(edge.peer) || !(level.getBlockEntity(edge.peer) instanceof OverheadNode other)) return null;
        var back = other.link(worldPosition);
        return back!=null && back.id==edge.id ? other : null;
    }
    private int height() { return ((OverheadBlock)getBlockState().getBlock()).height; }
    static int capacity(int height){return height==1?3:1+height/2;}
    static Vec3 terminalContact(Vec3 center,Direction face,int socket){
        var across=face.getAxis().isHorizontal()?face.getClockWise():Direction.EAST;
        return center.relative(face,-.03125).relative(across,switch(socket){case 1 -> -.0625; case 2 -> .0625; default -> 0;});
    }
    public Vec3 contact(int socket) {
        var face = getBlockState().getValue(OverheadBlock.FACING);
        var center = worldPosition.getCenter();
        if (height()==1) return terminalContact(center,face,socket);
        double x = switch (height()) {
            case 3 -> socket==0 ? -.48 : .48;
            case 5 -> (socket-1)*.94;
            default -> (socket%2==0 ? -1 : 1)*(socket<2 ? 1.30 : 1.08);
        };
        return center.relative(face.getAxis().isHorizontal()?face.getClockWise():Direction.EAST,x)
                .add(0,.46875-(socket>=2 && height()==7 ? 1.16 : 0),0);
    }
    public int socket(BlockPos target) {
        var existing = link(target);
        if (existing!=null) return existing.socket;
        int best=-1;
        double distance=Double.MAX_VALUE;
        outer: for (int n=0;n<capacity(height());n++) {
            for (var edge:links) if (edge.socket==n) continue outer;
            double d=contact(n).distanceToSqr(target.getCenter());
            if (d<distance) { best=n; distance=d; }
        }
        return best;
    }

    void connect(OverheadNode other,int a,int b,int paid) {
        long id=level.random.nextLong();
        // Store each paid unit on just one endpoint, even if the other chunk is unloaded.
        links.add(new Link(other.worldPosition,a,id,paid-paid/2));
        other.links.add(new Link(worldPosition,b,id,paid/2));
        changed();
        other.changed();
    }
    void disconnect(Link edge) {
        var remote=peer(edge);
        if (!links.remove(edge)) return;
        int refund=edge.paid;
        if (remote!=null) {
            var back=remote.link(worldPosition);
            refund+=back.paid;
            remote.links.remove(back);
            remote.changed();
        }
        if (refund>0) Block.popResource(level,worldPosition,new ItemStack(SteamAge.MATERIALS.get("bare_copper_wire").get(),refund));
        changed();
    }
    void breakAll() { for (var edge:List.copyOf(links)) disconnect(edge); }
    // Release the local share when a formerly unloaded peer has disappeared.
    void prune() {
        for (var l:List.copyOf(links)) if (level.hasChunkAt(l.peer) && peer(l)==null) disconnect(l);
    }

    static boolean crosses(BlockPos a,BlockPos b,Predicate<BlockPos> allowed) {
        return BlockGetter.traverseBlocks(a.getCenter(),b.getCenter(),allowed,
                (test,p)-> test.test(p.immutable()) ? null : Boolean.FALSE, test->Boolean.TRUE);
    }
    static List<BlockPos> neighbors(ServerLevel level,BlockPos pos,Predicate<BlockPos> allowed) {
        if (!(level.getBlockState(pos).getBlock() instanceof OverheadBlock)
                || !(level.getBlockEntity(pos) instanceof OverheadNode node)) return List.of();
        List<BlockPos> out=new ArrayList<>(4);
        for (var l:node.links) {
            if (crosses(pos,l.peer,allowed) && node.peer(l)!=null) out.add(l.peer);
        }
        return out;
    }
    private void changed() {
        setChanged();
        ConduitNetwork.blockChanged(level,worldPosition);
        level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveWithoutMetadata(lookup); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
        super.saveAdditional(tag,lookup);
        var data=new ListTag();
        for (var l:links) {
            var t=new CompoundTag();
            t.putLong("peer",l.peer.asLong());
            t.putInt("socket",l.socket);
            t.putLong("id",l.id);
            t.putInt("paid",l.paid);
            data.add(t);
        }
        tag.put("wires",data);
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
        super.loadAdditional(tag,lookup);
        links.clear();
        var data=tag.getList("wires",Tag.TAG_COMPOUND);
        for (int i=0;i<data.size() && i<4;i++) {
            var t=data.getCompound(i);
            var p=BlockPos.of(t.getLong("peer"));
            int n=t.getInt("socket");
            if (n<0 || n>=capacity(height()) || links.stream().anyMatch(edge->edge.socket==n) || link(p)!=null || p.equals(worldPosition) || !p.closerThan(worldPosition,68)) continue;
            links.add(new Link(p,n,t.getLong("id"),Math.clamp(t.getInt("paid"),0,64)));
        }
    }
}
