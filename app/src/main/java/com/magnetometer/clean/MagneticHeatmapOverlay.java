package com.magnetometer.clean;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Point;

import org.osmdroid.views.MapView;
import org.osmdroid.views.Projection;
import org.osmdroid.views.overlay.Overlay;
import org.osmdroid.util.GeoPoint;

import java.util.List;

public class MagneticHeatmapOverlay extends Overlay {
    private List<MagneticReading> readings;
    private Paint paint;
    private float baselineMagnetic;

    public MagneticHeatmapOverlay(List<MagneticReading> readings, float baseline) {
        super();
        this.readings = readings;
        this.baselineMagnetic = baseline;
        this.paint = new Paint();
        this.paint.setStyle(Paint.Style.FILL);
    }

    public void updateBaseline(float baseline) {
        this.baselineMagnetic = baseline;
    }

    @Override
    public void draw(Canvas canvas, MapView mapView, boolean shadow) {
        if (shadow) {
            return;
        }

        Projection projection = mapView.getProjection();

        // Draw all recorded readings
        for (MagneticReading reading : readings) {
            if (reading.latitude == 0 && reading.longitude == 0) {
                continue; // Skip readings without GPS
            }

            GeoPoint geoPoint = new GeoPoint(reading.latitude, reading.longitude);
            Point screenPoint = projection.toPixels(geoPoint, null);

            // Calculate color based on deviation
            float deviation = Math.abs(reading.deviation);
            int color;
            int alpha = 150; // More opaque for better visibility

            if (deviation < 5) {
                // Green (normal)
                color = Color.argb(alpha, 0, 255, 0);
            } else if (deviation < 10) {
                // Yellow (medium anomaly)
                color = Color.argb(alpha, 255, 255, 0);
            } else {
                // Red (high anomaly)
                color = Color.argb(alpha, 255, 0, 0);
            }

            // Draw circle with gradient effect
            paint.setColor(color);
            paint.setAntiAlias(true);
            canvas.drawCircle(screenPoint.x, screenPoint.y, 20, paint);

            // Add outer glow for stronger anomalies
            if (deviation >= 5) {
                paint.setColor(Color.argb(80, Color.red(color), Color.green(color), Color.blue(color)));
                canvas.drawCircle(screenPoint.x, screenPoint.y, 35, paint);
            }
        }
    }
}
