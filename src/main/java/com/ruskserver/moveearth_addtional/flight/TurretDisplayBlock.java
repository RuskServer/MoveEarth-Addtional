package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.industry.UnitBlock;
import com.ruskserver.moveearth_addtional.s2.governance.DeploymentRegister;
import com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule;
import com.ruskserver.lunar.api.LunarPlacementFootprint;
import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import com.ruskserver.moveearth_addtional.s2.territory.TerritoryPlacementAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.LinkedHashMap;
import java.util.Map;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** Only the bottom centre owns items and ticks. */
public final class TurretDisplayBlock extends UnitBlock implements EntityBlock, LunarPlacementFootprint {
    static final IntegerProperty PART = IntegerProperty.create("part", 0, 26);
    static final int ROOT = 4;

    public TurretDisplayBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PART, ROOT).setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    static BlockPos offset(int part) {
        return new BlockPos(part % 3 - 1, part / 9, part / 3 % 3 - 1);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, HORIZONTAL_FACING);
    }

    @Override
    public TurretDisplayEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == ROOT ? new TurretDisplayEntity(pos, state) : null;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(PART) == ROOT ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        var p = offset(state.getValue(PART));
        int inset = p.getY() == 0 ? 1 : 3;
        int top = p.getY() == 2 ? (p.getX() == 0 && p.getZ() == 0 ? 4 : 10) : 16;
        return box(p.getX() < 0 ? inset : 0, 0, p.getZ() < 0 ? inset : 0,
                p.getX() > 0 ? 16 - inset : 16, top, p.getZ() > 0 ? 16 - inset : 16);
    }

    @Override
    public BlockState intendedPlacementState(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public Map<BlockPos, BlockState> additionalPlacementCells(BlockPlaceContext context, BlockState primary) {
        var cells = new LinkedHashMap<BlockPos, BlockState>();
        for (int i = 0; i < 27; i++) if (i != ROOT) cells.put(offset(i), primary.setValue(PART, i));
        return cells;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var level = context.getLevel();
        var root = context.getClickedPos();
        var player = context.getPlayer();
        if (player == null || level.isOutsideBuildHeight(root.above(2))
                || !level.getBlockState(root.below()).isFaceSturdy(level, root.below(), Direction.UP)
                || LunarShips.projectBacking(level, net.minecraft.world.phys.Vec3.atCenterOf(root)).isPresent()) return null;
        if(player instanceof ServerPlayer user&&!DeploymentRegister.mayPlace(user,root,GovernanceRule.Target.TURRET))return null;
        var primary = intendedPlacementState(context);
        var collision = CollisionContext.of(player);
        for (var entry : additionalPlacementCells(context, primary).entrySet()) {
            var cell = root.offset(entry.getKey());
            if (!level.hasChunkAt(cell) || !level.getWorldBorder().isWithinBounds(cell)
                    || !level.getBlockState(cell).isAir() || !level.isUnobstructed(entry.getValue(), cell, collision)
                    || !player.mayUseItemAt(cell, context.getClickedFace(), context.getItemInHand())
                    || player instanceof ServerPlayer server && !TerritoryPlacementAccess.mayPlace(server, server.serverLevel(), cell)) return null;
        }
        return primary;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos root, BlockState state, LivingEntity placer, ItemStack stack) {
        if (level.isClientSide || state.getValue(PART) != ROOT) return;
        if (level.getBlockEntity(root) instanceof TurretDisplayEntity display && placer != null) display.setOwner(placer.getUUID());
        for (int i = 0; i < 27; i++) {
            if (i == ROOT) continue;
            var cell = root.offset(offset(i));
            if (!level.getBlockState(cell).isAir() || !level.setBlock(cell, state.setValue(PART, i), UPDATE_ALL)) {
                level.destroyBlock(root, !(placer instanceof Player p && p.isCreative()), placer);
                break;
            }
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.isEmpty() && !stack.is(ModItems.CANNON_BLUEPRINT.get())
                && !stack.is(ModItems.SHIP_CHAIN_GUN.get()) && !stack.is(ModItems.CHAIN_GUN_ROUND.get()))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer server) {
            var root = pos.subtract(offset(state.getValue(PART)));
            if (!(level.getBlockEntity(root) instanceof TurretDisplayEntity display)
                    || !display.canEdit(server) || !TerritoryPlacementAccess.mayPlace(server, server.serverLevel(), root))
                return ItemInteractionResult.FAIL;
            display.interact(server, stack);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    public static net.neoforged.neoforge.items.IItemHandler input(Level level, BlockPos pos, BlockState state, Direction side) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel world) || side == null
                || side.getAxis().isVertical() || side.getAxis() == state.getValue(HORIZONTAL_FACING).getAxis()) return null;
        var delta = offset(state.getValue(PART));
        if (!delta.equals(side.getNormal())) return null;
        return new TurretInput(world, pos.immutable(), pos.subtract(delta), state);
    }

    public static BlockPos rearSocket(BlockState state, BlockPos pos, Direction face) {
        var offset = offset(state.getValue(PART));
        if (face != state.getValue(HORIZONTAL_FACING).getOpposite() || offset.getX()*face.getStepX()+offset.getZ()*face.getStepZ() != 1)
            return null;
        return pos.subtract(offset).relative(face);
    }

    public static Direction powerInput(BlockState state) {
        if (!state.is(ModBlocks.ELECTRIC_TURRET.get())) return null;
        Direction rear = state.getValue(HORIZONTAL_FACING).getOpposite();
        return offset(state.getValue(PART)).equals(rear.getNormal()) ? rear : null;
    }

    public static Direction steamInput(BlockState state) {
        if (!state.is(ModBlocks.STEAM_TURRET.get())) return null;
        Direction rear = state.getValue(HORIZONTAL_FACING).getOpposite();
        return offset(state.getValue(PART)).equals(rear.getNormal()) ? rear : null;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.TURRET_DISPLAY.get() || state.getValue(PART) != ROOT) return null;
        return (world, pos, placed, entity) -> ((TurretDisplayEntity) entity).tick();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (steamInput(state) != null || powerInput(state) != null) ConduitNetwork.blockChanged(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && !level.isClientSide) {
            if(state.getValue(PART)==ROOT&&level instanceof net.minecraft.server.level.ServerLevel server)
                DeploymentRegister.removed(server,pos);
            if (steamInput(state) != null || powerInput(state) != null) ConduitNetwork.blockChanged(level, pos);
            if (state.getValue(PART) == ROOT && level.getBlockEntity(pos) instanceof TurretDisplayEntity display)
                display.releaseContents();
        }
        super.onRemove(state, level, pos, next, moving);
        if (level.isClientSide || next.is(this)) return;
        int part = state.getValue(PART);
        var root = pos.subtract(offset(part));
        // Only the root owns an item. Lost shell cells disable firing until redeployment.
        if (part != ROOT) return;
        for (int i = 0; i < 27; i++) {
            if (i == ROOT) continue;
            var cell = root.offset(offset(i));
            if (level.getBlockState(cell) == state.setValue(PART, i)) level.removeBlock(cell, false);
        }
    }
}
