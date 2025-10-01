package com.magnetometer.clean;

public class MagneticReading {
    public long timestamp;
    public float magneticX;
    public float magneticY;
    public float magneticZ;
    public float totalField;
    public double latitude;
    public double longitude;
    public float deviation;

    public MagneticReading(long ts, float x, float y, float z,
                          double lat, double lon, float baseline) {
        this.timestamp = ts;
        this.magneticX = x;
        this.magneticY = y;
        this.magneticZ = z;
        this.totalField = (float) Math.sqrt(x*x + y*y + z*z);
        this.latitude = lat;
        this.longitude = lon;
        this.deviation = baseline > 0 ? totalField - baseline : 0;
    }
}
