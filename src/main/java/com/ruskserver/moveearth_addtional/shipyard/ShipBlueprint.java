package com.ruskserver.moveearth_addtional.shipyard;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import java.util.*;

/** Immutable draft/revision content. Offsets never encode world ownership or item data. */
public record ShipBlueprint(UUID id, UUID nation, String name, int width, int height, int depth,
                            int revision, Map<BlockPos,BlockState> blocks, List<ShipyardGlueRegion> glue) {
    public ShipBlueprint(UUID id,UUID nation,String name,int width,int height,int depth,int revision,Map<BlockPos,BlockState> blocks){
        this(id,nation,name,width,height,depth,revision,blocks,List.of());
    }
    public static final int MAX_BLOCKS=4096;
    public ShipBlueprint {
        Objects.requireNonNull(id); Objects.requireNonNull(nation); Objects.requireNonNull(name);
        if(name.isBlank() || name.length()>48 || width<1 || height<1 || depth<1
                || width>63 || height>64 || depth>63 || blocks.size()>MAX_BLOCKS || revision<0)
            throw new IllegalArgumentException("Invalid blueprint limits");
        Map<BlockPos,BlockState> copy=new LinkedHashMap<>();
        blocks.forEach((p,s)->{if(p.getX()<0 || p.getY()<0 || p.getZ()<0 || p.getX()>=width
                || p.getY()>=height || p.getZ()>=depth || s.isAir())
            throw new IllegalArgumentException("Invalid blueprint block"); copy.put(p.immutable(),s);});
        blocks=Collections.unmodifiableMap(copy);
        glue=List.copyOf(glue);
        if(glue.size()>ShipyardGlueRegion.MAX_REGIONS||new HashSet<>(glue).size()!=glue.size())throw new IllegalArgumentException("Glue region limit or duplicate");
        for(var region:glue)if(!region.within(width,height,depth))throw new IllegalArgumentException("Glue outside design");
    }
    public ShipBlueprint expandedTo(int availableWidth,int availableHeight,int availableDepth) {
        var size=new ShipyardDesignSize(width,height,depth).expandedTo(availableWidth,availableHeight,availableDepth);
        if(size.width()==width&&size.height()==height&&size.depth()==depth)return this;
        return new ShipBlueprint(id,nation,name,size.width(),size.height(),size.depth(),Math.addExact(revision,1),blocks,glue);
    }
    public boolean buildable() {
        if(blocks.isEmpty() || blocks.values().stream().filter(s->s.is(ModBlocks.VEHICLE_CORE.get())).count()!=1) return false;
        Set<ShipyardGlueRegion> visitedGlue=new HashSet<>();
        Set<BlockPos> seen=new HashSet<>();ArrayDeque<BlockPos> q=new ArrayDeque<>();q.add(blocks.keySet().iterator().next());
        while(!q.isEmpty()){BlockPos p=q.remove();if(!seen.add(p))continue;
            for(var region:glue)if(region.contains(p)&&visitedGlue.add(region))
                for(var glued:blocks.keySet())if(!seen.contains(glued)&&region.contains(glued))q.add(glued);
            for(var d:net.minecraft.core.Direction.values()){
            BlockPos n=p.relative(d);if(blocks.containsKey(n)&&!seen.contains(n))q.add(n);}}
        return seen.size()==blocks.size();
    }
    public boolean hasExcludedParts(ShipyardPaletteSettings palette) {
        return blocks.values().stream().anyMatch(state -> !ShipyardPalette.allowed(state, palette));
    }
    public ShipyardPrice.Breakdown price() {
        int structural=0,functional=0,expensive=0;
        for(var state:blocks.values()) switch(ShipyardPalette.grade(state)) {
            case STRUCTURAL -> structural++;
            case FUNCTIONAL -> functional++;
            case EXPENSIVE -> expensive++;
        }
        return new ShipyardPrice.Breakdown(structural,functional,expensive);
    }
    public long cost() { return price().total(); }
}
