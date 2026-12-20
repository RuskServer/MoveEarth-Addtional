package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleNamePackets;

import com.ruskserver.moveearth_addtional.client.pvp.PvpClientState;
import com.ruskserver.moveearth_addtional.client.pvp.PvpDeployScreen;
import com.ruskserver.moveearth_addtional.client.pvp.PvpHardpointClientState;
import com.ruskserver.moveearth_addtional.client.pvp.PvpLoadoutEditorScreen;
import com.ruskserver.moveearth_addtional.client.pvp.PvpMapVoteScreen;
import com.ruskserver.moveearth_addtional.client.pvp.PvpScreen;
import com.ruskserver.moveearth_addtional.client.pvp.PvpTacticalClient;
import com.ruskserver.moveearth_addtional.client.pvp.PvpTaskScreen;
import com.ruskserver.moveearth_addtional.network.s2c.market.S2C_BalanceSnapshotPacket;
import com.ruskserver.moveearth_addtional.network.s2c.market.S2C_MarketSnapshotPacket;
import com.ruskserver.moveearth_addtional.network.s2c.nation.S2C_NationApplicationsPacket;
import com.ruskserver.moveearth_addtional.network.s2c.nation.S2C_NationTreasuryPacket;
import com.ruskserver.moveearth_addtional.network.s2c.nation.S2C_OnboardingPacket;
import com.ruskserver.moveearth_addtional.network.s2c.nation.S2C_OpenNationNotificationsPacket;
import com.ruskserver.moveearth_addtional.network.s2c.nation.S2C_S2HubSnapshotPacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_AnnouncementPacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_JobsLeaderboardPacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_DetectorStatePacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_OpenJobsScreenPacket;
import com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_OpenLoadoutEditorPacket;
import com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_OpenPvpScreenPacket;
import com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_OpenPvpTasksPacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_OpenTerritoryCoreScreenPacket;
import com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_PvpEntryStatePacket;
import com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_PvpHudPacket;
import com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_PvpKillcamPacket;
import com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_PvpResultPacket;
import com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_PvpTeamPacket;
import com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_PvpZonePacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_ReinforcementDeltaPacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_ReinforcementSnapshotPacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_S2ActionResultPacket;
import com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_StartMapVotePacket;
import com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_SyncLoadoutsPacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_SyncOxygenPacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_TerritoryClosurePacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_TerritoryCoreHealthPacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_TerritoryMapPacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_TerritoryPreviewPacket;
import com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_UpdateMapVotePacket;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_PrisonerActionResultPacket;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_PrisonerSnapshotPacket;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_DispatchActionResultPacket;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_DispatchSnapshotPacket;
import com.ruskserver.moveearth_addtional.network.s2c.vehicle.S2C_OpenVehicleCoreScreenPacket;
import com.ruskserver.moveearth_addtional.network.s2c.vehicle.S2C_WeldingTargetPacket;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ClientPacketHandler {

    public static void handleBalance(S2C_BalanceSnapshotPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof BalanceScreen screen) screen.update(packet);
        else if (packet.openScreen()) minecraft.setScreen(new BalanceScreen(packet));
    }

    public static void handleMarket(S2C_MarketSnapshotPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof MarketScreen screen) screen.update(packet);
        else minecraft.setScreen(new MarketScreen(packet));
    }

    public static void handleTerritoryPreview(S2C_TerritoryPreviewPacket packet) {
        TerritoryPreviewClientState.update(packet);
        if (Minecraft.getInstance().screen instanceof TerritoryCoreWizardScreen screen) {
            screen.update(packet);
        }
    }

    public static void handleTerritoryMap(S2C_TerritoryMapPacket packet) {
        TerritoryMapClientState.update(packet);
    }

    public static void handleTerritoryClosure(S2C_TerritoryClosurePacket packet) {
        TerritoryPreviewClientState.updateClosure(packet);
        if (Minecraft.getInstance().screen instanceof TerritoryCoreWizardScreen screen) {
            screen.handleClosure(packet);
        } else if (Minecraft.getInstance().screen instanceof TerritoryCorePanel panel) {
            panel.handleClosure(packet);
        }
    }

    public static void handleOpenTerritoryCore(S2C_OpenTerritoryCoreScreenPacket packet) {
        Minecraft.getInstance().setScreen(packet.chunks() >= 0 ? new TerritoryCorePanel(packet) : new TerritoryCoreWizardScreen(
                packet.pos(), packet.radius(), packet.coreState(), packet.health(), packet.maximumHealth(),
                packet.reservationMinutes()));
    }

    public static void handleWeldingTarget(S2C_WeldingTargetPacket packet) {
        WeldingTargetClientState.update(packet);
    }

    public static void handleTerritoryCoreHealth(S2C_TerritoryCoreHealthPacket packet) {
        if (Minecraft.getInstance().screen instanceof TerritoryCoreWizardScreen screen) {
            screen.updateHealth(packet);
        } else if (Minecraft.getInstance().screen instanceof TerritoryCorePanel panel) {
            panel.updateHealth(packet);
        }
    }

    public static void handleOpenVehicleCore(S2C_OpenVehicleCoreScreenPacket packet) {
        Minecraft.getInstance().setScreen(new VehicleCoreScreen(packet));
    }

    public static void handleNamedVehicleCore(VehicleNamePackets.Open packet) {
        Minecraft.getInstance().setScreen(new VehicleCoreScreen(packet.status(), packet.vehicle(),
                packet.name(), packet.editable()));
    }

    public static void handleVehicleRenamed(VehicleNamePackets.Renamed packet) {
        if (Minecraft.getInstance().screen instanceof VehicleCoreScreen screen) {
            screen.updateName(packet.vehicle(), packet.name());
        }
    }

    public static void handlePrisonerSnapshot(S2C_PrisonerSnapshotPacket packet) {
        PrisonerClientState.update(packet);
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof PrisonerScreen screen) {
            if (packet.openScreen()) screen.update(packet); else screen.updateState(packet);
        }
        else if (packet.openScreen()) minecraft.setScreen(new PrisonerScreen(packet));
    }

    public static void handlePrisonerActionResult(S2C_PrisonerActionResultPacket packet) {
        if (Minecraft.getInstance().screen instanceof PrisonerScreen screen) screen.handleResult(packet);
    }

    public static void handleDispatch(S2C_DispatchSnapshotPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof DispatchScreen screen) screen.update(packet);
        else if (packet.openScreen()) minecraft.setScreen(new DispatchScreen(packet));
    }

    public static void handleDispatchResult(S2C_DispatchActionResultPacket packet) {
        if (Minecraft.getInstance().screen instanceof DispatchScreen screen) screen.handleResult(packet);
    }

    public static void handleReinforcementSnapshot(S2C_ReinforcementSnapshotPacket packet) {
        ReinforcementClientState.update(packet);
    }

    public static void handleReinforcementDelta(S2C_ReinforcementDeltaPacket packet) {
        ReinforcementClientState.update(packet);
    }

    public static void handleS2HubSnapshot(S2C_S2HubSnapshotPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof S2HubScreen screen) screen.update(packet);
        else if (minecraft.screen instanceof TechnologyScreen screen) screen.updateNation(packet);
        // A background refresh sent by the hub must not reopen it after the player has moved on.
        else if (!S2HubScreen.consumeBackgroundRefresh()) minecraft.setScreen(new S2HubScreen(packet));
    }

    public static void handleNationTreasury(S2C_NationTreasuryPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof NationTreasuryScreen screen) screen.update(packet);
        else minecraft.setScreen(new NationTreasuryScreen(packet));
    }

    public static void handleOpenNationNotifications(S2C_OpenNationNotificationsPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof NationNotificationsScreen screen) screen.update(packet);
        else minecraft.setScreen(new NationNotificationsScreen(packet));
    }

    public static void handleOnboarding(S2C_OnboardingPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof NationOnboardingScreen screen) screen.update(packet);
        else minecraft.setScreen(new NationOnboardingScreen(packet));
    }

    public static void handleCloseOnboarding() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof NationOnboardingScreen) minecraft.setScreen(null);
    }

    public static void handleNationApplications(S2C_NationApplicationsPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof NationApplicationsScreen screen) screen.update(packet);
        else minecraft.setScreen(new NationApplicationsScreen(packet));
    }

    public static void handleS2ActionResult(S2C_S2ActionResultPacket packet) {
        if (Minecraft.getInstance().screen instanceof S2HubScreen screen) {
            screen.handleResult(packet);
        } else if (Minecraft.getInstance().screen instanceof NationCreateScreen screen) {
            screen.handleResult(packet);
        } else if (Minecraft.getInstance().screen instanceof NationInviteScreen screen) {
            screen.handleResult(packet);
        } else if (Minecraft.getInstance().screen instanceof NationRoleEditorScreen screen) {
            screen.handleResult(packet);
        } else if (Minecraft.getInstance().screen instanceof NationRoleAssignScreen screen) {
            screen.handleResult(packet);
        } else if (Minecraft.getInstance().screen instanceof TerritoryCoreWizardScreen screen) {
            screen.handleResult(packet);
        } else if (Minecraft.getInstance().screen instanceof PeaceProposalScreen screen) {
            screen.handleResult(packet);
        } else if (Minecraft.getInstance().screen instanceof NationSettingsScreen screen) {
            screen.handleResult(packet);
        } else if (Minecraft.getInstance().screen instanceof NationSuccessionScreen screen) {
            screen.handleResult(packet);
        } else if (Minecraft.getInstance().screen instanceof NationNotificationsScreen screen) {
            screen.handleResult(packet);
        } else if (Minecraft.getInstance().player != null) {
            Component body = Component.translatable(packet.messageKey());
            Minecraft.getInstance().player.displayClientMessage(
                    packet.success() ? MoveEarthMessage.success(body) : MoveEarthMessage.error(body), false);
        }
    }

    public static void handleOpenJobs(S2C_OpenJobsScreenPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof JobsScreen screen) screen.update(packet);
        else minecraft.setScreen(new JobsScreen(packet));
    }

    public static void handleJobsLeaderboard(S2C_JobsLeaderboardPacket packet) {
        if (Minecraft.getInstance().screen instanceof JobsScreen screen) {
            screen.updateLeaderboard(packet);
        }
    }

    public static void handleOpenPvp(S2C_OpenPvpScreenPacket packet) {
        Minecraft.getInstance().setScreen(new PvpScreen(packet.joined(), packet.active(), packet.hosting(),
                packet.matchRunning(), packet.entryCount(), packet.points(), packet.tasks(), packet.selectedLoadoutId()));
    }

    public static void handlePvpEntryState(S2C_PvpEntryStatePacket packet) {
        PvpClientState.setHosting(packet.hosting());
        if (Minecraft.getInstance().screen instanceof PvpScreen screen) {
            screen.updateEntryState(packet.joined(), packet.active(), packet.hosting(),
                    packet.matchRunning(), packet.entryCount());
        }
    }

    public static void handlePvpHud(S2C_PvpHudPacket packet) {
        PvpClientState.updateHud(packet);
    }

    public static void handlePvpZone(S2C_PvpZonePacket packet) {
        PvpHardpointClientState.update(packet);
    }

    public static void handleLiveStreamers(
            com.ruskserver.moveearth_addtional.network.s2c.other.S2C_LiveStreamersPacket packet) {
        LiveNameTagClient.update(packet);
    }

    public static void handleWarehouseZones(
            com.ruskserver.moveearth_addtional.network.s2c.other.S2C_WarehouseZonesPacket packet) {
        WarehouseZoneRenderer.update(packet);
        WarehouseMapClientState.update(packet);
    }

    public static void handleNationProfile(com.ruskserver.moveearth_addtional.network.s2c.nation.S2C_NationProfilePacket packet) {
        if (Minecraft.getInstance().screen instanceof S2HubScreen screen) screen.acceptNationProfile(packet);
    }

    public static void handlePvpTeam(S2C_PvpTeamPacket packet) {
        PvpClientState.updateAllies(packet.allies());
    }

    public static void handlePvpDeploy(com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_PvpDeployPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!packet.open()) {
            if (minecraft.screen instanceof PvpDeployScreen) minecraft.setScreen(null);
            return;
        }
        if (minecraft.screen instanceof PvpDeployScreen deploy) deploy.update(packet);
        else minecraft.setScreen(new PvpDeployScreen(packet));
    }

    public static void handlePvpAllyPositions(com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_PvpAllyPositionsPacket packet) {
        PvpTacticalClient.updateAllies(packet.allies());
    }

    public static void handlePvpTacticalMap(com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_PvpTacticalMapPacket packet) {
        PvpTacticalClient.accept(packet);
    }

    public static void handlePvpKillcam(S2C_PvpKillcamPacket packet) {
        PvpClientState.startKillcam(packet);
    }

    public static void handlePvpResult(S2C_PvpResultPacket packet) {
        PvpClientState.showResult(packet);
    }

    public static void handleOpenPvpTasks(S2C_OpenPvpTasksPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof PvpTaskScreen screen) screen.update(packet);
        else minecraft.setScreen(new PvpTaskScreen(packet));
    }

    public static void handleAnnouncement(S2C_AnnouncementPacket packet) {
        AnnouncementOverlay.showAnnouncement(packet.message());
    }

    public static void handleDetectorState(S2C_DetectorStatePacket packet) {
        Screen screen = Minecraft.getInstance().screen;
        if (packet.open()) {
            Minecraft.getInstance().setScreen(new PlayerDetectorScreen(packet));
        } else if (screen instanceof PlayerDetectorScreen detectorScreen) {
            detectorScreen.update(packet);
        }
    }

    public static void handleOxygenSync(S2C_SyncOxygenPacket packet) {
        OxygenClientState.update(packet);
    }

    public static void handleSyncLoadouts(S2C_SyncLoadoutsPacket packet) {
        PvpClientState.updateLoadouts(packet.loadouts());
        Screen screen = Minecraft.getInstance().screen;
        if (screen instanceof PvpLoadoutEditorScreen editorScreen) {
            editorScreen.updateLoadouts(packet.loadouts());
        } else if (screen instanceof PvpScreen pvpScreen) {
            pvpScreen.updateLoadouts(packet.loadouts());
        }
    }

    public static void handleOpenLoadoutEditor(S2C_OpenLoadoutEditorPacket packet) {
        PvpClientState.updateLoadouts(packet.loadouts());
        Minecraft.getInstance().setScreen(new PvpLoadoutEditorScreen(packet.loadouts()));
    }

    public static void handleStartMapVote(S2C_StartMapVotePacket packet) {
        Minecraft.getInstance().setScreen(new PvpMapVoteScreen(packet.candidates(), packet.durationSeconds()));
    }

    public static void handleUpdateMapVote(S2C_UpdateMapVotePacket packet) {
        if (Minecraft.getInstance().screen instanceof PvpMapVoteScreen voteScreen) {
            voteScreen.updateVotes(packet.votes(), packet.secondsRemaining());
        }
    }

    public static void handleRegionSnapshot(
            com.ruskserver.moveearth_addtional.region.RegionSnapshot snapshot) {
        // The hub can request this snapshot or receive it when the player changes regions.
        if (Minecraft.getInstance().screen instanceof S2HubScreen screen) {
            screen.updateRegions(snapshot);
        }
    }

}
