package com.ruskserver.moveearth_addtional.client.governance;

import com.ruskserver.moveearth_addtional.s2.governance.GovernancePackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public final class GovernanceClient {
    private GovernanceClient() { }
    private static int serial;
    static int nextSerial(){return ++serial;}
    public interface View { GovernanceScreen governance(); }
    public static void open(Screen parent){
        if(parent instanceof com.ruskserver.moveearth_addtional.client.S2HubScreen hub)hub.openGovernance();
        else Minecraft.getInstance().setScreen(new GovernanceScreen(parent));
    }
    public static void accept(GovernancePackets.Snapshot packet){
        if(Minecraft.getInstance().screen instanceof View view)view.governance().accept(packet);
    }
}
