package com.magnetometer.clean;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Point;

import org.osmdroid.views.MapView;
import org.osmdroid.views.Projection;
import org.osmdroid.views.overlay.Overlay;
import org.osmdroid.util.GeoPoint;

public class CurrentLocationOverlay extends Overlay {
    private double latitude;
    private double longitude;
    private Paint paint;
    private Paint strokePaint;
    private boolean hasLocation = false;

    public CurrentLocationOverlay() {
        super();
        this.paint = new Paint();
        this.paint.setStyle(Paint.Style.FILL);
        this.paint.setColor(Color.BLUE);
        this.paint.setAntiAlias(true);

        this.strokePaint = new Paint();
        this.strokePaint.setStyle(Paint.Style.STROKE);
        this.strokePaint.setColor(Color.WHITE);
        this.strokePaint.setStrokeWidth(3);
        this.strokePaint.setAntiAlias(true);
    }

    public void updateLocation(double lat, double lon) {
        this.latitude = lat;
        this.longitude = lon;
        this.hasLocation = true;
    }

    @Override
    public void draw(Canvas canvas, MapView mapView, boolean shadow) {
        if (shadow || !hasLocation) {
            return;
        }

        Projection projection = mapView.getProjection();
        GeoPoint location = new GeoPoint(latitude, longitude);
        Point screenPoint = projection.toPixels(location, null);

        // Draw outer circle (white stroke)
        canvas.drawCircle(screenPoint.x, screenPoint.y, 15, strokePaint);

        // Draw inner circle (blue fill)
        canvas.drawCircle(screenPoint.x, screenPoint.y, 12, paint);

        // Draw center dot
        paint.setColor(Color.WHITE);
        canvas.drawCircle(screenPoint.x, screenPoint.y, 4, paint);
        paint.setColor(Color.BLUE); // Reset
    }
}
