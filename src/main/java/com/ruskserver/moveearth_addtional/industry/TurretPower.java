package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;

/** The lower rear casing is the only input. Neither power type crosses claim boundaries. */
public final class TurretPower {
    private final UtilitySupply power=new UtilitySupply();
    private ConduitNetwork.Route<SteamNetwork.Port> route;

    public int draw(ServerLevel world, BlockPos root, Direction rear, boolean steam, int demand) {
        BlockPos port = root.relative(rear);
        BlockPos supply = port.relative(rear);
        if (demand <= 0 || !world.hasChunkAt(port)) return 0;
        var network = ConduitNetwork.of(world);
        var owner = network.ownerAt(root);
        if (!owner.equals(network.ownerAt(port))) return 0;
        if (!steam) {
            for (var side : Direction.values()) {
                var contact = port.relative(side);
                if (!world.hasChunkAt(contact)) continue;
                var state = world.getBlockState(contact);
                if (state.is(Utilities.JACK.get()) && state.getValue(OverheadBlock.FACING)==side)
                    return power.energy(world,port,demand);
            }
        }
        if (!world.hasChunkAt(supply) || !owner.equals(network.ownerAt(supply))) return 0;
        if (steam) {
            route = SteamNetwork.findRoute(world, port, route);
            return SteamNetwork.drawSteam(world, route, demand);
        }
        var source = world.getCapability(Capabilities.EnergyStorage.BLOCK, supply, rear.getOpposite());
        return source == null || !source.canExtract() ? 0 : Math.clamp(source.extractEnergy(demand, false), 0, demand);
    }
}
