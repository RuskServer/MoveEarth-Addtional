package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import com.ruskserver.moveearth_addtional.industry.routing.RoutableConduit;
import com.ruskserver.moveearth_addtional.flight.TurretDisplayBlock;
import net.minecraft.core.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import static com.ruskserver.moveearth_addtional.industry.UtilityLines.*;
import java.util.function.Function;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.shapes.*;

public class SteamPipeBlock extends Block implements RoutableConduit {
    private static final double PIPE_MIN = 6.5;


    public static final IntegerProperty LINES = IntegerProperty.create("lines",1,15);
    private final int bit;

    static final class Bundle extends SteamPipeBlock {
        Bundle(Properties properties) { super(properties,0); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(LINES);
        }
        @Override public net.minecraft.world.item.ItemStack getCloneItemStack(BlockState state,
                net.minecraft.world.phys.HitResult hit, net.minecraft.world.level.LevelReader level, BlockPos pos,
                net.minecraft.world.entity.player.Player player) {
            int bits=mask(state);
            return bits==0 ? net.minecraft.world.item.ItemStack.EMPTY
                    : new net.minecraft.world.item.ItemStack(single(Integer.lowestOneBit(bits)));
        }
    }
    SteamPipeBlock(Properties properties) { this(properties,STEAM); }
    SteamPipeBlock(Properties properties,int bit) {
        super(properties.noOcclusion());
        this.bit=bit;
        BlockState state = defaultBlockState();
        for (BooleanProperty property : PipeBlock.PROPERTY_BY_DIRECTION.values()) state = state.setValue(property, false);
        registerDefaultState(state);
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PipeBlock.PROPERTY_BY_DIRECTION.values().toArray(BooleanProperty[]::new));
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (mask(previous)!=mask(state)) ConduitNetwork.blockChanged(level, pos);
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (mask(next)!=mask(state)) ConduitNetwork.blockChanged(level, pos);
        super.onRemove(state, level, pos, next, moving);
    }
    public static int mask(BlockState state) {
        if (!(state.getBlock() instanceof SteamPipeBlock pipe)) return 0;
        // Legacy bundle states keep their fluid lanes and ignore the retired cable bit.
        return pipe.bit==0 ? state.getValue(LINES) & PIPE_MASK : pipe.bit;
    }

    public static SteamPipeBlock single(int bit) {
        return switch(bit) {
            case STEAM -> SteamAge.PIPE.get();
            case WATER -> Utilities.WATER_PIPE.get();
            case CHEMICAL -> Utilities.CHEM_PIPE.get();
            default -> throw new IllegalArgumentException("Unknown line: "+bit);
        };
    }

    public static BlockState withLines(int bits,Function<Direction,BlockState> neighbors) {
        if (bits==0 || (bits & ~PIPE_MASK)!=0) throw new IllegalArgumentException("Invalid pipe lanes: "+bits);
        var state=Integer.bitCount(bits)==1 ? single(bits).defaultBlockState()
                : Utilities.BUNDLE.get().defaultBlockState().setValue(LINES,bits);
        for(var d:Direction.values()) state=state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d),
                (links(neighbors.apply(d),d)&bits)!=0);
        return state;
    }

    public static int links(BlockState state,Direction towardNeighbor) {
        if (state.getBlock() instanceof OverheadBlock b)
            return b.height == 1 && state.getValue(OverheadBlock.FACING) == towardNeighbor ? POWER : 0;
        if(ComplexAssembly.formed(state)){
            var face=towardNeighbor.getOpposite();
            return ComplexAssembly.intake(state,STEAM)==face?STEAM:ComplexAssembly.intake(state,WATER)==face?WATER:0;
        }
        if(mask(state)!=0) return mask(state);
        if(state.getBlock() instanceof ServiceBlock device)
            return state.getValue(ServiceBlock.FRONT)==towardNeighbor
                    ? serviceLines(device.power, device.reel, state.getValue(ServiceBlock.INTAKE)) : 0;
        if(MachineModuleBlock.recovery(state))
            return towardNeighbor==Direction.DOWN ? STEAM : towardNeighbor.getAxis().isHorizontal()?WATER:0;
        int lanes=0;
        if(MachineModuleBlock.powerFace(state)==towardNeighbor.getOpposite() || state.getBlock() instanceof SteamTurbineBlock || TurretDisplayBlock.powerInput(state)==towardNeighbor.getOpposite()) lanes|=POWER;
        if(state.getBlock() instanceof SteamMachineBlock machine
                && (machine.kind==SteamAge.Kind.BOILER || machine.kind==SteamAge.Kind.WASHER)) lanes|=WATER;
        return steam(state,towardNeighbor) ? lanes|STEAM : lanes;
    }

    public static boolean joinedPort(BlockState state, Direction towardTank) {
        return SteamAccumulatorBlock.isPort(state) && state.getValue(SteamAccumulatorBlock.JOINED)
                && SteamAccumulatorBlock.facing(state) == towardTank;
    }

    private static boolean steam(BlockState state, Direction towardNeighbor) {
        return TurretDisplayBlock.steamInput(state) == towardNeighbor.getOpposite()
                || state.getBlock() instanceof SteamPipeBlock || state.getBlock() instanceof SteamMachineBlock
                || state.getBlock() instanceof SteamTurbineBlock
                || OrdnanceSteamIntake.accepts(OrdnanceSteamIntake.mask(state), towardNeighbor.getOpposite())
                || SteamAccumulatorBlock.isPort(state)
                && SteamAccumulatorBlock.facing(state) == towardNeighbor
                || state.getBlock() instanceof CatapultBlock.Base
                && state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING) == towardNeighbor
                || state.getBlock() instanceof SteamThrusterBlock
                && SteamThrusterBlock.intake(state) == towardNeighbor.getOpposite();
    }
    @Override protected boolean canBeReplaced(BlockState state,BlockPlaceContext ctx) {
        return ctx.getItemInHand().getItem() instanceof net.minecraft.world.item.BlockItem item
                && item.getBlock() instanceof SteamPipeBlock other && other.bit!=0 && (other.bit&mask(state))==0;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withLines(bit|mask(context.getLevel().getBlockState(context.getClickedPos())),direction -> context.getLevel().getBlockState(context.getClickedPos().relative(direction)));
    }

    @Override public BlockState stateForNeighbors(Function<Direction, BlockState> neighbors) {
        return withLines(bit,neighbors);
    }

    @Override public boolean acceptsEndpoint(BlockState clicked, Direction face) {
        var target = clicked.getBlock();
        // Ordinary surfaces remain useful as route anchors. Equipment must expose a matching socket.
        if (target instanceof EntityBlock || target instanceof OrdnancePortBlock
                || target instanceof OrdnanceBlock.Part || target instanceof com.ruskserver.moveearth_addtional.flight.ThrusterBlock
                || target instanceof CokeOvenBlock || target instanceof UnitBlock || target instanceof TurretDisplayBlock
                || clicked.is(SteamAge.FRAME.get()) || clicked.is(SteamOrdnance.FRAME.get())
                || clicked.is(SteamOrdnance.END.get()) || OrdnanceSteamIntake.mask(clicked)!=0)
            return (links(clicked, face.getOpposite()) & bit) != 0;
        return true;
    }

    @Override public int appendRouteSignature(int seed, BlockState state) {
        seed = 31 * seed + mask(state);
        for (Direction direction : Direction.values()) {
            seed = 31 * seed + (connected(state, direction) ? 1 : 0);
        }
        return seed;
    }

    private static boolean connected(BlockState state, Direction direction) {
        return state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction));
    }

    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction), (links(neighbor, direction)&mask(state))!=0);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        double inset = state.hasProperty(LINES) ? 3 : PIPE_MIN;
        double max=16-inset;
        VoxelShape shape=Block.box(inset,inset,inset,max,max,max);
        for(var d:Direction.values()) if(connected(state,d)) {
            shape=Shapes.or(shape,Block.box(d==Direction.WEST?0:inset,d==Direction.DOWN?0:inset,
                    d==Direction.NORTH?0:inset,d==Direction.EAST?16:max,d==Direction.UP?16:max,d==Direction.SOUTH?16:max));
        }
        return shape;
    }
}
