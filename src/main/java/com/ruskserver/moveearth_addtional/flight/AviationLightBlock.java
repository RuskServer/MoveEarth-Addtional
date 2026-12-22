package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import com.ruskserver.moveearth_addtional.industry.MachineAccess;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public final class AviationLightBlock extends FlightBlock implements EntityBlock {
    public static final IntegerProperty MODE = IntegerProperty.create("lamp",0,AviationLights.Kind.values().length-1);
    public static final BooleanProperty ON = BlockStateProperties.LIT;
    private static final DirectionProperty FACE = BlockStateProperties.FACING;
    private static final VoxelShape[] SHAPES = new VoxelShape[6];
    static {
        for (Direction d:Direction.values()) {
            int x=d.getStepX(),y=d.getStepY(),z=d.getStepZ();
            SHAPES[d.ordinal()]=box(min(x),min(y),min(z),16-min(-x),16-min(-y),16-min(-z));
        }
    }
    private static int min(int n) { return n==1?0:n==-1?10:3; }
    public AviationLightBlock(Properties p) {
        super(p,false);
        registerDefaultState(defaultBlockState().setValue(MODE,0).setValue(ON,true));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(MODE,ON);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACE,c.getClickedFace());
    }
    @Override protected VoxelShape getShape(BlockState s,BlockGetter level,BlockPos p,CollisionContext ctx) {
        return SHAPES[s.getValue(FACE).ordinal()];
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) {
            if (!p.mayBuild() || p.isSpectator() || AirTdm.arena(level)
                    || !(VehicleSpace.bodyAt(p.serverLevel(),pos)!=null ? FlightControl.allowed(p,pos)
                    : level.mayInteract(p,pos) && MachineAccess.permitted(p,pos))) return InteractionResult.FAIL;
            var next=state.cycle(MODE);
            level.setBlock(pos,next,2);
            p.displayClientMessage(MoveEarthMessage.info(Component.translatable("flight.moveearth_addtional.lamp."+next.getValue(MODE))),true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    public static final class Lamp extends BlockEntity {
        public Lamp(BlockPos p,BlockState s) { super(ModBlockEntities.AVIATION_LIGHT.get(),p,s); }
    }
    @Override public Lamp newBlockEntity(BlockPos pos,BlockState state) { return new Lamp(pos,state); }
}
