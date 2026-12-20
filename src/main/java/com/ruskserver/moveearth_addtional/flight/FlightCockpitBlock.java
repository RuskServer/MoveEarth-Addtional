package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.industry.StoneAge;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class FlightCockpitBlock extends FlightBlock implements EntityBlock {
    private static final VoxelShape NORTH = Shapes.or(box(1, 0, 1, 15, 3, 15),
            box(4, 3, 2, 12, 9, 7), box(2, 8, 1, 14, 11, 8),
            box(4, 10, 2, 12, 13.5, 7.5), box(8.7, 11, 7, 12, 16, 9.8));
    private static final VoxelShape EAST = turn(NORTH);
    private static final VoxelShape SOUTH = turn(EAST);
    private static final VoxelShape WEST = turn(SOUTH);

    public FlightCockpitBlock(Properties properties) {
        super(properties, true);
    }

    @Override
    public FlightFuel newBlockEntity(BlockPos pos, BlockState state) {
        return new FlightFuel(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(BlockStateProperties.FACING);
        return switch (facing) {
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            default -> NORTH;
        };
    }

    private static VoxelShape turn(VoxelShape original) {
        VoxelShape rotated = Shapes.empty();
        for (var box : original.toAabbs()) {
            rotated = Shapes.or(rotated, Shapes.box(1 - box.maxZ, box.minY, box.minX,
                    1 - box.minZ, box.maxY, box.maxX));
        }
        return rotated;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.COAL) && !stack.is(Items.CHARCOAL)
                && !stack.is(StoneAge.COKE.get()))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer server) {
            if (!FlightControl.canFuel(server, pos)) {
                server.sendSystemMessage(MoveEarthMessage.error(Component.translatable("flight.moveearth_addtional.access")));
            } else if (level.getBlockEntity(pos) instanceof FlightFuel fuel) {
                int accepted = fuel.refuel(stack.getCount());
                if (accepted > 0) {
                    if (!server.isCreative()) stack.shrink(accepted);
                    server.sendSystemMessage(MoveEarthMessage.info(Component.translatable(
                            "flight.moveearth_addtional.refueled", Math.round(fuel.remaining() / FlightFuel.CAPACITY * 100))));
                } else {
                    server.sendSystemMessage(MoveEarthMessage.info(Component.translatable("flight.moveearth_addtional.tank_full")));
                }
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }
}
