package com.ruskserver.moveearth_addtional.industry;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import static com.ruskserver.moveearth_addtional.industry.SteamAge.Kind.*;

/** First machine occupies a top corner. Remaining machines and frames may be permuted. */
public enum SteamComplex {
    MILL(2, CRUSHER, CRUSHER),
    ROLL(2, COMPRESSOR, COMPRESSOR),
    WIRE(2, COMPRESSOR, CRUSHER),
    EXTRACT(2, COMPRESSOR, WASHER),
    SEPARATE(3, WASHER, CRUSHER, WASHER, CRUSHER, MIXER),
    ALLOY(3, MIXER, ALLOY_SMELTER, MIXER, ALLOY_SMELTER),
    PRESS(3, COMPRESSOR, COMPRESSOR, COMPRESSOR, COMPRESSOR, ALLOY_SMELTER),
    LATHE(3, COMPRESSOR, CRUSHER, COMPRESSOR, CRUSHER);

    public final int size;
    public final List<SteamAge.Kind> machines;
    SteamComplex(int size, SteamAge.Kind... machines) {
        this.size=size;
        this.machines=List.of(machines);
    }
    public String id(){return name().toLowerCase(Locale.ROOT);}
    public Component title(){return Component.translatable("industrial.moveearth_addtional.complex."+id());}
    public int frames(){return size*size*size-machines.size();}
    public SteamAge.Kind controller(){return machines.getFirst();}
    public boolean secondary(){return this==MILL || this==SEPARATE;}
    public record Batch(SteamComplex type, SteamProcessing.Process process, Item bonus) {}
    private static class Recipes {
        static final List<Batch> ALL=build();
    }
    public static List<Batch> recipes(){return Recipes.ALL;}
    private static SteamProcessing.Input in(Item item,int n){return new SteamProcessing.Input(item,n);}
    private void add(List<Batch> list,String key,int ticks,int steam,int water,Item out,int n,Item bonus,SteamProcessing.Input... ingredients){
        list.add(new Batch(this,new SteamProcessing.Process("complex_"+id()+"_"+key,controller(),
                List.of(ingredients),out,n,ticks,steam,water),bonus));
    }
    private static List<Batch> build(){
        List<Batch> list=new ArrayList<>();
        for(var ore:IndustrialOre.values()){
            String trace=switch(ore){
                case IRON -> "nickel"; case COPPER -> "gold"; case GOLD -> "copper";
                case TIN -> "zinc"; case LEAD -> "zinc"; case ZINC -> "lead";
                case NICKEL, CHROMITE, BAUXITE, TUNGSTEN, PHOSPHATE -> "iron";
            };
            Item raw=SteamProcessing.item(ore.rawItem());
            MILL.add(list,ore.material(),2400,8,0,own(ore.dirtyDust()),8,own("dirty_"+trace+"_dust"),in(raw,4));
            SEPARATE.add(list,ore.material(),1800,16,2000,own(ore.dust()),10,own(trace+"_dust"),in(raw,4));
        }
        for(String metal:List.of("iron","copper","steel","bronze")){
            Item ingot=switch(metal){case "iron"->Items.IRON_INGOT;case "copper"->Items.COPPER_INGOT;default->own(metal+"_ingot");};
            ROLL.add(list,metal,480,12,0,own(metal+"_plate"),4,null,in(ingot,4));
        }
        WIRE.add(list,"copper",240,8,0,own("bare_copper_wire"),6,null,in(own("copper_plate"),1));
        EXTRACT.add(list,"resin",360,8,0,own("raw_resin"),1,null,in(Items.OAK_LOG,4));
        EXTRACT.add(list,"slime",300,8,0,Items.SLIME_BALL,1,null,in(Items.KELP,12));
        ALLOY.add(list,"bronze",520,14,0,own("bronze_ingot"),6,null,in(own("copper_dust"),3),in(own("tin_dust"),1));
        PRESS.add(list,"armor",720,16,0,own("steel_armor"),2,null,in(own("steel_plate"),5));
        LATHE.add(list,"tube",720,12,0,own("barrel_steel_tube"),2,null,in(own("steel_plate"),4));
        ROLL.add(list,"foil",320,10,0,own("copper_foil"),8,null,in(own("copper_plate"),2));
        ROLL.add(list,"heavy",640,14,0,own("heavy_steel_plate"),2,null,in(own("steel_plate"),4));
        WIRE.add(list,"steel",480,12,0,own("steel_wire"),4,null,in(own("steel_plate"),1));
        WIRE.add(list,"fine",360,10,0,own("fine_copper_wire"),6,null,in(own("bare_copper_wire"),2));
        EXTRACT.add(list,"oil",360,8,0,own("plant_oil"),1,null,in(Items.WHEAT_SEEDS,12));
        ALLOY.add(list,"nickel_bronze",720,16,0,own("nickel_bronze"),4,null,in(own("bronze_ingot"),3),in(own("nickel_dust"),1));
        PRESS.add(list,"gear",600,16,0,own("steel_gear"),2,null,in(own("heavy_steel_plate"),1));
        LATHE.add(list,"shaft",420,10,0,own("drive_shaft"),2,null,in(own("steel_ingot"),1));
        LATHE.add(list,"bearing",600,12,0,own("precision_bearing"),2,null,in(own("nickel_bronze"),1));
        return List.copyOf(list);
    }
    private static Item own(String id){return SteamProcessing.own(id);}
    boolean accepts(int slot,ItemStack stack){
        if(slot==2)return this==SEPARATE && stack.is(Items.WATER_BUCKET);
        return slot>=0 && recipes().stream().anyMatch(b->b.type==this && slot<b.process.inputs().size()
                && stack.is(b.process.inputs().get(slot).item()));
    }
}
