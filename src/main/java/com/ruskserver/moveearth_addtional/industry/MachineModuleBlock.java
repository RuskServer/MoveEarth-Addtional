package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.shapes.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** A module occupies its own cell. Only the indicated mounting face owns it. */
public final class MachineModuleBlock extends Block implements EntityBlock {
    public enum Kind { MOTOR, DRIVE, RADIATOR, STABILIZER, RECOVERY;
        public boolean top() { return this==RADIATOR || this==RECOVERY; }
    }
    public final Kind kind;

    MachineModuleBlock(Kind kind,Properties properties) {
        super(properties.noOcclusion());
        this.kind=kind;
    }

    public static boolean accepts(Kind kind,Direction front,Direction side) {
        return switch (kind) {
            case MOTOR -> side==front.getOpposite();
            case DRIVE, STABILIZER -> side.getAxis().isHorizontal() && side.getAxis()!=front.getAxis();
            case RADIATOR, RECOVERY -> side==Direction.UP;
        };
    }

    public static Direction powerFace(BlockState state) {
        return state.getBlock() instanceof MachineModuleBlock module && module.kind==Kind.MOTOR
                ? state.getValue(HORIZONTAL_FACING) : null;
    }

    static boolean recovery(BlockState state) {
        return state.getBlock() instanceof MachineModuleBlock mod && mod.kind==Kind.RECOVERY;
    }

    private boolean host(BlockState state) {
        if(ComplexAssembly.member(state))return kind!=Kind.STABILIZER;
        if(kind==Kind.STABILIZER) return state.getBlock() instanceof MachineModuleBlock mod && mod.kind==Kind.DRIVE;
        if(kind==Kind.MOTOR) return motorHost(state);
        return state.getBlock() instanceof SteamMachineBlock || state.getBlock() instanceof SteamTurbineBlock;
    }

    static boolean motorHost(BlockState state) {
        return state.getBlock() instanceof SteamMachineBlock machine && machine.kind!=SteamAge.Kind.BOILER;
    }

