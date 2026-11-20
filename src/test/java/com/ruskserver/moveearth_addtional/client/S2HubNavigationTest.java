package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.s2.S2HubTab;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class S2HubNavigationTest {
    @Test
    void recoveryIsIndependentFromWarWithoutChangingItsNetworkTabOrPublicAccess() {
        var navigation = new S2HubNavigation(S2HubTab.OVERVIEW);
        navigation.selectSection(S2HubNavigation.Section.WAR);
        assertEquals(java.util.List.of(S2HubNavigation.Page.SIEGES, S2HubNavigation.Page.PRISONERS), navigation.pages());
        navigation.selectPage(S2HubNavigation.Page.PRISONERS);
        navigation.saveScrollOffset(46);
        navigation.selectSection(S2HubNavigation.Section.RECOVERY);
        assertEquals(java.util.List.of(S2HubNavigation.Page.RECOVERY), navigation.pages());
        assertEquals(S2HubNavigation.Page.RECOVERY, navigation.page());
        assertEquals(S2HubTab.SIEGE, navigation.networkTab());
        assertEquals(true, navigation.allowsUnaffiliatedView());
        assertEquals(0, navigation.scrollOffset());
        navigation.selectSection(S2HubNavigation.Section.WAR);
        assertEquals(S2HubNavigation.Page.PRISONERS, navigation.page());
        assertEquals(46, navigation.scrollOffset());
        assertEquals(true, navigation.allowsUnaffiliatedView());
        navigation.selectSection(S2HubNavigation.Section.HOME);
        assertEquals(false, navigation.allowsUnaffiliatedView());
    }

    @Test
    void preservesStableNetworkTabsBehindNewPages() {
        S2HubNavigation navigation = new S2HubNavigation(S2HubTab.OVERVIEW);
        navigation.selectSection(S2HubNavigation.Section.PEOPLE);
        navigation.selectPage(S2HubNavigation.Page.ROLES);
        assertEquals(S2HubTab.ROLES, navigation.networkTab());
        navigation.selectSection(S2HubNavigation.Section.WAR);
        navigation.selectPage(S2HubNavigation.Page.PRISONERS);
        assertEquals(S2HubTab.SIEGE, navigation.networkTab());
        navigation.selectSection(S2HubNavigation.Section.PEOPLE);
        navigation.selectSection(S2HubNavigation.Section.FINANCE);
        assertEquals(S2HubTab.OVERVIEW, navigation.networkTab());
    }

    @Test
    void remembersPageAndScrollPerSection() {
        S2HubNavigation navigation = new S2HubNavigation(S2HubTab.OVERVIEW);
        navigation.selectSection(S2HubNavigation.Section.PEOPLE);
        navigation.selectPage(S2HubNavigation.Page.MEMBERS);
        navigation.saveScrollOffset(84);
        navigation.selectSection(S2HubNavigation.Section.WAR);
        navigation.selectSection(S2HubNavigation.Section.PEOPLE);
        assertEquals(S2HubNavigation.Page.MEMBERS, navigation.page());
        assertEquals(84, navigation.scrollOffset());
    }
}
