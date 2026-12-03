package com.abraxel.cryptocurrency.portfolio;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;

/**
 * Portföyün günlük geçmişi (USD): o güne kadar alınmış coinlerin günlük kapanışla değeri ve yatırılan tutar.
 * Yalnızca tarihi girilmiş alımlar dahildir; tarihsiz alım için uydurma geçmiş üretilmez.
 */
public final class History {
    public static final long DAY = 86_400_000L;

    public static final class Point {
        /** UTC gün başı. */
        public final long day;
        public final double value;
        /** Fiyatı girilmiş alımların maliyeti. */
        public final double invested;

        Point(long day, double value, double invested) {
            this.day = day;
            this.value = value;
            this.invested = invested;
        }
    }

    private History() {
    }

    /** En eski tarihli alımın günü; tarihli alım yoksa 0. */
    public static long start(Collection<Holding> holdings) {
        long start = 0;
        for (Holding h : holdings) {
            long t = h.firstTime();
            if (t > 0 && (start == 0 || t < start)) start = t;
        }
        return start == 0 ? 0 : start - start % DAY;
    }

    /**
     * @param closes sembol → (UTC gün başı → günlük kapanış USD). O gün mumu yoksa önceki kapanış kullanılır;
     *               hiç önceki kapanış yoksa (henüz listelenmemiş) o alım o gün değere katılmaz.
     * @param today  bugünün herhangi bir anı (son nokta)
     */
    public static List<Point> of(Collection<Holding> holdings, Map<String, NavigableMap<Long, Double>> closes, long today) {
        List<Point> points = new ArrayList<>();
        long start = start(holdings);
        if (start == 0) return points;
        for (long day = start; day <= today; day += DAY) {
            double value = 0, invested = 0;
            for (Holding h : holdings) {
                NavigableMap<Long, Double> series = closes.get(h.symbol);
                Map.Entry<Long, Double> close = series == null ? null : series.floorEntry(day);
                for (Holding.Lot lot : h.lots) {
                    if (lot.time <= 0 || lot.time >= day + DAY) continue; // tarihsiz ya da henüz alınmamış
                    if (close != null) value += lot.amount * close.getValue();
                    if (lot.hasPrice()) invested += lot.amount * lot.priceUsd;
                }
            }
            points.add(new Point(day, value, invested));
        }
        return points;
    }
}