    public static boolean attached(BlockState state, Kind kind, Direction side, Direction front) {
        return state.getBlock() instanceof MachineModuleBlock mod && mod.kind==kind && accepts(kind,front,side)
                && state.getValue(HORIZONTAL_FACING)==(kind.top()?front:side);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(HORIZONTAL_FACING);
    }
    @Override protected BlockState rotate(BlockState state,Rotation rot) {
        return state.setValue(HORIZONTAL_FACING,rot.rotate(state.getValue(HORIZONTAL_FACING)));
    }
    @Override protected BlockState mirror(BlockState state,Mirror mirror) {
        return rotate(state,mirror.getRotation(state.getValue(HORIZONTAL_FACING)));
    }
    // Shafts extend straight outwards. A motor may cap the shaft, but cannot carry another stage.
    private boolean fits(BlockState base,Direction side) {
        if(base.getBlock() instanceof MachineModuleBlock mod && mod.kind==Kind.DRIVE
                && (kind==Kind.DRIVE || kind==Kind.MOTOR)) return side==base.getValue(HORIZONTAL_FACING);
        return host(base) && accepts(kind,base.getValue(HORIZONTAL_FACING),side);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var side=ctx.getClickedFace();
        var level=ctx.getLevel();
        var pos=ctx.getClickedPos().relative(side.getOpposite());
        var base=level.getBlockState(pos);
        if(!fits(base,side)) return null;
        if(ComplexAssembly.formed(base)){
            var origin=ComplexAssembly.root(pos,base);
            if(!level.hasChunkAt(origin))return null;
            var type=ComplexAssembly.type(level.getBlockState(origin));
            var front=base.getValue(HORIZONTAL_FACING);
            if(type==null || !ComplexAssembly.loaded(level,origin,front,type))return null;
            if(ctx.getPlayer() instanceof ServerPlayer pl && (!level.mayInteract(pl,origin)
                    || !MachineAccess.permitted(pl,origin) || !MachineDrive.sameOwner(pl.serverLevel(),pos,origin)))return null;
            for(var q:MachineDrive.surface(origin,front,side,type.size)){
                var outside=q.relative(side);
                if(!level.hasChunkAt(outside) || attached(level.getBlockState(outside),kind,side,front))return null;
            }
        }
        if((kind==Kind.DRIVE || kind==Kind.MOTOR) && base.getBlock() instanceof MachineModuleBlock) {
            var root=pos.relative(side.getOpposite());
            if(!level.hasChunkAt(root)) return null;
            var target=level.getBlockState(root);
            if(kind==Kind.MOTOR && target.getBlock() instanceof MachineModuleBlock mod && mod.kind==Kind.DRIVE
                    && target.getValue(HORIZONTAL_FACING)==side) {
                root=root.relative(side.getOpposite());
                if(!level.hasChunkAt(root)) return null;
                target=level.getBlockState(root);
            }
            if(!host(target) || !accepts(Kind.DRIVE,target.getValue(HORIZONTAL_FACING),side)) return null;
        }
        if(ctx.getPlayer() instanceof ServerPlayer player && (!level.mayInteract(player,pos)
                || !MachineAccess.permitted(player,pos) || !MachineAccess.permitted(player,ctx.getClickedPos()))) return null;
        return defaultBlockState().setValue(HORIZONTAL_FACING,kind.top()?base.getValue(HORIZONTAL_FACING):side);
    }
    @Override protected BlockState updateShape(BlockState state,Direction dir,BlockState neighbor,LevelAccessor level,BlockPos pos,BlockPos other) {
        var side=kind.top()?Direction.UP:state.getValue(HORIZONTAL_FACING);
        if(dir==side.getOpposite() && (!fits(neighbor,side) || kind.top() && neighbor.getValue(HORIZONTAL_FACING)!=state.getValue(HORIZONTAL_FACING)))
        {
            if(kind==Kind.STABILIZER){
                for(var d:Direction.Plane.HORIZONTAL){
                    if(d==dir || !level.hasChunkAt(pos.relative(d)))continue;
                    var otherDrive=level.getBlockState(pos.relative(d));
                    if(fits(otherDrive,d.getOpposite()))return state.setValue(HORIZONTAL_FACING,d.getOpposite());
                }
            }
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext context) {
        if(kind==Kind.RADIATOR) return box(0,0,0,16,11,16);
        if(kind==Kind.RECOVERY) return box(0,0,0,16,16,16);
        return box(0,0,0,16,15,16);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new Mount(pos,state); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,LivingEntity placer,ItemStack stack) {
        super.setPlacedBy(level,pos,state,placer,stack);
        if(!level.isClientSide) level.blockEvent(pos,this,1,0);
    }
    @Override protected boolean triggerEvent(BlockState state,Level level,BlockPos pos,int id,int data) {
        if(id!=1) return false;
        if(level.isClientSide && level.getBlockEntity(pos) instanceof Mount mount) mount.deployedAt=level.getGameTime();
        return true;
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state,level,pos,old,moving);
        if(kind==Kind.MOTOR || kind==Kind.RECOVERY) ConduitNetwork.blockChanged(level,pos);
    }
    @Override protected void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
        if(kind==Kind.MOTOR || kind==Kind.RECOVERY) ConduitNetwork.blockChanged(level,pos);
        super.onRemove(state,level,pos,next,moving);
    }
    public static final class Mount extends BlockEntity {
        public long deployedAt=-100;
        private HeatRecovery recovery;
        private long powerWindow=Long.MIN_VALUE;
        private int drawn;
        int drawPower(net.minecraft.server.level.ServerLevel world,UtilitySupply supply,int request){
            long window=world.getGameTime()/5;
            if(window!=powerWindow){powerWindow=window;drawn=0;}
            int available=Math.min(request,MachineDrive.BUFFER-drawn);
            if(available<=0)return 0;
            int actual=supply.energy(world,worldPosition,available);
            drawn+=actual;
            return actual;
        }
        HeatRecovery exchanger() {
            if(recovery==null) recovery=new HeatRecovery(this);
            return recovery;
        }
        @Override protected void saveAdditional(net.minecraft.nbt.CompoundTag tag,HolderLookup.Provider lookup) {
            super.saveAdditional(tag,lookup);
            if(recovery!=null) recovery.save(tag);
        }
        @Override protected void loadAdditional(net.minecraft.nbt.CompoundTag tag,HolderLookup.Provider lookup) {
            super.loadAdditional(tag,lookup);
            if(recovery(getBlockState())) exchanger().load(tag);
        }
        Mount(BlockPos pos,BlockState state) { super(SteamAge.MOUNT.get(),pos,state); }
    }
}
