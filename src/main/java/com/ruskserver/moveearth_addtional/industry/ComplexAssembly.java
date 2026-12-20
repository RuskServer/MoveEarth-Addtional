package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.core.*;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.network.chat.Component;
import com.ruskserver.moveearth_addtional.item.ModItems;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

/** Member codes are local offsets, not world positions, so moving a complete assembly preserves links. */
public final class ComplexAssembly {
    static final net.minecraft.world.level.block.state.properties.BooleanProperty WET=net.minecraft.world.level.block.state.properties.BooleanProperty.create("water_port");
    static final IntegerProperty PART=IntegerProperty.create("assembly",0,35);
    private static final SteamComplex[] TYPES=SteamComplex.values();
    private static final int ROOT=28;
    private static final int UPDATE=Block.UPDATE_ALL;
    public static boolean formed(BlockState state){return state.hasProperty(PART)&&state.getValue(PART)!=0;}
    public static SteamComplex type(BlockState state){
        int code=state.getOptionalValue(PART).orElse(0);
        return code>=ROOT?TYPES[code-ROOT]:null;
    }
    static int code(int x,int y,int z){return x+3*z+9*y;}
    static BlockPos offset(BlockPos p,Direction front,int code,int sign){
        return p.relative(front.getCounterClockWise(),sign*(code%3))
                .relative(front.getOpposite(),sign*(code/3%3)).below(sign*(code/9));
    }
    static BlockPos root(BlockPos pos,BlockState s){
        return type(s)!=null?pos:offset(pos,s.getValue(HORIZONTAL_FACING),s.getValue(PART),-1);
    }
    static SteamMachineEntity controller(Level level,BlockPos pos,BlockState state){
        if(!formed(state))return null;
        var origin=root(pos,state);
        if(!level.hasChunkAt(origin) || !(level.getBlockEntity(origin) instanceof SteamMachineEntity m))return null;
        var t=m.complex();
        var f=state.getValue(HORIZONTAL_FACING);
        if(t==null || m.getBlockState().getValue(HORIZONTAL_FACING)!=f || !loaded(level,origin,f,t))return null;
        if(member(state)){
            int n=state.getValue(PART);
            if(n%3>=t.size || n/3%3>=t.size || n/9>=t.size)return null;
        }
        if(level instanceof ServerLevel world && !MachineDrive.sameOwner(world,pos,origin))return null;
        return m;
    }

    // Rear bottom row, in the same local coordinates as steam_complex.py.
    static int portCode(int size,int line){
        return code(line==UtilityLines.WATER?size-1:0,size-1,size-1);
    }
    static int portMask(int index,boolean wet){
        if(index==portCode(2,UtilityLines.STEAM) || index==portCode(3,UtilityLines.STEAM))return UtilityLines.STEAM;
        return wet && index==portCode(3,UtilityLines.WATER)?UtilityLines.WATER:0;
    }
    static Direction intake(BlockState state,int line){
        if(!member(state) || portMask(state.getValue(PART),state.getValue(WET))!=line)return null;
        return state.getValue(HORIZONTAL_FACING).getOpposite();
    }
    static BlockPos supplyPort(ServerLevel world,BlockPos root,Direction front,SteamComplex type,int line){
        if(type==null)return root;
        var port=offset(root,front,portCode(type.size,line),1);
        return world.hasChunkAt(port) && intake(world.getBlockState(port),line)==front.getOpposite()
                && MachineDrive.sameOwner(world,root,port)?port:null;
    }

