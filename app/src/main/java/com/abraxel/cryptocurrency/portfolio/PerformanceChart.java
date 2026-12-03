package com.abraxel.cryptocurrency.portfolio;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.abraxel.cryptocurrency.R;
import com.abraxel.cryptocurrency.chart.EdgeSafeXAxisRenderer;
import com.abraxel.cryptocurrency.data.Money;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.github.mikephil.charting.highlight.Highlight;
import com.github.mikephil.charting.listener.OnChartValueSelectedListener;

import java.util.ArrayList;
import java.util.List;

/**
 * Portföy performansı: günlük değer (dolgulu çizgi) ve yatırılan tutar (kesikli çizgi). Seçilen günün ayrıntısı
 * grafiğin üstündeki metinde gösterilir (kart grafikten taşmaz). Tutarlar bugünkü kurla çevrilir.
 */
final class PerformanceChart {
    private final LineChart chart;
    private final TextView selected;
    private final LineDataSet value = new LineDataSet(new ArrayList<>(), "value");
    private final LineDataSet invested = new LineDataSet(new ArrayList<>(), "invested");
    private List<History.Point> points = new ArrayList<>();
    private Money money;

    PerformanceChart(LineChart chart, TextView selected) {
        this.chart = chart;
        this.selected = selected;
        Context context = chart.getContext();
        int text = ContextCompat.getColor(context, R.color.chart_text);
        int grid = ContextCompat.getColor(context, R.color.chart_grid);
        int brand = ContextCompat.getColor(context, R.color.brand);

        chart.getDescription().setEnabled(false);
        chart.getLegend().setEnabled(false);
        chart.setNoDataTextColor(text);
        chart.setDragEnabled(false);
        chart.setScaleEnabled(false);
        chart.setDoubleTapToZoomEnabled(false);
        chart.setHighlightPerDragEnabled(true);
        chart.setMinOffset(0f);
        chart.setExtraBottomOffset(4f);
        chart.setExtraTopOffset(8f); // en üst fiyat etiketi kesilmesin
        chart.getAxisLeft().setEnabled(false);
        chart.setXAxisRenderer(new EdgeSafeXAxisRenderer(chart));

        XAxis x = chart.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setDrawGridLines(false);
        x.setDrawAxisLine(false);
        x.setTextColor(text);
        x.setGranularity(1f);
        x.setLabelCount(3);
        x.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float v) {
                int i = Math.round(v);
                return i >= 0 && i < points.size() ? HoldingDialog.date(context, points.get(i).day) : "";
            }
        });

        YAxis y = chart.getAxisRight();
        y.setTextColor(text);
        y.setGridColor(grid);
        y.setDrawAxisLine(false);
        y.setLabelCount(4);
        y.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float v) {
                return money == null ? "" : money.compact(v / money.rate);
            }
        });

        value.setAxisDependency(YAxis.AxisDependency.RIGHT);
        value.setColor(brand);
        value.setLineWidth(2f);
        value.setDrawCircles(false);
        value.setDrawValues(false);
        value.setDrawFilled(true);
        value.setFillDrawable(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{ColorUtils.setAlphaComponent(brand, 0x55), ColorUtils.setAlphaComponent(brand, 0)}));
        value.setHighLightColor(text);
        value.setDrawHorizontalHighlightIndicator(false);

        invested.setAxisDependency(YAxis.AxisDependency.RIGHT);
        invested.setColor(text);
        invested.setLineWidth(1.2f);
        invested.enableDashedLine(8f, 6f, 0f);
        invested.setDrawCircles(false);
        invested.setDrawValues(false);
        invested.setHighlightEnabled(false);

        chart.setOnChartValueSelectedListener(new OnChartValueSelectedListener() {
            @Override
            public void onValueSelected(Entry e, Highlight h) {
                bindSelected(Math.round(e.getX()));
            }

            @Override
            public void onNothingSelected() {
                bindSelected(points.size() - 1);
            }
        });
    }

    void showMessage(String message) {
        points = new ArrayList<>();
        selected.setText("");
        chart.clear();
        chart.setNoDataText(message);
        chart.invalidate();
    }

    void setPoints(List<History.Point> points, Money money) {
        this.points = points;
        this.money = money;
        List<Entry> values = new ArrayList<>(points.size());
        List<Entry> costs = new ArrayList<>(points.size());
        boolean anyCost = false;
        for (int i = 0; i < points.size(); i++) {
            History.Point p = points.get(i);
            values.add(new Entry(i, (float) money.convert(p.value)));
            costs.add(new Entry(i, (float) money.convert(p.invested)));
            if (p.invested > 0) anyCost = true;
        }
        value.setValues(values);
        invested.setValues(costs);
        LineData data = anyCost ? new LineData(invested, value) : new LineData(value);
        chart.highlightValue(null);
        chart.setData(data);
        chart.invalidate();
        bindSelected(points.size() - 1);
    }

    private void bindSelected(int i) {
        if (i < 0 || i >= points.size() || money == null) {
            selected.setText("");
            return;
        }
        Context context = chart.getContext();
        History.Point p = points.get(i);
        // Satır ortasında bölünmesin: tarih, değer/yatırılan, K/Z ayrı satırlarda
        String text = HoldingDialog.date(context, p.day) + "\n"
                + context.getString(R.string.perf_value, money.price(p.value));
        if (p.invested > 0) {
            text += " · " + context.getString(R.string.perf_invested, money.price(p.invested))
                    + "\n" + context.getString(R.string.perf_pl, money.signed(money.convert(p.value - p.invested)));
        }
        selected.setText(text);
    }
}
