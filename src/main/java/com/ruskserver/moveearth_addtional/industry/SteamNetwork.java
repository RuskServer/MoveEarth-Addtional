package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import com.ruskserver.moveearth_addtional.flight.TurretDisplayBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

final class SteamNetwork {
    enum Port { COMPLEX, RECOVERY, BOILER, ACCUMULATOR, THRUSTER, TURRET, ORDNANCE_INTAKE, SERVICE, REEL }

    private static final ConduitNetwork.Definition<Port> DEFINITION = new ConduitNetwork.Definition<>(128, state -> {
        if ((SteamPipeBlock.mask(state)&UtilityLines.STEAM)!=0) return ConduitNetwork.Node.link();
        var inlet=ComplexAssembly.intake(state,UtilityLines.STEAM);
        if(inlet!=null)return ConduitNetwork.Node.terminal(Port.COMPLEX,inlet);
        if(MachineModuleBlock.recovery(state)) return ConduitNetwork.Node.terminal(Port.RECOVERY,net.minecraft.core.Direction.UP);
        if(state.getBlock() instanceof ServiceBlock device &&
                (UtilityLines.serviceLines(device.power,device.reel,state.getValue(ServiceBlock.INTAKE)) & UtilityLines.STEAM)!=0)
            return ConduitNetwork.Node.terminal(device.reel?Port.REEL:Port.SERVICE,state.getValue(ServiceBlock.FRONT).getOpposite());
        if (state.is(SteamAge.MACHINES.get(SteamAge.Kind.BOILER).get())) {
            return ConduitNetwork.Node.terminal(Port.BOILER);
        }
        if (SteamAccumulatorBlock.isPort(state)) {
            return ConduitNetwork.Node.terminal(Port.ACCUMULATOR, SteamAccumulatorBlock.facing(state).getOpposite());
        }
        var rear = TurretDisplayBlock.steamInput(state);
        if (rear != null) return ConduitNetwork.Node.terminal(Port.TURRET, rear);
        int intake = OrdnanceSteamIntake.mask(state);
        if (intake != 0) return ConduitNetwork.Node.terminal(Port.ORDNANCE_INTAKE, OrdnanceSteamIntake.directions(intake));
        if (state.getBlock() instanceof CatapultBlock.Base)
            return ConduitNetwork.Node.terminal(Port.THRUSTER, state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING).getOpposite());
        if (state.getBlock() instanceof SteamThrusterBlock) {
            return ConduitNetwork.Node.terminal(Port.THRUSTER, SteamThrusterBlock.intake(state));
        }
        return ConduitNetwork.Node.none();
    });

    private SteamNetwork() {}

    static ConduitNetwork.Route<Port> findRoute(ServerLevel level, BlockPos pos, ConduitNetwork.Route<Port> cached) {
        return ConduitNetwork.of(level).findRoute(DEFINITION, pos, cached);
    }
    static int drawSteam(ServerLevel world, ConduitNetwork.Route<Port> route, int demand) {
        int received = reclaimed(world,route,demand);
        for (BlockPos pos : route.terminals(Port.BOILER)) {
            if (received == demand) break;
            if (world.getBlockEntity(pos) instanceof SteamMachineEntity boiler) {
                received += boiler.drawBoilerSteam(demand - received, 0);
            }
        }
        for (BlockPos port : route.terminals(Port.ACCUMULATOR)) {
            if (received == demand) break;
            received += SteamAccumulatorEntity.supplyFromPort(world, port, demand - received);
        }
        return received+serviceSteam(world,route,demand-received);
    }
    static int reclaimed(ServerLevel world,ConduitNetwork.Route<Port> route,int demand) {
        int total=0;
        for(var pos:route.terminals(Port.RECOVERY)) {
            if(total>=demand) break;
            if(world.getBlockEntity(pos) instanceof MachineModuleBlock.Mount mount && MachineModuleBlock.recovery(mount.getBlockState()))
                total+=mount.exchanger().draw(demand-total);
        }
        return total;
    }
    static int serviceSteam(ServerLevel world,ConduitNetwork.Route<Port> route,int demand) {
        int received=0;
        for(var pos:route.terminals(Port.SERVICE)) {
            if(received>=demand) break;
            if(world.getBlockEntity(pos) instanceof ServiceEntity device) received+=device.drainSteam(demand-received);
        }
        return received;
    }
}