    // Saved pipe arms from older worlds can point into a now sealed casing.
    static void refreshPipeArms(ServerLevel world,BlockPos root,Direction front,SteamComplex type){
        for(var cell:CELLS.get(type)){
            var pos=offset(root,front,cell.index,1);
            var state=world.getBlockState(pos);
            if(!formed(state))continue;
            for(var side:Direction.values()){
                var neighbor=pos.relative(side);
                if(!world.hasChunkAt(neighbor))continue;
                var pipe=world.getBlockState(neighbor);
                int mask=SteamPipeBlock.mask(pipe);
                if(mask==0)continue;
                var toward=side.getOpposite();
                var arm=PipeBlock.PROPERTY_BY_DIRECTION.get(toward);
                boolean connected=(SteamPipeBlock.links(state,toward)&mask)!=0;
                if(pipe.getValue(arm)!=connected)world.setBlock(neighbor,pipe.setValue(arm,connected),Block.UPDATE_CLIENTS);
            }
        }
    }

    private record Cell(int index){}
    private static final java.util.Map<SteamComplex,java.util.List<Cell>> CELLS=new java.util.EnumMap<>(SteamComplex.class);
    static {
        for(var t:TYPES){
            var cells=new java.util.ArrayList<Cell>();
            for(int y=0;y<t.size;y++)for(int z=0;z<t.size;z++)for(int x=0;x<t.size;x++){
                cells.add(new Cell(code(x,y,z)));
            }
            CELLS.put(t,java.util.List.copyOf(cells));
        }
    }
    private static boolean component(BlockState s){
        return s.is(SteamAge.FRAME.get()) || s.getBlock() instanceof SteamMachineBlock;
    }
    static boolean composition(SteamComplex type,java.util.List<SteamAge.Kind> actual){
        if(actual.size()!=type.machines.size() || actual.getFirst()!=type.controller())return false;
        var missing=new java.util.ArrayList<>(type.machines);
        for(var kind:actual)if(!missing.remove(kind))return false;
        return true;
    }
    static boolean member(BlockState s){return formed(s) && type(s)==null;}
    // Checking both ends of each axis covers all four possible chunks of a 3x3 footprint.
    static boolean loaded(Level w,BlockPos p,Direction f,SteamComplex t){
        int span=t.size-1;
        var side=p.relative(f.getCounterClockWise(),span);
        return w.hasChunkAt(side) && w.hasChunkAt(p.relative(f.getOpposite(),span))
                && w.hasChunkAt(side.relative(f.getOpposite(),span));
    }
    static boolean valid(Level w,BlockPos p,Direction f,SteamComplex t){
        var kinds=new java.util.ArrayList<SteamAge.Kind>();
        for(var c:CELLS.get(t)){
            var q=offset(p,f,c.index,1);
            if(!w.hasChunkAt(q))return false;
            var s=w.getBlockState(q);
            if(!component(s)||s.getValue(HORIZONTAL_FACING)!=f||s.getValue(PART)!=(c.index==0?ROOT+t.ordinal():c.index))return false;
            if(s.getBlock() instanceof SteamMachineBlock machine)kinds.add(machine.kind);
        }
        return composition(t,kinds);
    }
    private static boolean allowed(ServerPlayer pl,BlockPos q){
        return pl.mayBuild() && pl.level().mayInteract(pl,q) && MachineAccess.permitted(pl,q);
    }
    // The primary machine faces out from the top front left corner.
    static boolean contains(BlockPos root,Direction front,int size,BlockPos clicked){
        var opposite=offset(root,front,code(size-1,size-1,size-1),1);
        return clicked.getX()>=Math.min(root.getX(),opposite.getX()) && clicked.getX()<=Math.max(root.getX(),opposite.getX())
                && clicked.getZ()>=Math.min(root.getZ(),opposite.getZ()) && clicked.getZ()<=Math.max(root.getZ(),opposite.getZ())
                && clicked.getY()>=opposite.getY() && clicked.getY()<=root.getY();
    }
    private static boolean assemble(ServerPlayer pl,BlockPos clicked){
        // Keep larger cubes ahead of incidental subsets. Prefer the clicked controller within each size.
        for(int size=3;size>=2;size--){
            if(tryController(pl,clicked,clicked,size))return true;
            for(int y=0;y<size;y++)for(int x=1-size;x<size;x++)for(int z=1-size;z<size;z++){
                if(x==0 && y==0 && z==0)continue;
                if(tryController(pl,clicked,clicked.offset(x,y,z),size))return true;
            }
        }
        return false;
    }
    private static boolean tryController(ServerPlayer pl,BlockPos clicked,BlockPos p,int size){
        var w=pl.serverLevel();
        if(!w.hasChunkAt(p))return false;
        var state=w.getBlockState(p);
        if(!(state.getBlock() instanceof SteamMachineBlock host)||formed(state))return false;
        var front=state.getValue(HORIZONTAL_FACING);
        if(!contains(p,front,size,clicked))return false;
        for(var t:TYPES)if(t.size==size && host.kind==t.controller() && assemble(pl,p,front,t))return true;
        return false;
    }
    private static boolean assemble(ServerPlayer pl,BlockPos p,Direction f,SteamComplex t){
        var w=pl.serverLevel();
        var kinds=new java.util.ArrayList<SteamAge.Kind>();
        for(var c:CELLS.get(t)){
            var q=offset(p,f,c.index,1);
            if(!w.hasChunkAt(q))return false;
            var s=w.getBlockState(q);
            if(!component(s)||formed(s))return false;
            if(s.getBlock() instanceof SteamMachineBlock machine){
                if(!(w.getBlockEntity(q) instanceof SteamMachineEntity m)||!m.readyForAssembly())return false;
                kinds.add(machine.kind);
            }
        }
        if(!composition(t,kinds))return false;
        for(var c:CELLS.get(t))if(!allowed(pl,offset(p,f,c.index,1)))return false;
        for(var c:CELLS.get(t)){
            var q=offset(p,f,c.index,1);
            var s=w.getBlockState(q).setValue(HORIZONTAL_FACING,f).setValue(WET,t==SteamComplex.SEPARATE).setValue(PART,c.index==0?ROOT+t.ordinal():c.index);
            if(!w.setBlock(q,s,UPDATE)){dissolve(w,p,s);return false;}
            if(w.getBlockEntity(q) instanceof SteamMachineEntity host)host.feed.clear();
            AssemblyUpdates.changed(w, q);
            com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork.blockChanged(w,q);
        }
        if(w.getBlockEntity(p) instanceof SteamMachineEntity m)m.startAssembly(false);
        pl.displayClientMessage(MoveEarthMessage.success(t.title()),true);
        return true;
    }
    // Delayed release runs in the controller tick. Only clear membership on an exact
    // component of that controller, preserving block identity and all other properties.
    public static boolean releasesOwnPart(SteamMachineEntity machine,Level level,BlockPos pos,BlockState next){
        var type=machine.complex();
        if(type==null || machine.getLevel()!=level || machine.isRemoved() || next==null)return false;
        var current=level.getBlockState(pos);
        if(!member(current) || current.setValue(WET,false).setValue(PART,0)!=next)return false;
        var front=machine.getBlockState().getValue(HORIZONTAL_FACING);
        if(current.getValue(HORIZONTAL_FACING)!=front || !root(pos,current).equals(machine.getBlockPos()))return false;
        int index=current.getValue(PART);
        for(var cell:CELLS.get(type))if(cell.index==index)return component(current);
        return false;
    }
    static void dissolve(Level w,BlockPos p,BlockState old){
        if(w.isClientSide || !formed(old))return;
        var f=old.getValue(HORIZONTAL_FACING);
        var origin=root(p,old);
        if(!w.hasChunkAt(origin))return;
        var t=origin.equals(p)?type(old):type(w.getBlockState(origin));
        if(t==null)return;
        // Release the controller last so that every member can still verify its parent.
        for(var c:CELLS.get(t).reversed()){
            var q=offset(origin,f,c.index,1);
            if(!w.hasChunkAt(q))continue;
            var s=w.getBlockState(q);
            if(!component(s)||s.getValue(HORIZONTAL_FACING)!=f||s.getValue(PART)!=(c.index==0?ROOT+t.ordinal():c.index))continue;
            if(w.getBlockEntity(q) instanceof SteamMachineEntity m)m.leaveAssembly();
            w.setBlock(q,s.setValue(WET,false).setValue(PART,0),UPDATE);
            AssemblyUpdates.changed(w, q);
            com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork.blockChanged(w,q);
        }
    }
    static ItemInteractionResult wrench(ItemStack stack,Level w,BlockPos p,BlockState s,Player player){
        if(!stack.is(ModItems.MAINTENANCE_WRENCH.get()))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(player instanceof ServerPlayer pl && allowed(pl,p)){
            var f=s.getValue(HORIZONTAL_FACING);
            if(formed(s)){
                var origin=root(p,s);
                if(!w.hasChunkAt(origin))return ItemInteractionResult.FAIL;
                var t=type(w.getBlockState(origin));
                if(t!=null){
                    for(var c:CELLS.get(t)){
                        var q=offset(origin,f,c.index,1);
                        if(!w.hasChunkAt(q)||!allowed(pl,q))return ItemInteractionResult.FAIL;
                    }
                    if(w.getBlockEntity(origin) instanceof SteamMachineEntity m && (m.data(1)>0 || m.transitioning())){
                        pl.displayClientMessage(MoveEarthMessage.warning(Component.translatable("industrial.moveearth_addtional.complex.busy")),true);
                        return ItemInteractionResult.FAIL;
                    }
                    if(!(w.getBlockEntity(origin) instanceof SteamMachineEntity root))return ItemInteractionResult.FAIL;
                    root.startAssembly(true);
                    return ItemInteractionResult.SUCCESS;
                }
                if(formed(w.getBlockState(p)))w.setBlock(p,s.setValue(WET,false).setValue(PART,0),UPDATE);
            }else{
                if(assemble(pl,p))return ItemInteractionResult.SUCCESS;
                pl.displayClientMessage(MoveEarthMessage.warning(Component.translatable("industrial.moveearth_addtional.complex.invalid")),true);
            }
        }
        return ItemInteractionResult.SUCCESS;
    }
    static InteractionResult open(Level w,BlockPos p,BlockState s,Player player){
        if(player instanceof ServerPlayer pl){
            var q=root(p,s);
            if(!w.hasChunkAt(q)||!w.mayInteract(player,p)||!w.mayInteract(player,q)||!MachineAccess.permitted(pl,p)
                    || !(w.getBlockEntity(q) instanceof SteamMachineEntity m)||m.complex()==null||!m.canUse(player))return InteractionResult.FAIL;
            pl.openMenu(m);
        }
        return InteractionResult.sidedSuccess(w.isClientSide);
    }
    static final class Frame extends Block {
        Frame(Properties props){
            super(props);
            registerDefaultState(defaultBlockState().setValue(WET,false).setValue(PART,0).setValue(HORIZONTAL_FACING,Direction.NORTH));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(WET,PART,HORIZONTAL_FACING);}
        @Override protected RenderShape getRenderShape(BlockState s){return formed(s)?RenderShape.INVISIBLE:RenderShape.MODEL;}
        @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState s,Level w,BlockPos p,Player pl,InteractionHand hand,BlockHitResult hit){
            if(formed(s) && stack.getItem() instanceof net.minecraft.world.item.BlockItem item
                    && (item.getBlock() instanceof MachineModuleBlock || item.getBlock() instanceof SteamPipeBlock))
                return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
            return wrench(stack,w,p,s,pl);
        }
        @Override protected InteractionResult useWithoutItem(BlockState s,Level w,BlockPos p,Player pl,BlockHitResult hit){
            return formed(s)?open(w,p,s,pl):InteractionResult.PASS;
        }
        @Override protected void onRemove(BlockState s,Level w,BlockPos p,BlockState next,boolean moving){
            if(!next.is(this))dissolve(w,p,s);
            super.onRemove(s,w,p,next,moving);
        }
    }
}
