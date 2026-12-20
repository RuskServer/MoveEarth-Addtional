package com.ruskserver.moveearth_addtional.region;

import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_RegionSnapshotPacket;
import com.ruskserver.moveearth_addtional.plant.PlantService;
import com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity;
import com.ruskserver.moveearth_addtional.terrain.SkyPlantSites;
import com.ruskserver.moveearth_addtional.terrain.SkyRegionAtlas;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.TreeMap;

/** Describes the region a player is standing in, and sends it to them. */
public final class RegionViewService {

    private RegionViewService() { }

    public static void send(ServerPlayer player) {
        send(player, build(player));
    }

    static void send(ServerPlayer player, RegionSnapshot snapshot) {
        if (!snapshot.provinces().isEmpty() && player.connection.hasChannel(S2C_RegionSnapshotPacket.SkyAtlas.TYPE)) {
            PacketDistributor.sendToPlayer(player, new S2C_RegionSnapshotPacket.SkyAtlas(snapshot));
        } else if (snapshot.plants() && player.connection.hasChannel(S2C_RegionSnapshotPacket.Sky.TYPE)) {
            PacketDistributor.sendToPlayer(player, new S2C_RegionSnapshotPacket.Sky(snapshot));
        } else if (player.connection.hasChannel(S2C_RegionSnapshotPacket.TYPE)) {
            PacketDistributor.sendToPlayer(player, new S2C_RegionSnapshotPacket(snapshot));
        }
    }

    public static RegionSnapshot build(ServerPlayer player) {
        return build(player.serverLevel(), player.getBlockX(), player.getBlockZ());
    }

    static int regionAt(ServerLevel level, int x, int z) {
        if (!Level.OVERWORLD.equals(level.dimension())) return 0;
        if (SkyIslandDensity.isSky(level)) return SkyRegionAtlas.regionAt(x, z);
        return 0;
    }

    public static RegionSnapshot build(ServerLevel level, int x, int z) {
        int region = regionAt(level, x, z);
        if (Level.OVERWORLD.equals(level.dimension()) && SkyIslandDensity.isSky(level)) return skyRegion(region);
        return RegionSnapshot.none();
    }

    private static RegionSnapshot skyRegion(int region) {
        var resources = PlantService.resourceItems();
        var counts = new TreeMap<String, int[]>();
        for (var pad : SkyPlantSites.ALL) {
            if (!resources.containsKey(pad.material())) continue;
            int province = SkyRegionAtlas.regionAtChunk(pad.x(), pad.z());
            if (province != 0) {
                counts.computeIfAbsent(pad.material(), ignored -> new int[SkyRegionAtlas.REGION_COUNT])[province - 1]++;
            }
        }
        var provinces = new ArrayList<RegionSnapshot.PlantProvince>();
        for (int index = 0; index < SkyRegionAtlas.REGION_COUNT; index++) {
            var supplies = new ArrayList<RegionSnapshot.PlantSupply>();
            for (var material : counts.entrySet()) {
                int[] sites = material.getValue();
                if (sites[index] > 0) {
                    supplies.add(new RegionSnapshot.PlantSupply(material.getKey(), sites[index],
                            Arrays.stream(sites).allMatch(count -> count > 0)));
                }
            }
            supplies.sort(Comparator.comparingInt(RegionSnapshot.PlantSupply::sites).reversed()
                    .thenComparing(RegionSnapshot.PlantSupply::material));
            provinces.add(new RegionSnapshot.PlantProvince(index + 1, supplies));
        }
        return RegionSnapshot.skyAtlas(region, provinces);
    }
}
