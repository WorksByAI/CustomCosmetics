package com.customcosmetics.features.hud;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class MiningProfitTest {
    @Test void signedMiningSackHoverKeepsDifferentItemsAndIgnoresOtherSacks() {
        String added = "§aAdded items:\n+2,500 Mithril (Mining Sack)\n+3 Flawed Jade Gemstone (Gemstone Sack)\n+2 Carrot (Agronomy Sack)";
        String removed = "Removed items:\n-160 Mithril (Mining Sack)";
        assertEquals(Map.of("MITHRIL_ORE",2340L,"FLAWED_JADE_GEM",3L),MiningProfitData.changes(List.of(added,added,removed)));
    }
    @Test void compactionReplacesObservedIngredientsAndIgnoresOldStock() {
        var counted=new HashMap<String,Double>();
        MiningProfitData.credit(counted,Map.of("MITHRIL_ORE",160L));
        MiningProfitData.credit(counted,Map.of("MITHRIL_ORE",-160L,"ENCHANTED_MITHRIL",1L));
        assertEquals(Map.of("ENCHANTED_MITHRIL",1d),counted);
        MiningProfitData.credit(counted,Map.of("MITHRIL_ORE",-160L,"ENCHANTED_MITHRIL",1L));
        assertEquals(1d,counted.get("ENCHANTED_MITHRIL"));
        MiningProfitData.credit(counted,Map.of("ENCHANTED_MITHRIL",3L));
        assertEquals(4d,counted.get("ENCHANTED_MITHRIL"));
    }
    @Test void instantSellUsesTheBidAndLeavesMissingPricesUnset() {
        var prices=MiningMarket.parse("""
            {"success":true,"lastUpdated":42,"products":{"MITHRIL_ORE":{
            "sell_summary":[{"pricePerUnit":9}],"buy_summary":[{"pricePerUnit":11}]}}}
            """);
        assertEquals(42,prices.updatedAt());
        assertEquals(Map.of("MITHRIL_ORE",9d),prices.prices());
    }

    @Test void referenceGemstoneTierConvertsAtRecipeRatioWithoutChangingDrops() {
        var market = MiningMarket.parse("""
            {"success":true,"lastUpdated":42,"products":{
            "ROUGH_JADE_GEM":{"sell_summary":[{"pricePerUnit":19}]},
            "FLAWLESS_JADE_GEM":{"sell_summary":[{"pricePerUnit":4096000}]}}}
            """).prices();
        var rough = MiningProfitData.item("ROUGH_JADE_GEM");
        assertEquals(19,MiningProfit.price(rough,market,"DEFAULT"));
        assertEquals(8,MiningProfit.price(rough,market,"FLAWLESS"));
        assertEquals(640,MiningProfit.price(MiningProfitData.item("FLAWED_JADE_GEM"),market,"FLAWLESS"));
        assertEquals(4,MiningProfit.price(rough,Map.of(),"FLAWLESS"));
    }
}
