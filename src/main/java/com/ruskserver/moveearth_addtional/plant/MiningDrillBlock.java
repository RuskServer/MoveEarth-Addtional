package com.ruskserver.moveearth_addtional.plant;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class MiningDrillBlock extends Block {
    public static final IntegerProperty LAYER = IntegerProperty.create("layer", 1, com.ruskserver.moveearth_addtional.vault.VaultSites.HEIGHT - 1);
    public static final BooleanProperty ANCHOR = BooleanProperty.create("anchor");

    private final VoxelShape[] cells;

    public MiningDrillBlock(Properties properties, String geometry, int layers) {
        super(properties);
        cells = loadShapes(geometry, layers);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LAYER, ANCHOR);
    }

    private static VoxelShape[] loadShapes(String geometry, int layers) {
        var cells = new VoxelShape[16 * 16 * layers];
        var cache = new HashMap<Long, VoxelShape>();
        try (var input = new DataInputStream(Objects.requireNonNull(
                MiningDrillBlock.class.getResourceAsStream("/moveearth/" + geometry + ".bin")))) {
            for (int i = 0; i < cells.length; i++)
                cells[i] = cache.computeIfAbsent(input.readLong(), MiningDrillBlock::shape);
            if (input.read() != -1) throw new IOException("Unexpected drill collision data");
        } catch (IOException e) {
            throw new IllegalStateException("Invalid mining drill collision data", e);
        }
        return cells;
    }

    private static VoxelShape shape(long mask) {
        if (mask == -1L) return Shapes.block();
        var shape = Shapes.empty();
        for (int i = 0; i < 64; i++) {
            if ((mask & (1L << i)) == 0) continue;
            int x = (i & 3) * 4, z = ((i >> 2) & 3) * 4, y = (i >> 4) * 4;
            shape = Shapes.or(shape, Block.box(x,y,z,x+4,y+4,z+4));
        }
        return shape.optimize();
    }

    public VoxelShape cell(int x, int layer, int z) {
        return cells[(layer-1)*256 + (z & 15)*16 + (x & 15)];
    }

    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, net.minecraft.world.level.Level level,
            BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            if (com.ruskserver.moveearth_addtional.vault.VaultSites.isVault(state))
                com.ruskserver.moveearth_addtional.vault.VaultService.open(serverPlayer, pos);
            else PlantService.open(serverPlayer, pos);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return cells == null || state.getValue(LAYER) > cells.length / 256 ? Shapes.empty() : cell(pos.getX(), state.getValue(LAYER), pos.getZ());
    }
}
