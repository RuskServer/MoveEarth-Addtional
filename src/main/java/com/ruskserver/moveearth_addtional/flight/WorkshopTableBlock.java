package com.ruskserver.moveearth_addtional.flight;

import java.util.function.BiFunction;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

abstract class WorkshopTableBlock extends DesignTableBlock {
    private static final VoxelShape TOP = box(0, 10, 0, 16, 12, 16);
    // The right pedestal is one pixel wider. Rotate the entire north-facing model.
    private static final VoxelShape[] SHAPES = new VoxelShape[4];
    static {
        SHAPES[0] = Shapes.or(TOP, box(1, 0, 1, 6, 10, 15), box(11, 0, 1, 15, 10, 15),
                box(6, 2, 12, 11, 3, 14), box(1, 12, 10, 15, 16, 14));
        for (int turn = 1; turn < 4; turn++) {
            VoxelShape rotated = Shapes.empty();
            for (var part : SHAPES[turn - 1].toAabbs()) {
                rotated = Shapes.or(rotated, Shapes.box(1 - part.maxZ, part.minY, part.minX,
                        1 - part.minZ, part.maxY, part.maxX));
            }
            SHAPES[turn] = rotated;
        }
    }

    private final CustomPacketPayload.Type<?> openType;
    private final CustomPacketPayload.Type<?> exportType;
    private final BiFunction<ResourceLocation, BlockPos, CustomPacketPayload> openPacket;

    WorkshopTableBlock(Properties properties, CustomPacketPayload.Type<?> openType,
                       CustomPacketPayload.Type<?> exportType,
                       BiFunction<ResourceLocation, BlockPos, CustomPacketPayload> openPacket) {
        super(properties.noOcclusion());
        this.openType = openType;
        this.exportType = exportType;
        this.openPacket = openPacket;
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    protected final InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                                      BlockHitResult hit) {
        if (player instanceof ServerPlayer server && canUse(server, level.dimension().location(), pos, this)
                && server.connection.hasChannel(openType) && server.connection.hasChannel(exportType)) {
            PacketDistributor.sendToPlayer(server, openPacket.apply(level.dimension().location(), pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HORIZONTAL_FACING, rotation.rotate(state.getValue(HORIZONTAL_FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(HORIZONTAL_FACING)));
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[switch (state.getValue(HORIZONTAL_FACING)) {
            case NORTH -> 0;
            case EAST -> 1;
            case SOUTH -> 2;
            default -> 3;
        }];
    }
}
