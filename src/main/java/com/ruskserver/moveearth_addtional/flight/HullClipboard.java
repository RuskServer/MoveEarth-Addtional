package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.lunar.api.ShipCapture;
import com.ruskserver.lunar.api.ShipTransform;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;

/** Local geometry only. A clipboard never owns a live link, ship ID or material refund. */
public record HullClipboard(ShipCapture hull, List<Brace> braces) {
    private static final String KEY = "MoveEarthBraces";

    public HullClipboard {
        braces = List.copyOf(braces);
    }

    public static HullClipboard copy(ServerLevel level, ShipCapture hull) {
        var origin = hull.sourceOrigin();
        var cell = origin.offset(hull.blocks().keySet().iterator().next());
        var id = LunarShips.shipAtBacking(level,cell).orElseThrow();
        var data = BraceData.get(level);
        var local = new ArrayList<Brace>();
        for (var link : data.links) {
            if (!id.equals(link.ship()) || link.brace().branch() && !data.supported(link)) continue;
            var brace = link.brace().local(origin);
            if (brace.feet().stream().allMatch(e -> hull.blocks().containsKey(e.pos()))) local.add(brace);
        }
        return new HullClipboard(hull,local);
    }

    public CompoundTag save() {
        var tag = hull.save();
        if (!braces.isEmpty()) {
            var list = new ListTag();
            for (var brace : braces) list.add(BraceData.writeBrace(brace));
            tag.put(KEY,list);
        }
        return tag;
    }

    public static HullClipboard load(CompoundTag tag, HolderLookup.Provider registries) {
        var hull = ShipCapture.load(tag,registries);
        var list = tag.getList(KEY,Tag.TAG_COMPOUND);
        var local = new LinkedHashSet<Brace>();
        var counts = new HashMap<BlockPos,Integer>();
        var parents = new HashSet<List<Brace.End>>();
        for (var n : list) {
            var brace = BraceData.readBrace((CompoundTag)n);
            if (!brace.fits() || !local.add(brace)) throw new IllegalArgumentException("Invalid or duplicate brace");
            for (var end : brace.feet()) {
                if (!hull.blocks().containsKey(end.pos()) || !(end.offset().distanceToSqr(.5,.5,.5)<=3)
                        || counts.merge(end.pos(),1,Integer::sum)>6)
                    throw new IllegalArgumentException("Invalid brace attachment");
            }
            if (!brace.branch()) parents.add(brace.feet());
        }
        for (var brace : local)
            if (brace.branch() && !parents.contains(List.of(brace.b(),brace.far())))
                throw new IllegalArgumentException("Missing brace support");
        return new HullClipboard(hull,List.copyOf(local));
    }

    public UUID paste(ServerLevel level, ShipTransform transform) {
        var id = LunarShips.paste(level,hull,transform);
        if (braces.isEmpty()) return id;
        var data = BraceData.get(level);
        var added = new ArrayList<BraceData.Link>();
        try {
            var origin = LunarShips.backingBlock(level,id,BlockPos.ZERO).orElseThrow(
                    () -> new IllegalStateException("Missing pasted ship origin"));
            for (var local : braces) {
                var b = local.local(origin.multiply(-1));
                var link = new BraceData.Link(b,id,BraceData.block(level,b.a().pos()),
                        BraceData.block(level,b.b().pos()),false);
                data.add(link);
                added.add(link);
            }
            return id;
        } catch (RuntimeException failure) {
            added.forEach(data::remove);
            LunarShips.remove(level,id);
            throw new IllegalStateException("Could not restore braces",failure);
        }
    }
}
