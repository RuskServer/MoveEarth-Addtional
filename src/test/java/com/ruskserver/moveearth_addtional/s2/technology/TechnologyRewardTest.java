package com.ruskserver.moveearth_addtional.s2.technology;

import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TechnologyRewardTest {
    @Test void onlyThreeStarterOutputsHaveBonuses() {
        var bonuses = TechnologyCatalog.QUESTS.stream().filter(q -> q.firstReward()>0)
                .collect(Collectors.toMap(q -> q.criteria(), q -> q.item()+"*"+q.firstReward()));
        assertEquals(Map.of("a:wash_gravel","moveearth_addtional:tin_dust*2",
                "s:bronze_ingot","moveearth_addtional:bronze_ingot*4",
                "s:firebrick","moveearth_addtional:firebrick*4"), bonuses);
    }
}
