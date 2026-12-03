package com.abraxel.cryptocurrency.portfolio;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Portföydeki bir coin: ayrı ayrı alımlar (adet, USD alış fiyatı, tarih). Ortalama maliyet ve K/Z yalnızca
 * alış fiyatı girilmiş alımlardan hesaplanır.
 */
public final class Holding {
    /** Tek alım. priceUsd 0 = fiyat bilinmiyor, time 0 = tarih bilinmiyor (v8.0 ve öncesinden taşınan kayıt). */
    public static final class Lot {
        public final double amount;
        public final double priceUsd;
        public final long time;

        public Lot(double amount, double priceUsd, long time) {
            this.amount = amount;
            this.priceUsd = priceUsd;
            this.time = time;
        }

        public boolean hasPrice() {
            return priceUsd > 0;
        }

        JSONObject toJson() throws JSONException {
            return new JSONObject().put("amount", amount).put("priceUsd", priceUsd).put("time", time);
        }

        static Lot fromJson(JSONObject o) throws JSONException {
            return new Lot(o.getDouble("amount"), o.optDouble("priceUsd", 0), o.optLong("time", 0));
        }
    }

    public final String symbol;
    /** Eklenme sırasıyla. */
    public final List<Lot> lots;
    public final double amount;
    private final double costAmount; // fiyatı bilinen alımların adedi
    private final double cost;       // fiyatı bilinen alımların toplam maliyeti (USD)

    public Holding(String symbol, List<Lot> lots) {
        this.symbol = symbol;
        this.lots = Collections.unmodifiableList(new ArrayList<>(lots));
        double amount = 0, costAmount = 0, cost = 0;
        for (Lot l : lots) {
            amount += l.amount;
            if (l.hasPrice()) {
                costAmount += l.amount;
                cost += l.amount * l.priceUsd;
            }
        }
        this.amount = amount;
        this.costAmount = costAmount;
        this.cost = cost;
    }

    /** Tek alımlı, tarihsiz pozisyon (eski kayıt biçimi). */
    public Holding(String symbol, double amount, double avgCostUsd) {
        this(symbol, Collections.singletonList(new Lot(amount, avgCostUsd, 0)));
    }

    public Holding plus(Lot lot) {
        List<Lot> next = new ArrayList<>(lots);
        next.add(lot);
        return new Holding(symbol, next);
    }

    /** lot null ise index'teki alım silinir. */
    public Holding replace(int index, Lot lot) {
        List<Lot> next = new ArrayList<>(lots);
        if (lot == null) next.remove(index);
        else next.set(index, lot);
        return new Holding(symbol, next);
    }

    public double value(double priceUsd) {
        return amount * priceUsd;
    }

    public boolean hasCost() {
        return cost > 0;
    }

    /** Tüm alımların fiyatı girilmiş. */
    public boolean fullyCosted() {
        return costAmount >= amount;
    }

    /** Ağırlıklı ortalama alış fiyatı (USD); fiyatı bilinen alım yoksa 0. */
    public double avgCostUsd() {
        return costAmount > 0 ? cost / costAmount : 0;
    }

    public double cost() {
        return cost;
    }

    /** Kâr/zarar (USD), yalnızca fiyatı bilinen alımlar. Hiçbiri yoksa 0. */
    public double profit(double priceUsd) {
        return hasCost() ? costAmount * priceUsd - cost : 0;
    }

    public double profitPercent(double priceUsd) {
        return hasCost() ? profit(priceUsd) / cost * 100 : 0;
    }

    /** İlk alımın tarihi; hiçbir alımın tarihi bilinmiyorsa 0. */
    public long firstTime() {
        long first = 0;
        for (Lot l : lots) if (l.time > 0 && (first == 0 || l.time < first)) first = l.time;
        return first;
    }

    public JSONObject toJson() throws JSONException {
        JSONArray array = new JSONArray();
        for (Lot l : lots) array.put(l.toJson());
        return new JSONObject().put("symbol", symbol).put("lots", array);
    }

    public static Holding fromJson(JSONObject o) throws JSONException {
        String symbol = o.getString("symbol");
        JSONArray array = o.optJSONArray("lots");
        if (array == null) { // v8.0 biçimi: tek adet + ortalama maliyet
            return new Holding(symbol, o.getDouble("amount"), o.optDouble("avgCostUsd", 0));
        }
        List<Lot> lots = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) lots.add(Lot.fromJson(array.getJSONObject(i)));
        return new Holding(symbol, lots);
    }
}
