package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import com.ruskserver.moveearth_addtional.flight.CargoProjectorBlock;
import com.ruskserver.moveearth_addtional.flight.ThrusterBlock;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.*;

import static net.minecraft.core.Direction.NORTH;

/** Read-only assembly examples. Front is north, origin is the lower front left corner in model space. */
public record AssemblyGuide(String id, String family, Component title, int width, int height, int depth,
                            int size, int min, int max, int length, int maxLength, List<Cell> cells) {
    public record Cell(BlockPos pos, BlockState state, BlockState formed, String port, boolean counted) {}
    public Map<Block,Integer> materials() {
        var amounts = new LinkedHashMap<Block,Integer>();
        for (var c : cells) if (c.counted) amounts.merge(c.state.getBlock(), 1, Integer::sum);
        return amounts;
    }

    public static List<AssemblyGuide> defaults() {
        var guides = new ArrayList<AssemblyGuide>();
        for (var t : SteamComplex.values()) guides.add(complex(t));
        for (var name : List.of("coke_oven","primitive_blast_furnace","steam_ammunition_press",
                "steam_cannon_fabricator","steam_accumulator_controller","ship_thruster","ship_thruster_large",
                "ship_steam_thruster","ship_steam_thruster_large","tractor_beam","ship_connector","shipyard_workbench",
                "modules","row")) guides.add(build(name, 0, 0));
        return List.copyOf(guides);
    }

    private static Cell cell(BlockPos pos, BlockState state) {
        return new Cell(pos, state, state, "", true);
    }

    private static AssemblyGuide complex(SteamComplex t) {
        var cells = new ArrayList<Cell>();
        int n = t.size;
        var root = new BlockPos(n-1,n-1,0);
        for (int y=0; y<n; y++) for (int z=0; z<n; z++) for (int x=0; x<n; x++) {
            int i = cells.size();
            Block b = i<t.machines.size() ? SteamAge.MACHINES.get(t.machines.get(i)).get() : SteamAge.FRAME.get();
            int code=ComplexAssembly.code(x,y,z);
            var state=b.defaultBlockState();
            String port=code==ComplexAssembly.portCode(n,UtilityLines.STEAM)?"steam":
                    t==SteamComplex.SEPARATE && code==ComplexAssembly.portCode(n,UtilityLines.WATER)?"water":"";
            cells.add(new Cell(ComplexAssembly.offset(root,NORTH,code,1),state,state,port,true));
        }
        return new AssemblyGuide("complex_"+t.id(),"complex",t.title(),n,n,n,0,0,0,0,0,List.copyOf(cells));
    }

    private static Block block(String name) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("moveearth_addtional", name))
                .orElseThrow(() -> new IllegalArgumentException(name));
    }

    public AssemblyGuide resize(int value, int len) {
        if (max == 0) return this;
        return build(id, Math.clamp(value,min,max), Math.clamp(len,1,maxLength));
    }

    private static AssemblyGuide build(String id, int value, int len) {
        var cells = new ArrayList<Cell>();
        int w,h,d, min=0,max=0, maxLength=1;
        String family;
        switch (id) {
            case "coke_oven", "primitive_blast_furnace" -> {
                family="oven";
                w=h=d=3;
                for (int i=1;i<=27;i++) {
                    if (i==CokeOvenBlock.CENTER) continue;
                    var pos=CokeOvenBlock.offset(new BlockPos(1,1,0), NORTH, i, 1);
                    var state=CokeOvenEntity.requiredBlock(id.equals("primitive_blast_furnace"),i).defaultBlockState();
                    cells.add(new Cell(pos,state,state.setValue(CokeOvenBlock.PART,i),"",true));
                }
            }
            case "steam_ammunition_press", "steam_cannon_fabricator" -> {
                boolean forge=id.equals("steam_cannon_fabricator");
                family=forge?"forge":"press";
                if (forge) {
                    min=1;
                    max=SteamOrdnance.MAX_BAYS;
                    if (value==0) value=CannonDesign.DEFAULT.barrel();
                }
                var layout=OrdnanceAssembly.layout(forge,value);
                w=layout.length(); h=layout.height(); d=layout.depth();
                for(int y=0;y<h;y++) for(int z=0;z<d;z++) for(int x=0;x<w;x++) {
                    if (!layout.frame(y,z)) continue;
                    boolean origin=x+y+z==0;
                    var state=(origin?block(id):SteamOrdnance.FRAME.get()).defaultBlockState();
                    int steam=OrdnanceAssembly.steamColumn(forge);
                    String port=origin?"steam":y==0 && z==d-1 && x<=steam ? (x==steam?"steam":"feed") : "";
                    cells.add(new Cell(OrdnanceAssembly.cell(BlockPos.ZERO,NORTH,x,y,z),state,state,port,true));
                }
            }
            case "steam_accumulator_controller" -> {
                family="tank";
                min=1; max=AccumulatorShape.MAX_WIDTH; maxLength=AccumulatorShape.MAX_LENGTH;
                w=h=value=value==0?2:value;
                d=len=len==0?2:len;
                var shape=AccumulatorShape.fit(w,h,d,w*h*d);
                var state=SteamAge.ACCUMULATOR_CONTROLLER.get().defaultBlockState();
                for(int y=0;y<h;y++) for(int z=0;z<d;z++) for(int x=0;x<w;x++)
                    cells.add(new Cell(new BlockPos(x,y,z),state,state,shape.port(x,y,z)?"steam":"",true));
            }
            case "tractor_beam","ship_connector" -> {
                family="array";
                w=h=3; d=1;
                var state=block(id).defaultBlockState().setValue(BlockStateProperties.FACING,NORTH);
                var center=new BlockPos(1,1,0);
                for (var pos : CargoProjectorBlock.arrayPositions(center,NORTH))
                    cells.add(new Cell(pos.immutable(),state,CargoProjectorBlock.arrayState(state,pos.equals(center)), "", true));
            }
            case "shipyard_workbench" -> {
                family="yard";
                min=3; max=Math.min(12,ShipyardGeometry.MAX_SPAN);
                int n=value=value==0?5:value;
                w=n+1; h=4; d=n;
                var state=block(id).defaultBlockState();
                cells.add(cell(BlockPos.ZERO,state));
                var back=state.setValue(com.ruskserver.moveearth_addtional.block.ShipyardWorkbenchBlock.PART,
                        com.ruskserver.moveearth_addtional.block.ShipyardWorkbenchBlock.Part.BACK);
                var pos=BlockPos.ZERO.relative(com.ruskserver.moveearth_addtional.block.ShipyardWorkbenchBlock.partnerDirection(state));
                cells.add(new Cell(pos,back,back,"",false));
                for(int y=0;y<h;y++) for(int z=0;z<n;z++) for(int x=1;x<=n;x++) {
                    boolean edge=x==1||x==n, end=z==0||z==n-1;
                    if (y==h-1 ? edge||end : edge&&end)
                        cells.add(cell(new BlockPos(x,y,z),ModBlocks.SHIPYARD_FRAME.get().defaultBlockState()));
                }
            }
            case "modules","row" -> {
                family=id;
                boolean row=id.equals("row");
                w=2; h=row?1:2; d=row?1:3;
                var host=SteamAge.MACHINES.get(SteamAge.Kind.CRUSHER).get().defaultBlockState();
                if (row) {
                    cells.add(cell(BlockPos.ZERO,host));
                    cells.add(cell(BlockPos.ZERO.east(),host));
                } else {
                    var p=BlockPos.ZERO.south();
                    cells.add(cell(p,host));
                    cells.add(cell(p.east(),module("drive",Direction.EAST)));
                    cells.add(cell(p.east().north(),module("stabilizer",NORTH)));
                    cells.add(cell(p.east().south(),module("stabilizer",Direction.SOUTH)));
                    cells.add(cell(p.above(),module("radiator",NORTH)));
                    cells.add(cell(p.south(),module("motor",Direction.SOUTH)));
                }
            }
            default -> {
                family="thruster";
                var thruster=(ThrusterBlock)block(id);
                w=h=thruster.size()==ThrusterBlock.Size.LARGE?3:1; d=2;
                thruster.assemblyPlan(new BlockPos(w/2,h/2,1),NORTH).forEach((p,b)->cells.add(new Cell(p,b,ThrusterBlock.assembledState(b),"",true)));
            }
        }
        var title=Component.translatable("guide.moveearth_addtional."+id);
        return new AssemblyGuide(id,family,title,w,h,d,value,min,max,len,maxLength,List.copyOf(cells));
    }

    private static BlockState module(String name, Direction facing) {
        return block(name+"_module").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,facing);
    }
}
