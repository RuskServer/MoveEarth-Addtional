package com.ruskserver.moveearth_addtional.s2.map;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import com.ruskserver.moveearth_addtional.terrainlod.TerrainCell;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

import java.util.HashMap;
import java.util.Map;

/** The same top-down surface palette for live chunks and fully generated 1.21.1 chunk saves. */
public final class WorldMapSurface {
    private static final Codec<PalettedContainerRO<BlockState>> BLOCKS = PalettedContainer.codecRO(
            Block.BLOCK_STATE_REGISTRY, BlockState.CODEC, PalettedContainer.Strategy.SECTION_STATES,
            Blocks.AIR.defaultBlockState());

    private WorldMapSurface() { }

    static int[] live(LevelChunk chunk) { return liveColumns(chunk).raster(); }

    static Columns liveColumns(LevelChunk chunk) {
        return new Columns(chunk.getPos(), chunk.getMinBuildHeight(),
                (x, z) -> chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z),
                (x, z) -> chunk.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z), chunk::getBlockState,
                p -> chunk.getNoiseBiome(p.getX()>>2,p.getY()>>2,p.getZ()>>2)
                        .unwrapKey().map(k->k.location().toString()).orElse(""));
    }

    static int[] saved(CompoundTag data, ChunkPos pos, int minY, int height) {
        var columns=savedColumns(data,pos,minY,height);
        return columns==null?null:columns.raster();
    }

    private static Columns savedColumns(CompoundTag data, ChunkPos pos, int minY, int height) {
        var status = data.getString("Status");
        if (!status.equals("minecraft:full") && !status.equals("full")) return null;
        var heightMaps = data.getCompound("Heightmaps");
        Heights surface = savedHeights(heightMaps, Heightmap.Types.WORLD_SURFACE, minY, height);
        if (surface == null) return null;
        Heights floor = savedHeights(heightMaps, Heightmap.Types.OCEAN_FLOOR, minY, height);
        Map<Integer, CompoundTag> encoded = new HashMap<>();
        var sections = data.getList("sections", Tag.TAG_COMPOUND);
        for (int i = 0; i < sections.size(); i++) {
            var section = sections.getCompound(i);
            if (section.contains("block_states", Tag.TAG_COMPOUND))
                encoded.put((int) section.getByte("Y"), section.getCompound("block_states"));
        }
        Map<Integer, PalettedContainerRO<BlockState>> palettes = new HashMap<>();
        return new Columns(pos, minY, surface, floor == null ? surface : floor, point -> {
            int y = point.getY() >> 4;
            var states = palettes.computeIfAbsent(y, section -> {
                var tag = encoded.get(section);
                return tag == null ? null : BLOCKS.parse(NbtOps.INSTANCE, tag).getOrThrow();
            });
            return states == null ? Blocks.AIR.defaultBlockState()
                    : states.get(point.getX() & 15, point.getY() & 15, point.getZ() & 15);
        }, point -> savedBiome(encoded.get(point.getY()>>4),point));
    }

    public static long[] lodSaved(CompoundTag data,ChunkPos pos,int minY,int height) {
        var columns=savedColumns(data,pos,minY,height);
        if(columns==null) return null;
        var sections=data.getList("sections",Tag.TAG_COMPOUND);
        int low=minY+height;
        for(int i=0;i<sections.size();i++) {
            var sec=sections.getCompound(i);
            var palette=sec.getCompound("block_states").getList("palette",Tag.TAG_COMPOUND);
            if(!palette.isEmpty() && (palette.size()>1 || !palette.getCompound(0).getString("Name").equals("minecraft:air")))
                low=Math.min(low,sec.getByte("Y")*16);
        }
        return lod(columns,Math.max(low,minY));
    }

    public static long[] lodLive(LevelChunk chunk) {
        int low=chunk.getMinBuildHeight();
        for(var section:chunk.getSections()) {
            if(!section.hasOnlyAir()) break;
            low+=16;
        }
        return lod(liveColumns(chunk),low);
    }

    private static long[] lod(Columns c,int low) {
        var out=new long[16];
        var point=new BlockPos.MutableBlockPos();
        for(int k=0;k<16;k++) {
            int top=Integer.MIN_VALUE,bottom=Integer.MAX_VALUE,count=0,r=0,g=0,b=0,rock=MapColor.STONE.id;
            int waters=0,lavas=0,flow=0,flowLow=Integer.MAX_VALUE;
            for(int i=0;i<16;i++) {
                int x=(k%4)*4+i%4,z=(k/4)*4+i/4,y=c.surface.at(x,z);
                if(y<low) continue;
                point.set(c.origin.getMinBlockX()+x,y,c.origin.getMinBlockZ()+z);
                var state=c.blocks.at(point);
                if(state.isAir()) continue;
                top=Math.max(y+1,top);
                var fluid=state.getFluidState();
                if(state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) {
                    if(fluid.is(FluidTags.WATER)) waters++;
                    if(fluid.is(FluidTags.LAVA)) lavas++;
                }
                int rgb=c.color(x,z,point,false);
                // Map raster shading is too strong on a three-dimensional surface.
                // Sample the texture/biome color without the map's directional shadow.
                r+=rgb>>16&255; g+=rgb>>8&255; b+=rgb&255; count++;
                // Only probe below the lowest solid already found in this cell.
                for(int h=low; h<bottom && h<=y; h++) {
                    point.setY(h);
                    var base=c.blocks.at(point);
                    if(base.isAir()) continue;
                    if(base.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) {
                        if(h<flowLow) {
                            flowLow=h;
                            flow=base.getFluidState().is(FluidTags.LAVA)?2:1;
                        }
                        break;
                    }
                    bottom=h;
                    rock=mapColor(base,point).id;
                    break;
                }
            }
            if(count==0) continue;
            if(bottom==Integer.MAX_VALUE) bottom=top-1;
            int hanging=flowLow<bottom-2 ? top-flowLow : 0;
            var cell=TerrainCell.island(top,bottom,(r/count<<16)|(g/count<<8)|b/count,rock,count,waters*2>=count);
            out[k]=TerrainCell.fluids(cell,lavas*2>count,flow,hanging);
        }
        return out;
    }

    static String savedBiome(CompoundTag section, BlockPos p) {
        if (section == null) return "";
        var biomes=section.getCompound("biomes");
        var names=biomes.getList("palette",Tag.TAG_STRING);
        if (names.isEmpty()) return "";
        if (names.size()==1) return names.getString(0);
        int bits=Mth.ceillog2(names.size()), per=64/bits;
        int index=((p.getY()&15)>>2)*16+((p.getZ()&15)>>2)*4+((p.getX()&15)>>2);
        long[] data=biomes.getLongArray("data");
        if (index/per>=data.length) return "";
        int id=(int)(data[index/per]>>>(index%per*bits))&((1<<bits)-1);
        return id<names.size()?names.getString(id):"";
    }

    private static Heights savedHeights(CompoundTag data, Heightmap.Types type, int minY, int height) {
        long[] values = data.getLongArray(type.getSerializationKey());
        if (values.length == 0) return null;
        var storage = new SimpleBitStorage(Mth.ceillog2(height + 1), 256, values);
        return (x, z) -> minY + storage.get(z * 16 + x) - 1;
    }

    @FunctionalInterface
    private interface Heights { int at(int x, int z); }

    @FunctionalInterface
    private interface BlocksAt { BlockState at(BlockPos pos); }

    record Columns(ChunkPos origin, int minY, Heights surface, Heights floor, BlocksAt blocks, java.util.function.Function<BlockPos,String> biome) {
        int[] raster() {
            var pixels = new int[256];
            var pos = new BlockPos.MutableBlockPos();
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) pixels[z * 16 + x] = color(x, z, pos);
            }
            return pixels;
        }

        // Sample only the current chunk. Never force adjacent chunks to load during a map request.
        private double light(int x,int z,int h) {
            int west=surface.at(Math.max(0,x-1),z), north=surface.at(x,Math.max(0,z-1));
            int east=surface.at(Math.min(15,x+1),z), south=surface.at(x,Math.min(15,z+1));
            double sun=.065*(Math.clamp(east-west,-2,2)+Math.clamp(south-north,-2,2));
            int occlusion=(west>h?1:0)+(east>h?1:0)+(north>h?1:0)+(south>h?1:0);
            double shadow=0;
            for (int i=1;i<=7 && i<=z && (i+1)/2<=x;i++) {
                double rise=surface.at(x-(i+1)/2,z-i)-h-1.25*i;
                shadow=Math.max(shadow,Math.min(.28,rise*.11));
            }
            return Math.clamp(1.02+sun-.048*occlusion-shadow,.49,1.25);
        }

        int color(int x, int z, BlockPos.MutableBlockPos pos) {
            return color(x,z,pos,true);
        }

        int color(int x,int z,BlockPos.MutableBlockPos pos,boolean mapShading) {
            int top = surface.at(x, z);
            for (int y = top; y >= minY; y--) {
                pos.set(origin.getMinBlockX() + x, y, origin.getMinBlockZ() + z);
                var state = blocks.at(pos);
                var material = mapColor(state, pos);
                var fluid = state.getFluidState();
                if (fluid.is(FluidTags.WATER) && (material == MapColor.WATER || material == MapColor.NONE
                        || y > floor.at(x, z))) {
                    if (!mapShading) {
                        int tint=switch(biome.apply(pos)) {
                            case "minecraft:warm_ocean" -> 0x36bdbb;
                            case "minecraft:lukewarm_ocean","minecraft:deep_lukewarm_ocean" -> 0x3695d5;
                            case "minecraft:swamp","minecraft:mangrove_swamp" -> 0x517966;
                            case "minecraft:frozen_river","minecraft:frozen_ocean","minecraft:deep_frozen_ocean" -> 0x4056aa;
                            default -> 0x416fd8;
                        };
                        return shade(tint,Math.clamp(1.14-(y-floor.at(x,z))*.045,.61,1.08));
                    }
                    return shade(0x417fb3, Mth.clamp(1.08 - (y - floor.at(x, z)) * 0.035, 0.56, 1.0));
                }
                if (fluid.is(FluidTags.LAVA)) return !mapShading ? 0xff7415 : shade(MapColor.FIRE.col, 0.86);
                if (material == MapColor.NONE) continue;
                int rgb=WorldMapPalette.color(state,material.col,()->biome.apply(pos));
                boolean leaves=state.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock;
                if (!mapShading) return shade(rgb, leaves ? .86 : .97);
                double variation=((Mth.getSeed(pos) & 255)/255.0-.5)*(leaves?.14:.065);
                return shade(rgb,light(x,z,top)+variation-(leaves?.18:0));
            }
            return 0xFF19252E;
        }
    }

    private static MapColor mapColor(BlockState state, BlockPos pos) {
        try {
            return state.getMapColor(EmptyBlockGetter.INSTANCE, pos);
        } catch (RuntimeException failure) {
            // Some mod blocks require a live level for their color. Use a neutral color on both paths.
            return MapColor.STONE;
        }
    }

    private static int shade(int rgb, double brightness) {
        int red = Mth.clamp((int) ((rgb >> 16 & 255) * brightness), 0, 255);
        int green = Mth.clamp((int) ((rgb >> 8 & 255) * brightness), 0, 255);
        int blue = Mth.clamp((int) ((rgb & 255) * brightness), 0, 255);
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }
}
