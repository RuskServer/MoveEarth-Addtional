package com.ruskserver.moveearth_addtional.flight;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Cosmetic data only. Caliber is a display label in hundredths, not a gameplay attribute. */
public record VoxelStyle(List<Panel> panels,int caliber,int caseTenths,int rounds,int magSide,int action,int fireMode,Offset front) {
    public record Offset(int x,int y,int z){
        static final Offset ZERO=new Offset(0,0,0);
        public Offset {
            if(x< -8||x>8||y< -8||y>8||z< -8||z>8)throw new IllegalArgumentException("Invalid decoration offset");
        }
        // Signed five-bit fields. Old presets have zeroes in all three fields.
        int bits(){return (x&31)|((y&31)<<5)|((z&31)<<10);}
        static Offset read(int value){return new Offset(value<<27>>27,value<<22>>27,value<<17>>27);}
    }
    public VoxelStyle(List<Panel> panels,int caliber,int caseTenths,int rounds,int magSide,int action,int fireMode){
        this(panels,caliber,caseTenths,rounds,magSide,action,fireMode,Offset.ZERO);
    }
    public VoxelStyle position(int x,int y,int z){
        return new VoxelStyle(panels,caliber,caseTenths,rounds,magSide,action,fireMode,new Offset(x,y,z));
    }
    public static final int COUNT=8,COLORS=12,WORDS=COUNT*2+4,MIN=100,MAX=3000;
    // Saved shape IDs are stable even when an option disappears from the grid.
    private static final int[] TRIM_IDS={0,1,2,3,4,5,6,7,9,11,12,13};
    public static int variants(int index){return index==0?12:index==5?TRIM_IDS.length:index==7?3:6;}
    public static int variantId(int index,int slot){return index==5?TRIM_IDS[slot]:slot;}
    public static boolean crest(int part,int shape){return part==5&&shape>=6&&shape<=13&&shape!=8&&shape!=10;}
    public static String era(int tier){return tier>=3?"EA":tier==2?"EEA":"STA";}
    public static int tier(int part,int shape){
        if(crest(part,shape))return 1+(shape-6)/3;
        return (part==0?switch(shape){case 0,3,4,6,8,10->true;default->false;}:shape%2==0)?1:2;
    }
    // Future design labels can be previewed and saved locally. No live age unlocks them yet.
    public boolean exportable(int tier){return action==0&&required()<=tier;}
    public VoxelStyle settings(int side,int type,int mode){
        return new VoxelStyle(panels,caliber,caseTenths,rounds,side,type,type==0?0:mode,front);
    }
    public VoxelStyle dimensions(int label,int length,int count){
        return new VoxelStyle(panels,label,length,count,magSide,action,fireMode,front);
    }
    public int required(){
        int result=1;
        for(int i=0;i<COUNT;i++)if(!panels.get(i).hidden)result=Math.max(result,tier(i,panels.get(i).shape));
        return result;
    }
    public String label(){return String.format(Locale.ROOT,"%d.%02d mm",caliber/100,caliber%100);}
    public record Panel(int shape,int color,int size,int trim,int length,int height,int x,int y,int z,boolean hidden) {
        public Panel(int shape,int color,int size){this(shape,color,size,0,0,0,0,0,0,false);}
        public Panel {
            if(shape<0||shape>=15||color<0||color>=COLORS||size<0||size>4||trim<0||trim>COLORS
                    ||length< -5||length>5||height< -5||height>5||x< -8||x>8||y< -8||y>8||z< -8||z>8)
                throw new IllegalArgumentException("Invalid style");
        }
        public Panel appearance(int variant,int material,int accent,boolean hide){
            return new Panel(variant,material,size,accent,length,height,x,y,z,hide);
        }
        public int axis(int i){
            return switch(i){case 0->length;case 1->height;case 2->size;case 3->x;case 4->y;case 5->z;default->throw new IllegalArgumentException();};
        }
        public Panel adjust(int i,int n){
            return new Panel(shape,color,i==2?n:size,trim,i==0?n:length,i==1?n:height,i==3?n:x,i==4?n:y,i==5?n:z,hidden);
        }
    }
    public String caseLabel(){return java.math.BigDecimal.valueOf(caseTenths,1).stripTrailingZeros().toPlainString();}
    public String sizeLabel(){return label().replace(" mm","")+" × "+caseLabel()+" mm";}
    public VoxelStyle(List<Panel> panels,int caliber,int caseTenths,int rounds){
        this(panels,caliber,caseTenths,rounds,0,0,0);
    }
    public VoxelStyle(List<Panel> panels,int caliber){this(panels,caliber,400,24);}
    public VoxelStyle(List<Panel> panels){this(panels,0);}
    public VoxelStyle {
        if(front==null)front=Offset.ZERO;
        if(magSide<0||magSide>3||action<0||action>2||fireMode<0||fireMode>2||(action==0&&fireMode!=0))
            throw new IllegalArgumentException("Invalid studio settings");
        panels=List.copyOf(panels);
        if(panels.size()!=COUNT)throw new IllegalArgumentException("Missing panels");
        // Normalize legacy presets and incoming edits to the body center plane.
        if(panels.get(4).z()!=0){
            var aligned=new ArrayList<>(panels);
            aligned.set(4,panels.get(4).adjust(5,0));
            panels=List.copyOf(aligned);
        }
        // Preserve the tier and visibility of the six pre-306 cosmetic options.
        var tip=panels.get(7);
        if(tip.shape>=3&&tip.shape<=5){
            var migrated=new ArrayList<>(panels);
            migrated.set(7,tip.appearance(tip.shape==4?2:1,tip.color,tip.trim,tip.hidden));
            panels=List.copyOf(migrated);
        }
        var trim=panels.get(5);
        int replacement=switch(trim.shape){case 8->6;case 10->9;case 14->12;default->trim.shape;};
        if(replacement!=trim.shape){
            var migrated=new ArrayList<>(panels);
            migrated.set(5,trim.appearance(replacement,trim.color,trim.trim,trim.hidden));
            panels=List.copyOf(migrated);
        }
        for(int i=0;i<COUNT;i++){
            int shape=panels.get(i).shape;
            if(shape>=variants(i)&&!crest(i,shape))throw new IllegalArgumentException("Invalid variant");
        }
        if(panels.get(2).hidden)throw new IllegalArgumentException("Body required");
        // Old JSON presets have no caliber field.
        if(caliber==0){
            caliber=panels.get(2).shape==1?600:800;
            if(panels.get(5).height()==0){
                var legacy=new ArrayList<>(panels);
                legacy.set(5,panels.get(5).adjust(1,-2));
                panels=List.copyOf(legacy);
            }
        }
        if(caseTenths==0)caseTenths=400;
        if(rounds==0)rounds=24;
        if(caseTenths<10||caseTenths>1000||rounds<1||rounds>100)throw new IllegalArgumentException("Invalid display size");
        if(caliber<MIN||caliber>MAX)throw new IllegalArgumentException("Invalid label");
    }
    public static final VoxelStyle ALDER=preset(false), FINCH=preset(true);
    public static Panel defaults(int index,int shape,int color){
        return new Panel(shape,color,2).adjust(1,index==5?-2:0);
    }
    private static VoxelStyle preset(boolean modern){
        int[] colors=modern?new int[]{3,3,3,0,0,0,0,0}:new int[]{2,2,2,2,0,8,0,8};
        var out=new ArrayList<Panel>();
        for(int i=0;i<COUNT;i++)out.add(defaults(i,modern&&i!=4?1:0,colors[i]));
        return new VoxelStyle(out);
    }
    public VoxelStyle with(int i,Panel panel){
        var out=new ArrayList<>(panels);out.set(i,panel);
        return new VoxelStyle(out,caliber,caseTenths,rounds,magSide,action,fireMode,front);
    }
    public int[] pack(){
        int[] raw=new int[WORDS];
        for(int i=0;i<COUNT;i++){
            var p=panels.get(i);
            raw[i]=p.shape|(p.color<<4)|(p.size<<8)|(p.trim<<11)|(p.hidden?1<<15:0);
            raw[i+COUNT]=(p.length+5)|((p.height+5)<<4)|((p.x+8)<<8)|((p.y+8)<<13)|((p.z+8)<<18);
        }
        raw[5]|=front.bits()<<16;
        raw[COUNT*2]=caliber;
        raw[COUNT*2+1]=caseTenths;
        raw[COUNT*2+2]=rounds;
        raw[COUNT*2+3]=magSide|(action<<2)|(fireMode<<4);
        return raw;
    }
    public static VoxelStyle decode(int[] data){
        boolean legacy=data.length==COUNT;
        boolean current=data.length==WORDS;
        boolean extended=current||data.length==COUNT*2+3;
        int options=current?data[WORDS-1]:0;
        if((options>>>6)!=0)return null;
        if(!legacy&&!extended&&data.length!=COUNT*2+1)return null;
        if(!legacy&&(data[COUNT*2]<MIN||data[COUNT*2]>MAX))return null;
        if(extended&&(data[COUNT*2+1]<10||data[COUNT*2+2]<1))return null;
        var values=new ArrayList<Panel>();
        try{
            for(int i=0;i<COUNT;i++){
                int v=data[i];
                if(legacy){
                    if((v&7)>=(i==0?8:4))return null;
                    values.add(new Panel(v&7,(v>>>3)&15,v>>>7));
                }else{
                    int n=data[i+COUNT];
                    if((v>>>(current&&i==5?31:16))!=0||(n>>>23)!=0)return null;
                    values.add(new Panel(v&15,(v>>>4)&15,(v>>>8)&7,(v>>>11)&15,(n&15)-5,((n>>>4)&15)-5,
                            ((n>>>8)&31)-8,((n>>>13)&31)-8,(n>>>18)-8,(v&32768)!=0));
                }
            }
            return new VoxelStyle(values,legacy?0:data[COUNT*2],extended?data[COUNT*2+1]:400,extended?data[COUNT*2+2]:24,options&3,(options>>>2)&3,options>>>4,current?Offset.read(data[5]>>>16):Offset.ZERO);
        }catch(IllegalArgumentException ex){return null;}
    }
    public static VoxelStyle read(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        if(data==null)return ALDER;
        var tag=data.copyTag();
        var value=decode(tag.getIntArray(tag.contains("VoxelStyle4")?"VoxelStyle4":tag.contains("VoxelStyle3")?"VoxelStyle3":tag.contains("VoxelStyle2")?"VoxelStyle2":"VoxelStyle1"));
        return value==null?ALDER:value;
    }
    public void write(ItemStack stack){
        CustomData.update(DataComponents.CUSTOM_DATA,stack,tag->{tag.remove("VoxelStyle1");tag.remove("VoxelStyle2");tag.remove("VoxelStyle3");tag.putIntArray("VoxelStyle4",pack());});
    }
}
