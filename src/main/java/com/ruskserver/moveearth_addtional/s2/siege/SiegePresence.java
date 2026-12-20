package com.ruskserver.moveearth_addtional.s2.siege;

import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;

import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import java.util.UUID;

/**
 * Whether a siege is being pressed on the ground right now.
 *
 * <p>A siege ended when nobody damaged the walls for half an hour, which read
 * as "the attack was abandoned" and was true until someone worked out that a
 * defence only has to make the approach take longer than that. Strip the land
 * inside your border down to bedrock and no attacker can bridge it -- Bastion
 * stops them placing a block -- so they descend, tunnel, and the siege expires
 * underneath them while they are still digging. Nothing was defended; the clock
 * simply ran out.
 *
 * <p>So the clock stops while an enemy is standing in your territory. A
 * besieging force in your land is a siege whether or not it is hitting the wall
 * this minute, and the answer to one is to go and remove it rather than to wait.
 *
 * <p>Presence means working, not standing. Digging, hitting something or being
 * hit all count; a player who has done none of them recently is not holding
 * anything open, whether they are hiding in a hole or asleep at the keyboard.
 *
 * <p>Budgeted on top of that, so even a genuine attack cannot keep a nation
 * under siege indefinitely. When the budget runs out the clock resumes and the
 * attack has to land a hit like any other.
 */
public final class SiegePresence {

    private SiegePresence() { }

    /** True when someone on the attacking side stands inside the defended territory. */
    public static boolean contested(MinecraftServer server, SiegeSavedData.SiegeRecord siege) {
        if (server == null || siege == null) {
            return false;
        }
        var territories = TerritorySavedData.get(server);
        TerritorySavedData.CoreRecord core = territories.coreById(siege.coreId()).orElse(null);
        if (core == null) {
            return false;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator() || !attacks(server, siege, player)) {
                continue;
            }
            if (!SiegeActivityTracker.activeRecently(player)) {
                // Standing is not besieging. Without this the whole hold could
                // be spent by one player who stopped playing, which locks the
                // defender's nation out of its own affairs for no reason.
                continue;
            }
            if (core.dimension().equals(player.level().dimension().location()) && (
                    territories.usesChunkClaims()
                            ? territories.coreControlsChunk(server, core,
                                    new ChunkPos(BlockPos.containing(VehicleSpace.worldPosition(player))))
                            : insideLegacySquare(core, player.chunkPosition()))) {
                return true;
            }
        }
        return false;
    }

    /** Whether this player is on the attacking side of this siege. */
    public static boolean attacks(MinecraftServer server, SiegeSavedData.SiegeRecord siege,
                                  ServerPlayer player) {
        if (siege.individualAttacker()) {
            return siege.attackerNation().equals(player.getUUID());
        }
        UUID nation = NationSavedData.get(server).nationIdFor(player.getUUID()).orElse(null);
        return nation != null && nation.equals(siege.attackerNation());
    }

    private static boolean insideLegacySquare(TerritorySavedData.CoreRecord core, ChunkPos chunk) {
        var centre = new ChunkPos(core.pos());
        return Math.abs(chunk.x - centre.x) <= core.radius() && Math.abs(chunk.z - centre.z) <= core.radius();
    }
}
