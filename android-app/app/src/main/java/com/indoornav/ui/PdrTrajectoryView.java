package com.indoornav.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

final class PdrTrajectoryView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<PointF> points = new ArrayList<>();

    PdrTrajectoryView(Context context) {
        super(context);
        setContentDescription("Walking trajectory. Green marks the start and blue marks the current position.");
        reset();
    }

    void reset() {
        points.clear();
        points.add(new PointF());
        invalidate();
    }

    void addPoint(double x, double y) {
        PointF last = points.get(points.size() - 1);
        if (last.x == (float) x && last.y == (float) y) return;
        points.add(new PointF((float) x, (float) y));
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float minX = 0, maxX = 0, minY = 0, maxY = 0;
        for (PointF point : points) {
            minX = Math.min(minX, point.x);
            maxX = Math.max(maxX, point.x);
            minY = Math.min(minY, point.y);
            maxY = Math.max(maxY, point.y);
        }
        float density = getResources().getDisplayMetrics().density;
        float padding = 16 * density;
        float scale = Math.min(Math.max(1, getWidth() - 2 * padding) / Math.max(1, maxX - minX),
                Math.max(1, getHeight() - 2 * padding) / Math.max(1, maxY - minY));
        float originX = (getWidth() - (maxX + minX) * scale) / 2;
        float originY = (getHeight() + (maxY + minY) * scale) / 2;

        Path path = new Path();
        path.moveTo(originX, originY);
        for (PointF point : points) path.lineTo(originX + point.x * scale, originY - point.y * scale);
        paint.setColor(0xFF2563EB);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * density);
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF047857);
        canvas.drawCircle(originX, originY, 7 * density, paint);
        PointF last = points.get(points.size() - 1);
        paint.setColor(0xFF2563EB);
        canvas.drawCircle(originX + last.x * scale, originY - last.y * scale, 4 * density, paint);
    }
}
