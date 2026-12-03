package com.abraxel.cryptocurrency.chart;

import android.graphics.Canvas;

import com.github.mikephil.charting.charts.BarLineChartBase;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.renderer.XAxisRenderer;
import com.github.mikephil.charting.utils.MPPointF;
import com.github.mikephil.charting.utils.Utils;

/**
 * Kenardan taşacak tarih etiketi kaydırılmaz (avoidFirstLastClipping kaydırırken etiketi zıplatıyordu) ya da
 * yarım çizilmez: hiç çizilmez.
 */
public final class EdgeSafeXAxisRenderer extends XAxisRenderer {
    public EdgeSafeXAxisRenderer(BarLineChartBase<?> chart) {
        super(chart.getViewPortHandler(), chart.getXAxis(), chart.getTransformer(YAxis.AxisDependency.LEFT));
    }

    @Override
    protected void drawLabel(Canvas c, String label, float x, float y, MPPointF anchor, float angle) {
        float half = Utils.calcTextWidth(mAxisLabelPaint, label) / 2f;
        if (x - half < 0 || x + half > mViewPortHandler.getChartWidth()) return;
        super.drawLabel(c, label, x, y, anchor, angle);
    }
}
