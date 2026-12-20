package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.*;

public final class BraceData extends SavedData {
    record Link(Brace brace, UUID ship, String first, String second, boolean paid) {}
    private final Map<BlockPos,List<Link>> index = new HashMap<>();
    final Set<Link> links = new LinkedHashSet<>();
    private final Map<UUID,Long> revisions = new HashMap<>();
    private final Map<BlockPos,Double> weights = new HashMap<>();
    private static final Factory<BraceData> FACTORY = new Factory<>(BraceData::new, BraceData::load, null);

    public static BraceData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY,"moveearth_braces");
    }

    List<Link> at(BlockPos p) { return index.getOrDefault(p,List.of()); }
    Link nearest(Brace.End hit, Boolean steel) {
        Link best=null;
        double distance=.35*.35;
        for(var link:at(hit.pos())){
            var b=link.brace();
            if(steel!=null && steel!=b.steel())continue;
            var end=b.a().pos().equals(hit.pos())?b.a():b.b();
            if(end.face()!=hit.face())continue;
            double d=end.offset().distanceToSqr(hit.offset());
            if(d<distance){distance=d;best=link;}
        }
        return best;
    }

    static String block(ServerLevel level, BlockPos pos) {
        return BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
    }
    static boolean valid(ServerLevel level, Link l) {
        return matches(level,l.brace.a().pos(),l.first,l.ship) && matches(level,l.brace.b().pos(),l.second,l.ship);
    }
    private static boolean matches(ServerLevel level, BlockPos p, String id, UUID ship) {
        if (ship != null) {
            var current = LunarShips.shipAtBacking(level,p);
            if (current.isEmpty()) return LunarShips.exists(level,ship);
            if (!ship.equals(current.get())) return false;
        }
        if (!level.hasChunkAt(p)) return true;
        return id.equals(block(level,p));
    }
    public void assembled(Map<BlockPos,BlockPos> moves, UUID id) {
        if (links.isEmpty()) return;
        var moving = new LinkedHashSet<Link>();
        for (var pos : moves.keySet()) moving.addAll(at(pos));
        for (var l : moving) {
            var b = l.brace;
            var a1 = moves.get(b.a().pos());
            var b1 = moves.get(b.b().pos());
            remove(l);
            if (a1 != null && b1 != null)
                add(new Link(new Brace(b.a().move(a1),b.b().move(b1),b.steel()),id,l.first,l.second,l.paid));
        }
    }
    void add(Link l) {
        if (!links.add(l)) return;
        for (var end : List.of(l.brace.a(),l.brace.b())) {
            index.computeIfAbsent(end.pos(), k -> new ArrayList<>()).add(l);
            if (l.ship != null) weights.merge(end.pos(),l.brace.mass()/2,Double::sum);
        }
        changed(l);
    }
    void remove(Link l) {
        if (!links.remove(l)) return;
        for (var end : List.of(l.brace.a(),l.brace.b())) {
            var list = index.get(end.pos());
            list.remove(l);
            if (list.isEmpty()) { index.remove(end.pos()); weights.remove(end.pos()); }
            else if (l.ship != null) weights.merge(end.pos(),-l.brace.mass()/2,Double::sum);
        }
        changed(l);
    }
    private void changed(Link l) {
        if (l.ship != null) revisions.merge(l.ship,1L,Long::sum);
        setDirty();
    }
    List<Brace> local(LunarForceController.Frame frame) {
        if (!revisions.containsKey(frame.id())) return List.of();
        var list = new ArrayList<Brace>();
        for (var link : links) if (frame.id().equals(link.ship)) {
            var b = link.brace.local(frame.backingOrigin());
            if (frame.blocks().containsKey(b.a().pos()) && frame.blocks().containsKey(b.b().pos())) list.add(b);
        }
        return list;
    }
    void snap(Brace local, BlockPos origin) {
        for (var l : at(local.a().pos().offset(origin))) if (l.brace.local(origin).equals(local)) {
            remove(l);
            return;
        }
    }

    public static final LunarBlockMass MASS = new LunarBlockMass() {
        public long revision(ServerLevel level, BoundingBox box) {
            var data = get(level);
            if (data.revisions.isEmpty()) return 0;
            return LunarShips.shipAtBacking(level,new BlockPos(box.minX(),box.minY(),box.minZ()))
                    .map(id -> data.revisions.getOrDefault(id,0L)).orElse(0L);
        }
        public double addedMass(ServerLevel level, BlockPos p) { return get(level).weights.getOrDefault(p,0.0); }
    };

    private static CompoundTag write(Brace.End e) {
        var t = new CompoundTag();
        t.putLong("Pos",e.pos().asLong());
        t.putInt("Face",e.face().get3DDataValue());
        t.putDouble("X",e.offset().x); t.putDouble("Y",e.offset().y); t.putDouble("Z",e.offset().z);
        return t;
    }
    private static Brace.End read(CompoundTag t) {
        return new Brace.End(BlockPos.of(t.getLong("Pos")),Direction.from3DDataValue(t.getInt("Face")),
                new Vec3(t.getDouble("X"),t.getDouble("Y"),t.getDouble("Z")));
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var arr = new ListTag();
        for (var l : links) {
            var t = new CompoundTag();
            t.put("A",write(l.brace.a())); t.put("B",write(l.brace.b()));
            t.putString("First",l.first); t.putString("Second",l.second);
            if (l.ship != null) t.putUUID("Ship",l.ship);
            t.putBoolean("Steel",l.brace.steel()); t.putBoolean("Paid",l.paid);
            arr.add(t);
        }
        tag.put("Links",arr);
        return tag;
    }
    static BraceData load(CompoundTag t, HolderLookup.Provider registries) {
        var data = new BraceData();
        for (var entry : t.getList("Links",Tag.TAG_COMPOUND)) {
            var n = (CompoundTag)entry;
            var b = new Brace(read(n.getCompound("A")),read(n.getCompound("B")),n.getBoolean("Steel"));
            if (b.fits()) data.add(new Link(b,n.hasUUID("Ship") ? n.getUUID("Ship") : null,
                    n.getString("First"),n.getString("Second"),n.getBoolean("Paid")));
        }
        data.setDirty(false);
        return data;
    }
}
