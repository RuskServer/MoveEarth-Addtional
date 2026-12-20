package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** Three independent lanes, ordered from the front. Never move stacks to a synthetic master. */
public final class CrusherMenu extends MachineMenu {
    public static final int LANES=3;
    private static final int FIELDS=16;
    private static final int MACHINE_SLOTS=LANES*SteamMachineEntity.SLOTS;
    public static final int INPUT=42,OUTPUT=108,EXTRA=32;
    private final SteamMachineEntity[] machines=new SteamMachineEntity[LANES];
    private final ContainerData data;
    CrusherMenu(int id,Inventory inv) { this(id,inv,null); }
    CrusherMenu(int id,Inventory inv,SteamMachineEntity clicked) {
        super(SteamAge.CRUSHER_MENU.get(),id,clicked,new MachineLanes(LANES, 3));
        int count=0;
        if(clicked!=null) {
            var side=clicked.getBlockState().getValue(HORIZONTAL_FACING).getCounterClockWise();
            var first=clicked;
            for(int i=1;i<LANES;i++) {
                var previous=next(first,side.getOpposite(),inv.player);
                if(previous==null) break;
                first=previous;
            }
            while(first!=null && count<LANES) {
                machines[count++]=first;
                if(count<LANES) first=next(first,side,inv.player);
            }
        }
        int active=count;
        data=clicked==null ? new SimpleContainerData(1+LANES*FIELDS) : new ContainerData() {
            public int get(int index) {
                if(index==0) return active;
                var m=machines[(index-1)/FIELDS];
                if(m==null) return 0;
                var d=m.drive;
                return switch((index-1)%FIELDS) {
                    case 0 -> m.data(1);
                    case 1 -> m.data(2);
                    case 2 -> m.data(6);
                    case 3 -> d.heatPercent();
                    case 4 -> d.electric ? d.energy : m.data(3);
                    case 5 -> d.flags();
                    case 6 -> d.risk();
                    case 8 -> d.speed()*25;
                    case 9 -> d.drives;
                    case 11 -> m.data(0);
                    case 12 -> m.data(4);
                    case 13,14,15 -> m.data((index-1)%FIELDS+2);
                    case 10 -> d.cooling-d.generated(m.clock.tier());
                    default -> d.failureTicks>0 ? 1 : 0;
                };
            }
            public void set(int i,int v) {}
            public int getCount(){return 1+LANES*FIELDS;}
        };
        addDataSlots(data);
        for(int i=0;i<MACHINE_SLOTS;i++) {
            int row=i%LANES, slot=i/LANES;
            var m=machines[row];
            int x=switch(slot){case 0->INPUT;case 1,2->INPUT+18;case 3->OUTPUT;case 4->OUTPUT+18;default->OUTPUT+36;};
            addSlot(new Slot(m==null?new SimpleContainer(SteamMachineEntity.SLOTS):m.inventory(),slot,x,y(row)) {
                @Override public boolean isActive(){
                    if(row>=rows())return false;
                    var k=kind(row);
                    return switch(slot){
                        case 1 -> k.twoMaterials() || k==SteamAge.Kind.BOILER;
                        case 2 -> k==SteamAge.Kind.WASHER;
                        case 3 -> k!=SteamAge.Kind.BOILER;
                        case 4 -> k==SteamAge.Kind.WASHER || k==SteamAge.Kind.BOILER;
                        case 5 -> hasItem(); // Residual byproduct after a complex is dismantled.
                        default -> true;
                    };
                }
                @Override public boolean mayPickup(Player p){return isActive();}
                @Override public boolean mayPlace(ItemStack s){return isActive() && slot<3 && SteamProcessing.accepts(kind(row),slot,s);}
            });
        }
        for(int i=0;i<36;i++) addSlot(new Slot(inv,(i+9)%36,16+18*(i%9),i<27?94+EXTRA+18*(i/9):152+EXTRA));
    }
    static SteamMachineEntity next(SteamMachineEntity source,net.minecraft.core.Direction side,Player player) {
        var level=player.level();
        var pos=source.getBlockPos().relative(side);
        if(!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof SteamMachineEntity m) || ComplexAssembly.formed(m.getBlockState()) || m.kind()!=source.kind()
                || m.getBlockState().getValue(HORIZONTAL_FACING)!=source.getBlockState().getValue(HORIZONTAL_FACING)
                || !level.mayInteract(player,pos) || !m.canUse(player)) return null;
        if(level instanceof net.minecraft.server.level.ServerLevel world) {
            var network=com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork.of(world);
            if(!network.ownerAt(pos).equals(network.ownerAt(source.getBlockPos()))) return null;
        }
        return m;
    }
    @Override BlockEntity rowController(int row){return machines[row];}
    public static int y(int row){return 11+row*35;}
    public SteamAge.Kind kind(int row){return SteamAge.Kind.values()[value(row,11)];}
    public boolean hasByproduct(int row){return getSlot(5*LANES+row).hasItem();}
    public int rows(){return data.get(0);}
    public int value(int row,int field){return data.get(1+row*FIELDS+field);}
    @Override public boolean stillValid(Player player) {
        SteamMachineEntity previous=null;
        for(var m:machines){
            if(m==null)break;
            if(ComplexAssembly.formed(m.getBlockState()) || !m.canUse(player) || !player.level().mayInteract(player,m.getBlockPos()))return false;
            if(previous!=null && next(previous,previous.getBlockState().getValue(HORIZONTAL_FACING).getCounterClockWise(),player)!=m)return false;
            previous=m;
        }
        return true;
    }
    @Override public ItemStack quickMoveStack(Player player,int index) {
        if(!stillValid(player)||index<0||index>=slots.size()) return ItemStack.EMPTY;
        var slot=slots.get(index);
        if(!slot.isActive() || !slot.hasItem())return ItemStack.EMPTY;
        var stack=slot.getItem();
        var copy=stack.copy();
        if(index<MACHINE_SLOTS ? !moveItemStackTo(stack,MACHINE_SLOTS,slots.size(),true) : !moveItemStackTo(stack,0,3*LANES,false))return ItemStack.EMPTY;
        if(stack.isEmpty())slot.setByPlayer(ItemStack.EMPTY);else slot.setChanged();
        slot.onTake(player,stack);
        return copy;
    }
}
