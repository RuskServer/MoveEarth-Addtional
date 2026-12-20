package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.lunar.api.LunarBaseBlockMass;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

public class CokeOvenBlock extends Block implements LunarBaseBlockMass {
    enum Kind {
        CASING(3), FIREBOX(12), EXHAUST(5);

        final double shipMass;

        Kind(double shipMass) {
            this.shipMass = shipMass;
        }
    }

    static final int UNFORMED = 0;
    static final int CENTER = index(1, 1, 1);
    static final int DOOR = index(1, 1, 0);
    static final int CHIMNEY = index(1, 2, 1);
    static final IntegerProperty PART = IntegerProperty.create("part", 0, 27);
    static final BooleanProperty GLOW = BooleanProperty.create("glow");
    final Kind kind;
    final boolean blastFurnace;

    CokeOvenBlock(Properties properties, Kind kind) {
        this(properties, kind, false);
    }

    CokeOvenBlock(Properties properties, Kind kind, boolean blastFurnace) {
        super(properties);
        this.kind = kind;
        this.blastFurnace = blastFurnace;
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(PART, UNFORMED).setValue(GLOW, false));
    }

    @Override
    public double lunarBaseMass() {
        return kind.shipMass;
    }

    static int index(int x, int y, int z) { return 1 + x + 3 * z + 9 * y; }

    static BlockPos offset(BlockPos door, Direction front, int part, int sign) {
        int i = part - 1;
        return door.relative(front.getClockWise(), sign * (i % 3 - 1))
                .above(sign * (i / 9 - 1)).relative(front.getOpposite(), sign * (i / 3 % 3));
    }

    static boolean frontGlow(int part) {
        return part >= 1 && part <= DOOR + 1 && (part - 1) / 3 % 3 == 0;
    }

    static Direction front(BlockState state) { return state.getValue(BlockStateProperties.HORIZONTAL_FACING); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, PART, GLOW);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
                context.getHorizontalDirection().getOpposite());
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(front(state)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        int part = state.getValue(PART);
        if (part != UNFORMED) {
            part = index(2 - (part - 1) % 3, (part - 1) / 9, (part - 1) / 3 % 3);
        }
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, mirror.mirror(front(state))).setValue(PART, part);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                          Player player, BlockHitResult hit) {
        int part = state.getValue(PART);
        if (part == UNFORMED && kind != Kind.FIREBOX) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) {
            BlockPos door = part == UNFORMED ? pos : offset(pos, front(state), part, -1);
            if (!level.hasChunkAt(door) || !level.mayInteract(player, door)
                    || !MachineAccess.permitted(server, door)) return InteractionResult.FAIL;
            if (level.getBlockEntity(door) instanceof CokeOvenEntity oven) {
                if (!oven.tryForm(server)) {
                    server.sendSystemMessage(MoveEarthMessage.error(StoneAge.text(blastFurnace ? "blast_furnace.incomplete" : "oven.incomplete")));
                    return InteractionResult.FAIL;
                }
                server.openMenu(oven);
            } else {
                CokeOvenEntity.clearFormation(level, door, front(state), null, blastFurnace);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide()) {
            int part = state.getValue(PART);
            Direction front = front(state);
            if (kind == Kind.FIREBOX && level.getBlockEntity(pos) instanceof CokeOvenEntity oven) {
                Containers.dropContents(level, pos, oven.inventory());
            }
            if (part != UNFORMED) {
                BlockPos door = offset(pos, front, part, -1);
                CokeOvenEntity.clearFormation(level, door, front, pos, blastFurnace);
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }

    static final class Firebox extends CokeOvenBlock implements EntityBlock {
        Firebox(Properties properties) { super(properties, Kind.FIREBOX); }

        Firebox(Properties properties, boolean blastFurnace) { super(properties, Kind.FIREBOX, blastFurnace); }

        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new CokeOvenEntity(pos, state);
        }

        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
                Level level, BlockState state, BlockEntityType<T> type) {
            if (type != StoneAge.OVEN.get()) return null;
            if(level.isClientSide())return WorkshopAudio::tick;
            return (world, pos, placed, entity) -> ((CokeOvenEntity) entity).tick();
        }
    }

}
