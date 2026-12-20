package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import com.ruskserver.moveearth_addtional.flight.TurretDisplayBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.world.level.material.Fluids;
import static com.ruskserver.moveearth_addtional.industry.UtilityLines.*;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.*;

/** Receivers pull on demand. Only machine buffers hold resources. */
final class UtilitySupply {
    private enum Port { SOURCE, SINK }
    private static ConduitNetwork.Definition<Port> definition(int bit) {
        return new ConduitNetwork.Definition<>(128,state -> {
            if ((SteamPipeBlock.mask(state)&bit)!=0) return ConduitNetwork.Node.link();
            if (state.getBlock() instanceof ServiceBlock device && (serviceLines(device.power,device.reel,state.getValue(ServiceBlock.INTAKE)) & bit)!=0) {
                return ConduitNetwork.Node.terminal(device.reel || state.getValue(ServiceBlock.INTAKE) ? Port.SINK : Port.SOURCE,
                        state.getValue(ServiceBlock.FRONT).getOpposite());
            }
            if(bit==WATER){
                var inlet=ComplexAssembly.intake(state,WATER);
                if(inlet!=null)return ConduitNetwork.Node.terminal(Port.SINK,inlet);
            }
            if (bit==WATER && MachineModuleBlock.recovery(state))
                return ConduitNetwork.Node.terminal(Port.SINK,net.minecraft.core.Direction.NORTH,net.minecraft.core.Direction.SOUTH,
                        net.minecraft.core.Direction.EAST,net.minecraft.core.Direction.WEST);
            if (bit==POWER) {
                if (state.getBlock() instanceof OverheadBlock b && b.head(state))
                    return b.height == 1 ? ConduitNetwork.Node.mountedLink(state.getValue(OverheadBlock.FACING).getOpposite())
                            : ConduitNetwork.Node.link(new net.minecraft.core.Direction[0]);
                if (state.getBlock() instanceof SteamTurbineBlock) return ConduitNetwork.Node.terminal(Port.SOURCE);
                var face=MachineModuleBlock.powerFace(state);
                if(face==null) face=TurretDisplayBlock.powerInput(state);
                if(face!=null) return ConduitNetwork.Node.terminal(Port.SINK,face);
            }
            return ConduitNetwork.Node.none();
        }, bit == POWER ? OverheadNode::neighbors : null);
    }
    private static final ConduitNetwork.Definition<Port> ELECTRIC=definition(POWER), FRESH=definition(WATER), PROCESS=definition(CHEMICAL);
    private ConduitNetwork.Route<Port> electric,fresh,process;

    int energy(ServerLevel world,BlockPos pos,int demand) {
        electric=ConduitNetwork.of(world).findRoute(ELECTRIC,pos,electric);
        int total=0;
        for(var source:electric.terminals(Port.SOURCE)) {
            var be=world.getBlockEntity(source);
            IEnergyStorage storage=be instanceof SteamTurbineEntity turbine?turbine:be instanceof ServiceEntity port?port.battery:null;
            if(storage!=null) total+=storage.extractEnergy(demand-total,false);
            if(total==demand) break;
        }
        return total;
    }

    int water(ServerLevel world,BlockPos pos,int demand) {
        fresh=ConduitNetwork.of(world).findRoute(FRESH,pos,fresh);
        for(var source:fresh.terminals(Port.SOURCE))
            if(world.getBlockEntity(source) instanceof ServiceEntity port) {
                int n=port.tank.drain(new FluidStack(Fluids.WATER,demand),EXECUTE).getAmount();
                if(n>0) return n;
            }
        return 0;
    }

    void liquid(ServerLevel world,BlockPos pos,IFluidHandler tank) {
        var network=ConduitNetwork.of(world);
        fresh=network.findRoute(FRESH,pos,fresh);
        process=network.findRoute(PROCESS,pos,process);
        for(var route:java.util.List.of(fresh,process)) {
            for(var source:route.terminals(Port.SOURCE)) {
                if(!(world.getBlockEntity(source) instanceof ServiceEntity port)) continue;
                var fluid=port.tank.getFluid();
                if(!fluid.isEmpty() && accepts(route==fresh?WATER:CHEMICAL,fluid.is(Fluids.WATER))
                        && move(port.tank,tank)) return;
            }
        }
    }

    static boolean move(IFluidHandler from,IFluidHandler to) {
        var offered=from.drain(500,SIMULATE);
        if(offered.isEmpty()) return false;
        int accepted=to.fill(offered,SIMULATE);
        if(accepted==0) return false;
        to.fill(from.drain(accepted,EXECUTE),EXECUTE);
        return true;
    }
}
