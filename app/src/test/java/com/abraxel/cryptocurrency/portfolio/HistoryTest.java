package com.abraxel.cryptocurrency.portfolio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

public class HistoryTest {
    private static final long D = History.DAY;
    private static final long T0 = 20_000 * D; // bir UTC gün başı

    @Test
    public void lotsWithDifferentPrices_averageCostAndProfit() {
        // 3'ten 10, 4'ten 6, 3,5'ten 20 adet
        Holding h = new Holding("ADAUSDT", Arrays.asList(
                new Holding.Lot(10, 3, T0), new Holding.Lot(6, 4, T0 + D), new Holding.Lot(20, 3.5, T0 + 2 * D)));
        assertEquals(36, h.amount, 0);
        assertEquals(124, h.cost(), 1e-9);
        assertEquals(124 / 36.0, h.avgCostUsd(), 1e-9);
        assertEquals(36 * 5 - 124, h.profit(5), 1e-9);
        assertEquals(T0, h.firstTime());
    }

    @Test
    public void unpricedLot_excludedFromCostButCountsInValue() {
        Holding h = new Holding("ADAUSDT", Arrays.asList(new Holding.Lot(10, 3, T0), new Holding.Lot(5, 0, 0)));
        assertEquals(15, h.amount, 0);
        assertEquals(3, h.avgCostUsd(), 1e-9);
        assertEquals(10 * 4 - 30, h.profit(4), 1e-9);
        assertFalse(h.fullyCosted());
        assertEquals(75, h.value(5), 0);
    }

    @Test
    public void json_roundTripAndV8Migration() throws Exception {
        Holding h = new Holding("ADAUSDT", Arrays.asList(new Holding.Lot(10, 3, T0), new Holding.Lot(6, 4, T0 + D)));
        Holding back = Holding.fromJson(h.toJson());
        assertEquals(2, back.lots.size());
        assertEquals(T0 + D, back.lots.get(1).time);
        assertEquals(h.cost(), back.cost(), 0);

        Holding old = Holding.fromJson(new org.json.JSONObject("{\"symbol\":\"BTCUSDT\",\"amount\":0.5,\"avgCostUsd\":60000}"));
        assertEquals(1, old.lots.size());
        assertEquals(0.5, old.amount, 0);
        assertEquals(60_000, old.avgCostUsd(), 0);
        assertEquals(0, old.firstTime());
    }

    @Test
    public void history_valuesEachDayFromFirstDatedBuy() {
        Holding ada = new Holding("ADAUSDT", Arrays.asList(
                new Holding.Lot(10, 3, T0 + 1000), // gün içinde bir an da aynı güne sayılır
                new Holding.Lot(6, 4, T0 + 2 * D),
                new Holding.Lot(100, 1, 0)));      // tarihsiz: grafiğe girmez
        NavigableMap<Long, Double> closes = new TreeMap<>();
        closes.put(T0, 3.0);
        closes.put(T0 + D, 3.5);
        // T0+2D mumu yok → önceki kapanış
        Map<String, NavigableMap<Long, Double>> all = new HashMap<>();
        all.put("ADAUSDT", closes);

        List<History.Point> p = History.of(Collections.singletonList(ada), all, T0 + 2 * D + 5);
        assertEquals(3, p.size());
        assertEquals(T0, p.get(0).day);
        assertEquals(30, p.get(0).value, 1e-9);
        assertEquals(30, p.get(0).invested, 1e-9);
        assertEquals(35, p.get(1).value, 1e-9);
        assertEquals(16 * 3.5, p.get(2).value, 1e-9);
        assertEquals(54, p.get(2).invested, 1e-9);
    }

    @Test
    public void history_emptyWithoutDatedBuys() {
        assertTrue(History.of(Collections.singletonList(new Holding("BTCUSDT", 1, 100)), new HashMap<>(), T0).isEmpty());
    }
}
