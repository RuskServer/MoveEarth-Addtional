package com.ruskserver.moveearth_addtional.network.common.registration;

import com.ruskserver.moveearth_addtional.network.c2s.siege.C2S_PrisonerActionPacket;
import com.ruskserver.moveearth_addtional.network.c2s.siege.C2S_DispatchActionPacket;
import com.ruskserver.moveearth_addtional.network.c2s.siege.C2S_RequestPrisonerScreenPacket;
import com.ruskserver.moveearth_addtional.network.c2s.siege.C2S_RequestDispatchPacket;
import com.ruskserver.moveearth_addtional.network.c2s.siege.C2S_SiegeActionPacket;
import com.ruskserver.moveearth_addtional.network.c2s.siege.C2S_WarConsentPacket;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_PrisonerActionResultPacket;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_PrisonerSnapshotPacket;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_DispatchActionResultPacket;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_DispatchSnapshotPacket;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_WarConsentPromptPacket;
import com.ruskserver.moveearth_addtional.network.common.C2SPacketGate;
import com.ruskserver.moveearth_addtional.s2.siege.IslandWarPackets;
import com.ruskserver.moveearth_addtional.s2.siege.BattleHud;
import net.neoforged.neoforge.network.registration.HandlerThread;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Registers siege payloads without changing their wire identifiers or codecs. */
public final class SiegePayloads {
    private SiegePayloads() {}

    public static void register(PayloadRegistrar registrar) {
        var islandWar = registrar.optional().versioned("island-war-v1");
        islandWar.executesOn(HandlerThread.NETWORK).playToServer(IslandWarPackets.Request.TYPE,
                IslandWarPackets.Request.CODEC, C2SPacketGate.sensitive(IslandWarPackets.Request::handle));
        islandWar.playToClient(IslandWarPackets.View.TYPE, IslandWarPackets.View.CODEC, IslandWarPackets.View::handle);
        islandWar.playToClient(IslandWarPackets.Flags.TYPE, IslandWarPackets.Flags.CODEC, IslandWarPackets.Flags::handle);
        islandWar.playToClient(BattleHud.TYPE, BattleHud.CODEC, BattleHud::handle);
        var sessionConsent = registrar.optional().versioned("3.8-session-siege-v1");
        sessionConsent.playToClient(
                com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_SessionWarConsentPromptPacket.TYPE,
                com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_SessionWarConsentPromptPacket.STREAM_CODEC,
                com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_SessionWarConsentPromptPacket::handle);
        // C2S handlers run on the network thread only for the rate-limit check; see C2SPacketGate.
        PayloadRegistrar c2s = registrar.executesOn(HandlerThread.NETWORK);
        c2s.playToServer(C2S_SiegeActionPacket.TYPE, C2S_SiegeActionPacket.STREAM_CODEC, C2SPacketGate.action(C2S_SiegeActionPacket::handle));
        c2s.playToServer(C2S_RequestPrisonerScreenPacket.TYPE, C2S_RequestPrisonerScreenPacket.STREAM_CODEC, C2SPacketGate.request(C2S_RequestPrisonerScreenPacket::handle));
        c2s.playToServer(C2S_PrisonerActionPacket.TYPE, C2S_PrisonerActionPacket.STREAM_CODEC, C2SPacketGate.action(C2S_PrisonerActionPacket::handle));
        registrar.playToClient(S2C_PrisonerSnapshotPacket.TYPE, S2C_PrisonerSnapshotPacket.STREAM_CODEC, S2C_PrisonerSnapshotPacket::handle);
        registrar.playToClient(S2C_PrisonerActionResultPacket.TYPE, S2C_PrisonerActionResultPacket.STREAM_CODEC, S2C_PrisonerActionResultPacket::handle);
        c2s.playToServer(C2S_RequestDispatchPacket.TYPE, C2S_RequestDispatchPacket.STREAM_CODEC, C2SPacketGate.request(C2S_RequestDispatchPacket::handle));
        c2s.playToServer(C2S_DispatchActionPacket.TYPE, C2S_DispatchActionPacket.STREAM_CODEC, C2SPacketGate.heavy(C2S_DispatchActionPacket::handle));
        registrar.playToClient(S2C_DispatchSnapshotPacket.TYPE, S2C_DispatchSnapshotPacket.STREAM_CODEC, S2C_DispatchSnapshotPacket::handle);
        registrar.playToClient(S2C_DispatchActionResultPacket.TYPE, S2C_DispatchActionResultPacket.STREAM_CODEC, S2C_DispatchActionResultPacket::handle);
        // Confirming opens war on a nation: the tight budget of server-wide actions; the server also requires a recent prompt.
        c2s.playToServer(C2S_WarConsentPacket.TYPE, C2S_WarConsentPacket.STREAM_CODEC, C2SPacketGate.sensitive(C2S_WarConsentPacket::handle));
        registrar.playToClient(S2C_WarConsentPromptPacket.TYPE, S2C_WarConsentPromptPacket.STREAM_CODEC, S2C_WarConsentPromptPacket::handle);
    }
}
