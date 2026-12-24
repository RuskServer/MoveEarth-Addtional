package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.lunar.api.LunarPlacementFootprint;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.ruskserver.moveearth_addtional.s2.reinforcement.ReinforcementSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritoryPlacementAccess;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import com.ruskserver.lunar.api.LunarBlockMass;
import com.ruskserver.lunar.api.LunarShips;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ChainGunBlock extends Block implements EntityBlock, LunarPlacementFootprint, LunarBlockMass {
    static final int LENGTH = 5;
    private static final int END_OFFSET = 24;
    private static final int DESIGNED_INTERIOR_FOUR = END_OFFSET * 2;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, DESIGNED_INTERIOR_FOUR);
    private static final VoxelShape[][] SHAPES = createShapes();

    public ChainGunBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST).setValue(PART, 0));
    }

    @Override
    public ChainGunMagazine newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == 0 ? new ChainGunMagazine(pos, state) : null;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, PART);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(PART) == 0 ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.INVISIBLE;
    }

    public static Direction facing(BlockState state) {
        return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(facing(state)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(facing(state)));
    }

    @Override
    public BlockState intendedPlacementState(BlockPlaceContext context) {
        var design = CannonDesign.fromItem(context.getItemInHand());
        return design == null || !design.manufacturable() ? null
                : defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = intendedPlacementState(context);
        if (state == null) return null;
        var player = context.getPlayer();
        var collision = player == null ? CollisionContext.empty() : CollisionContext.of(player);
        for (var extra : additionalPlacementCells(context, state).entrySet()) {
            var cell = pos.offset(extra.getKey());
            if (!level.hasChunkAt(cell) || !LunarPlacementFootprint.withinWorldBorder(level, cell)
                    || !level.getBlockState(cell).isAir()
                    || !level.isUnobstructed(extra.getValue(), cell, collision)
                    || player != null && !player.mayUseItemAt(cell, context.getClickedFace(), context.getItemInHand())) return null;
            if (player instanceof ServerPlayer server && !mayExtend(server, pos, cell)) return null;
        }
        return state;
    }

    @Override
    public Map<BlockPos, BlockState> additionalPlacementCells(BlockPlaceContext context, BlockState primary) {
        var design = CannonDesign.fromItem(context.getItemInHand());
        int length = design == null ? LENGTH : design.length();
        var cells = new LinkedHashMap<BlockPos, BlockState>();
        for (int i = 1; i < length; i++) {
            cells.put(BlockPos.ZERO.relative(facing(primary), i), primary.setValue(PART, part(i, length, design)));
        }
        return cells;
    }

    private static boolean mayExtend(ServerPlayer player, BlockPos rear, BlockPos cell) {
        var level = player.serverLevel();
        var ship = LunarShips.shipAtBacking(level, rear);
        return ship.equals(LunarShips.shipAtBacking(level, cell)) && TerritoryPlacementAccess.mayPlace(player, level, cell);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide() || state.getValue(PART) != 0) return;
        var design = CannonDesign.fromItem(stack);
        int length = design == null ? LENGTH : design.length();
        if (level.getBlockEntity(pos) instanceof ChainGunMagazine magazine) magazine.configure(design);
        int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int i = 1; i < length; i++) {
            var cell = pos.relative(facing(state), i);
            if (level.getBlockState(cell).isAir() && level.setBlock(cell, state.setValue(PART, part(i, length, design)), quiet)) continue;
            for (int j = 1; j < i; j++) level.setBlock(pos.relative(facing(state), j), Blocks.AIR.defaultBlockState(), quiet);
            level.destroyBlock(pos, true, placer);
            return;
        }
        for (int i = 0; i < length; i++) level.blockUpdated(pos.relative(facing(state), i), this);
    }

    static int part(int index, int length, CannonDesign design) {
        if (design == null) return index;
        if (index == length - 1) return END_OFFSET + index;
        return index == LENGTH - 1 ? DESIGNED_INTERIOR_FOUR : index;
    }

    private static int index(BlockState state) { return state.getValue(PART) == DESIGNED_INTERIOR_FOUR ? LENGTH - 1 : state.getValue(PART) % END_OFFSET; }

    @Override
    public Double overrideMass(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChainGunBlock)) return null;
        int idx = index(state);
        BlockPos origin = idx == 0 ? pos : pos.relative(facing(state), -idx);
        if (level.getBlockEntity(origin) instanceof ChainGunMagazine magazine) {
            CannonDesign design = magazine.design();
            return idx == 0 ? design.breechMass() : design.barrelBlockMass();
        }
        return null;
    }

    @Override
    public double addedMass(ServerLevel level, BlockPos pos) {
        return 0.0;
    }

    @Override
    public long revision(ServerLevel level, net.minecraft.world.level.levelgen.structure.BoundingBox bounds) {
        return 0L;
    }

    public static void registerMass() {
        LunarShips.registerBlockMass(com.ruskserver.moveearth_addtional.block.ModBlocks.SHIP_CHAIN_GUN.get());
    }

    private static boolean isEnd(int part) {
        return part == LENGTH - 1 || part >= END_OFFSET && part < DESIGNED_INTERIOR_FOUR;
    }

    static boolean sameAssembly(BlockState state, BlockState neighbor, Direction towardNeighbor) {
        if (!(state.getBlock() instanceof ChainGunBlock) || !neighbor.is(state.getBlock())
                || facing(state) != facing(neighbor)) return false;
        int step = towardNeighbor == facing(state) ? 1 : towardNeighbor == facing(state).getOpposite() ? -1 : 0;
        if (step == 1) return !isEnd(state.getValue(PART)) && index(neighbor) == index(state) + 1;
        return step == -1 && !isEnd(neighbor.getValue(PART)) && index(neighbor) == index(state) - 1;
    }

    static boolean matches(BlockState root, BlockState part, int index) {
        return part.is(root.getBlock()) && facing(root) == facing(part) && part.getValue(PART) == index;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        int part = state.getValue(PART);
        boolean front = direction == facing(state) && !isEnd(part);
        boolean rear = direction == facing(state).getOpposite() && index(state) > 0;
        if ((front || rear) && !(neighbor.is(this) && facing(state) == facing(neighbor)
                && index(neighbor) == index(state) + (front ? 1 : -1))
                && level instanceof ServerLevel server && mayCollapse(server, pos, neighborPos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    private static boolean mayCollapse(ServerLevel level, BlockPos pos, BlockPos neighbor) {
        if (ReinforcementSavedData.get(level).get(pos).isPresent()
                || !LunarShips.shipAtBacking(level, pos).equals(LunarShips.shipAtBacking(level, neighbor))) return false;
        var territories = TerritorySavedData.get(level.getServer());
        var dimension = level.dimension().location();
        var owner = territories.controllingNation(level.getServer(), dimension, pos);
        return owner.isEmpty() || owner.equals(territories.controllingNation(level.getServer(), dimension, neighbor));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel server && state.getValue(PART) > 0
                && (player.isCreative() || !player.hasCorrectToolForDrops(state, level, pos))) {
            var rear = pos.relative(facing(state).getOpposite(), index(state));
            if (matches(state, level.getBlockState(rear), 0) && mayCollapse(server, rear, pos)) {
                level.setBlock(rear, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        var rear = pos.relative(facing(state).getOpposite(), index(state));
        if (player instanceof ServerPlayer server && FlightControl.canFuel(server,rear)
                && level.getBlockEntity(rear) instanceof ChainGunMagazine gun) {
            var excess = gun.reclaim();
            if (!excess.isEmpty()) server.getInventory().placeItemBackInInventory(excess);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.CHAIN_GUN_ROUND.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer server) {
            var rear = pos.relative(facing(state).getOpposite(), index(state));
            if (!FlightControl.canFuel(server, rear)) {
                server.sendSystemMessage(MoveEarthMessage.error(Component.translatable("flight.moveearth_addtional.access")));
            } else if (matches(state, level.getBlockState(rear), 0) && level.getBlockEntity(rear) instanceof ChainGunMagazine magazine) {
                if (!magazine.accepts(stack)) {
                    server.sendSystemMessage(MoveEarthMessage.error(Component.translatable("cannon.moveearth_addtional.wrong_ammunition")));
                    return ItemInteractionResult.CONSUME;
                }
                if (magazine.design().caliber() > 40) {
                    server.sendSystemMessage(MoveEarthMessage.info(Component.translatable("ammo.moveearth_addtional.hoist")));
                    return ItemInteractionResult.CONSUME;
                }
                if (!magazine.canMix(stack)) {
                    server.sendSystemMessage(MoveEarthMessage.error(Component.translatable("cannon.moveearth_addtional.mixed_ammunition")));
                    return ItemInteractionResult.CONSUME;
                }
                int accepted = magazine.load(stack);
                if (!server.isCreative()) stack.shrink(accepted);
                server.sendSystemMessage(MoveEarthMessage.info(Component.translatable(
                        "flight.moveearth_addtional.chain_gun_loaded", magazine.rounds(), magazine.capacity())));
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder loot) {
        if (state.getValue(PART) != 0) return List.of();
        var drops = new ArrayList<>(super.getDrops(state, loot));
        if (loot.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ChainGunMagazine magazine) {
            if (magazine.design() == null) return List.of();
            for (var drop : drops) if (drop.is(ModItems.SHIP_CHAIN_GUN.get())) magazine.design().applyTo(drop);
            var ammo = magazine.ammunition();
            if (!ammo.isEmpty()) drops.add(ammo);
        }
        return drops;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int part = state.getValue(PART);
        int shape = part < LENGTH ? part : part >= END_OFFSET && part < DESIGNED_INTERIOR_FOUR ? LENGTH - 1 : 3;
        return SHAPES[facing(state).get2DDataValue()][shape];
    }

    private static VoxelShape[][] createShapes() {
        var shapes = new VoxelShape[4][LENGTH];
        var east = new VoxelShape[]{box(0, 3, 1, 16, 16, 15), box(0, 3, 1, 16, 14, 15),
                Shapes.or(box(0, 4, 1, 11, 13, 15), box(11, 5, 5, 16, 11, 11)),
                box(0, 4.5, 4.5, 16, 11.5, 11.5),
                Shapes.or(box(0, 4.5, 4.5, 10, 11.5, 11.5), box(10, 3, 3, 16, 13, 13))};
        var facing = Direction.EAST;
        var row = east;
        for (int turn = 0; turn < 4; turn++) {
            shapes[facing.get2DDataValue()] = row;
            facing = facing.getClockWise();
            var next = new VoxelShape[LENGTH];
            for (int i = 0; i < LENGTH; i++) {
                next[i] = Shapes.empty();
                for (var b : row[i].toAabbs()) next[i] = Shapes.or(next[i], Shapes.box(1 - b.maxZ, b.minY, b.minX,
                        1 - b.minZ, b.maxY, b.maxX));
            }
            row = next;
        }
        return shapes;
    }
}
