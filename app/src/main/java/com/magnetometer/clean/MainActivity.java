package com.magnetometer.clean;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.view.View;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Overlay;

import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity implements SensorEventListener, LocationListener {

    // UI Components
    private View liveLayout, mapLayout, chartsLayout, historyLayout;
    private TextView compassRose, headingText, totalFieldText, baselineText, deviationText;
    private TextView xyzText, gpsText, readingsCountText, historyText;
    private Button recordBtn, resetBaselineBtn, exportBtn, centerMapBtn;
    private Button chartModeTimeSeries, chartModeAnomalies, chartModeStats;
    private LineChart lineChart;
    private MapView mapView;
    private MagneticHeatmapOverlay heatmapOverlay;
    private CurrentLocationOverlay locationOverlay;
    private ScrollView historyScroll;
    private BottomNavigationView bottomNav;

    // Sensors
    private SensorManager sensorManager;
    private Sensor magnetometer, accelerometer;
    private LocationManager locationManager;

    // Data
    private float[] magneticField = new float[3];
    private float[] accelerometerData = new float[3];
    private List<MagneticReading> allReadings = new ArrayList<>(); // All readings for charts
    private List<MagneticReading> recordings = new ArrayList<>(); // Only recorded readings for export
    private List<String> historyLines = new ArrayList<>();
    private List<float[]> smoothingBuffer = new ArrayList<>();
    private static final int SMOOTHING_WINDOW = 5;

    // State
    private boolean isRecording = false;
    private float baselineMagnetic = 0;
    private int readingsCount = 0;
    private int baselineReadingsCount = 0;
    private float azimuth = 0;
    private double currentLatitude = 0;
    private double currentLongitude = 0;
    private boolean hasGPS = false;

    // Update throttling
    private Handler uiHandler = new Handler();
    private long lastUpdateTime = 0;
    private static final long UI_UPDATE_INTERVAL = 100; // 10Hz
    private long lastChartUpdateTime = 0;
    private static final long CHART_UPDATE_INTERVAL = 100; // Update charts every 100ms (10Hz)

    // Chart mode
    private int currentChartMode = 0; // 0=TimeSeries, 1=Anomalies, 2=Stats
    private boolean isChartsTabVisible = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Request permissions
        requestPermissions();

        // Initialize UI
        initializeUI();

        // Initialize sensors
        initializeSensors();

        // Initialize map
        initializeMap();

        // Initialize charts
        initializeCharts();

        // Set up button listeners
        setupButtonListeners();
    }

    private void requestPermissions() {
        String[] permissions = {
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        };

        List<String> needed = new ArrayList<>();
        for (String perm : permissions) {
            if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
                needed.add(perm);
            }
        }

        if (!needed.isEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toArray(new String[0]), 1);
        }
    }

    private void initializeUI() {
        // Layouts
        liveLayout = findViewById(R.id.liveLayout);
        mapLayout = findViewById(R.id.mapLayout);
        chartsLayout = findViewById(R.id.chartsLayout);
        historyLayout = findViewById(R.id.historyLayout);
        historyScroll = (ScrollView) historyLayout;

        // Live tab views
        compassRose = findViewById(R.id.compassRose);
        headingText = findViewById(R.id.headingText);
        totalFieldText = findViewById(R.id.totalFieldText);
        baselineText = findViewById(R.id.baselineText);
        deviationText = findViewById(R.id.deviationText);
        xyzText = findViewById(R.id.xyzText);
        gpsText = findViewById(R.id.gpsText);
        readingsCountText = findViewById(R.id.readingsCountText);

        // Buttons
        recordBtn = findViewById(R.id.recordBtn);
        resetBaselineBtn = findViewById(R.id.resetBaselineBtn);
        exportBtn = findViewById(R.id.exportBtn);
        centerMapBtn = findViewById(R.id.centerMapBtn);

        // Charts buttons
        chartModeTimeSeries = findViewById(R.id.chartModeTimeSeries);
        chartModeAnomalies = findViewById(R.id.chartModeAnomalies);
        chartModeStats = findViewById(R.id.chartModeStats);

        // Chart
        lineChart = findViewById(R.id.lineChart);

        // History
        historyText = findViewById(R.id.historyText);

        // Map
        mapView = findViewById(R.id.mapView);

        // Bottom navigation
        bottomNav = findViewById(R.id.bottomNav);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_live) showLiveTab();
            else if (id == R.id.nav_map) showMapTab();
            else if (id == R.id.nav_charts) showChartsTab();
            else if (id == R.id.nav_history) showHistoryTab();
            return true;
        });
    }

    private void initializeSensors() {
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);

        if (magnetometer == null) {
            Toast.makeText(this, "No magnetometer found!", Toast.LENGTH_LONG).show();
        }
    }

    private void initializeMap() {
        Configuration.getInstance().setUserAgentValue(getPackageName());
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.setBuiltInZoomControls(true);
        mapView.getController().setZoom(15.0);

        // Set default location (Madeira coordinates as fallback)
        GeoPoint defaultLocation = new GeoPoint(32.6669, -16.9241);
        mapView.getController().setCenter(defaultLocation);

        // Add current location overlay (blue dot)
        locationOverlay = new CurrentLocationOverlay();
        mapView.getOverlays().add(locationOverlay);

        // Add heatmap overlay (recorded data)
        heatmapOverlay = new MagneticHeatmapOverlay(recordings, baselineMagnetic);
        mapView.getOverlays().add(heatmapOverlay);

        // Start location updates
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 1, this);
            Location lastKnown = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (lastKnown != null) {
                currentLatitude = lastKnown.getLatitude();
                currentLongitude = lastKnown.getLongitude();
                hasGPS = true;
                mapView.getController().setCenter(new GeoPoint(currentLatitude, currentLongitude));
            } else {
                // Try network location as backup
                lastKnown = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
                if (lastKnown != null) {
                    currentLatitude = lastKnown.getLatitude();
                    currentLongitude = lastKnown.getLongitude();
                    hasGPS = true;
                    mapView.getController().setCenter(new GeoPoint(currentLatitude, currentLongitude));
                }
            }
        }
    }

    private void initializeCharts() {
        lineChart.getDescription().setEnabled(false);
        lineChart.setTouchEnabled(true);
        lineChart.setDragEnabled(true);
        lineChart.setScaleEnabled(true);
        lineChart.setBackgroundColor(Color.BLACK);

        XAxis xAxis = lineChart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setTextColor(Color.WHITE);

        YAxis leftAxis = lineChart.getAxisLeft();
        leftAxis.setTextColor(Color.WHITE);

        lineChart.getAxisRight().setEnabled(false);
    }

    private void setupButtonListeners() {
        recordBtn.setOnClickListener(v -> toggleRecording());
        resetBaselineBtn.setOnClickListener(v -> resetBaseline());
        exportBtn.setOnClickListener(v -> exportToCSV());
        centerMapBtn.setOnClickListener(v -> centerMap());

        chartModeTimeSeries.setOnClickListener(v -> setChartMode(0));
        chartModeAnomalies.setOnClickListener(v -> setChartMode(1));
        chartModeStats.setOnClickListener(v -> setChartMode(2));
    }

    private void toggleRecording() {
        isRecording = !isRecording;
        if (isRecording) {
            recordBtn.setText("⚫ Recording");
            recordBtn.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.red));
        } else {
            recordBtn.setText("⚪ Record");
            recordBtn.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.gray));
        }
    }

    private void resetBaseline() {
        baselineMagnetic = 0;
        baselineReadingsCount = 0;
        readingsCount = 0;
        Toast.makeText(this, "Baseline reset", Toast.LENGTH_SHORT).show();
    }

    private void centerMap() {
        if (hasGPS) {
            mapView.getController().animateTo(new GeoPoint(currentLatitude, currentLongitude));
        }
    }

    private void setChartMode(int mode) {
        currentChartMode = mode;

        // Update button colors
        chartModeTimeSeries.setBackgroundTintList(ContextCompat.getColorStateList(this,
            mode == 0 ? R.color.blue : R.color.dark_gray));
        chartModeAnomalies.setBackgroundTintList(ContextCompat.getColorStateList(this,
            mode == 1 ? R.color.blue : R.color.dark_gray));
        chartModeStats.setBackgroundTintList(ContextCompat.getColorStateList(this,
            mode == 2 ? R.color.blue : R.color.dark_gray));

        updateChart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        sensorManager.registerListener(this, magnetometer, SensorManager.SENSOR_DELAY_UI);
        sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
        mapView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensorManager.unregisterListener(this);
        mapView.onPause();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
            magneticField = event.values.clone();
            addToSmoothingBuffer(magneticField);

            // Throttle UI updates
            long currentTime = System.currentTimeMillis();
            if (currentTime - lastUpdateTime >= UI_UPDATE_INTERVAL) {
                lastUpdateTime = currentTime;
                processData();
            }
        } else if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            accelerometerData = event.values.clone();
            calculateCompass();
        }
    }

    private void addToSmoothingBuffer(float[] values) {
        smoothingBuffer.add(new float[]{values[0], values[1], values[2]});
        if (smoothingBuffer.size() > SMOOTHING_WINDOW) {
            smoothingBuffer.remove(0);
        }
    }

    private float[] getSmoothedValues() {
        float[] sum = new float[3];
        for (float[] values : smoothingBuffer) {
            sum[0] += values[0];
            sum[1] += values[1];
            sum[2] += values[2];
        }
        int size = smoothingBuffer.size();
        return new float[]{sum[0]/size, sum[1]/size, sum[2]/size};
    }

    private void calculateCompass() {
        float[] rotationMatrix = new float[9];
        float[] orientationAngles = new float[3];

        if (SensorManager.getRotationMatrix(rotationMatrix, null, accelerometerData, magneticField)) {
            SensorManager.getOrientation(rotationMatrix, orientationAngles);
            azimuth = (float) Math.toDegrees(orientationAngles[0]);
            azimuth = (azimuth + 360) % 360;
        }
    }

    private String getCompassDirection(float degrees) {
        String[] dirs = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        int index = (int) ((degrees + 22.5) / 45) % 8;
        return dirs[index];
    }

    private void processData() {
        float[] smoothed = getSmoothedValues();
        float x = smoothed[0];
        float y = smoothed[1];
        float z = smoothed[2];
        float total = (float) Math.sqrt(x*x + y*y + z*z);

        readingsCount++;

        // Establish baseline
        if (baselineReadingsCount < 100) {
            baselineMagnetic = ((baselineMagnetic * baselineReadingsCount) + total) / (baselineReadingsCount + 1);
            baselineReadingsCount++;
        }

        float deviation = baselineMagnetic > 0 ? total - baselineMagnetic : 0;

        // Create reading for all tabs
        MagneticReading reading = new MagneticReading(
            System.currentTimeMillis(), x, y, z,
            currentLatitude, currentLongitude, baselineMagnetic
        );

        // Always add to allReadings for charts
        allReadings.add(reading);
        if (allReadings.size() > 1000) {
            allReadings.remove(0); // Keep last 1000
        }

        // Always add to history for display
        addHistoryLine(reading);

        // Store recording if active (for export and map)
        if (isRecording) {
            recordings.add(reading);
            // Update map overlay
            mapView.invalidate();
        }

        // Update charts if visible
        long currentTime = System.currentTimeMillis();
        if (isChartsTabVisible && currentTime - lastChartUpdateTime >= CHART_UPDATE_INTERVAL) {
            lastChartUpdateTime = currentTime;
            uiHandler.post(() -> updateChart());
        }

        // Update UI
        uiHandler.post(() -> updateLiveUI(x, y, z, total, deviation));
    }

    private void updateLiveUI(float x, float y, float z, float total, float deviation) {
        // Compass
        compassRose.setRotation(-azimuth);
        headingText.setText(String.format(Locale.getDefault(), "Heading: %.0f° %s", azimuth, getCompassDirection(azimuth)));

        // Total field
        totalFieldText.setText(String.format(Locale.getDefault(), "Total: %.1f µT", total));

        // Baseline
        if (baselineReadingsCount < 100) {
            baselineText.setText(String.format(Locale.getDefault(), "Establishing baseline... (%d/100)", baselineReadingsCount));
        } else {
            baselineText.setText(String.format(Locale.getDefault(), "Baseline: %.1f µT", baselineMagnetic));
        }

        // Deviation with color
        deviationText.setText(String.format(Locale.getDefault(), "Deviation: %+.1f µT", deviation));
        float absDeviation = Math.abs(deviation);
        if (absDeviation < 5) {
            deviationText.setTextColor(ContextCompat.getColor(this, R.color.green));
        } else if (absDeviation < 10) {
            deviationText.setTextColor(ContextCompat.getColor(this, R.color.yellow));
        } else {
            deviationText.setTextColor(ContextCompat.getColor(this, R.color.red));
        }

        // XYZ
        xyzText.setText(String.format(Locale.getDefault(), "X: %.1f  Y: %.1f  Z: %.1f", x, y, z));

        // GPS
        if (hasGPS) {
            gpsText.setText(String.format(Locale.getDefault(), "GPS: %.6f, %.6f", currentLatitude, currentLongitude));
        } else {
            gpsText.setText("GPS: ---, ---");
        }

        // Readings count
        readingsCountText.setText(String.format(Locale.getDefault(), "Readings: %d", readingsCount));
    }

    private void addHistoryLine(MagneticReading reading) {
        SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault());
        String line = String.format(Locale.getDefault(),
            "%s | X: %.1f Y: %.1f Z: %.1f | T: %.1f | %.3f,%.3f",
            timeFormat.format(new Date(reading.timestamp)),
            reading.magneticX, reading.magneticY, reading.magneticZ,
            reading.totalField, reading.latitude, reading.longitude);

        historyLines.add(0, line);

        // Keep last 600 entries
        if (historyLines.size() > 600) {
            historyLines.remove(historyLines.size() - 1);
        }

        // Update history display
        StringBuilder sb = new StringBuilder();
        for (String l : historyLines) {
            sb.append(l).append("\n");
        }
        historyText.setText(sb.toString());
    }

    private void updateChart() {
        if (allReadings.isEmpty()) return;

        List<Entry> entries1 = new ArrayList<>();
        List<Entry> entries2 = new ArrayList<>();
        List<Entry> entries3 = new ArrayList<>();

        int start = Math.max(0, allReadings.size() - 100);

        for (int i = start; i < allReadings.size(); i++) {
            MagneticReading r = allReadings.get(i);
            float index = i - start;

            if (currentChartMode == 0) { // Time Series
                entries1.add(new Entry(index, r.magneticX));
                entries2.add(new Entry(index, r.magneticY));
                entries3.add(new Entry(index, r.magneticZ));
            } else if (currentChartMode == 1) { // Anomalies
                entries1.add(new Entry(index, r.totalField));
                entries2.add(new Entry(index, baselineMagnetic));
            } else { // Statistics
                entries1.add(new Entry(index, r.totalField));
            }
        }

        LineData lineData = new LineData();

        if (currentChartMode == 0) {
            LineDataSet set1 = new LineDataSet(entries1, "X");
            set1.setColor(Color.RED);
            set1.setDrawCircles(false);
            set1.setLineWidth(2f);

            LineDataSet set2 = new LineDataSet(entries2, "Y");
            set2.setColor(Color.GREEN);
            set2.setDrawCircles(false);
            set2.setLineWidth(2f);

            LineDataSet set3 = new LineDataSet(entries3, "Z");
            set3.setColor(Color.BLUE);
            set3.setDrawCircles(false);
            set3.setLineWidth(2f);

            lineData.addDataSet(set1);
            lineData.addDataSet(set2);
            lineData.addDataSet(set3);
        } else if (currentChartMode == 1) {
            LineDataSet set1 = new LineDataSet(entries1, "Total");
            set1.setColor(ContextCompat.getColor(this, R.color.purple));
            set1.setDrawCircles(false);
            set1.setLineWidth(2f);

            LineDataSet set2 = new LineDataSet(entries2, "Baseline");
            set2.setColor(Color.WHITE);
            set2.setDrawCircles(false);
            set2.setLineWidth(2f);
            set2.enableDashedLine(10f, 5f, 0f);

            lineData.addDataSet(set1);
            lineData.addDataSet(set2);
        } else {
            LineDataSet set1 = new LineDataSet(entries1, "Total");
            set1.setColor(ContextCompat.getColor(this, R.color.cyan));
            set1.setDrawCircles(true);
            set1.setCircleColor(ContextCompat.getColor(this, R.color.cyan));
            set1.setCircleRadius(3f);
            set1.setLineWidth(2f);

            lineData.addDataSet(set1);
        }

        lineChart.setData(lineData);
        lineChart.invalidate();
    }

    private void exportToCSV() {
        if (recordings.isEmpty()) {
            Toast.makeText(this, "No data to export", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            File csvFile = new File(downloadsDir, "magnetic_data_" + System.currentTimeMillis() + ".csv");

            FileWriter writer = new FileWriter(csvFile);
            writer.write("Timestamp,X_uT,Y_uT,Z_uT,Total_uT,Baseline_uT,Deviation_uT,Latitude,Longitude\n");

            SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault());

            for (MagneticReading reading : recordings) {
                String timestamp = dateFormat.format(new Date(reading.timestamp));
                writer.write(String.format(Locale.getDefault(),
                    "%s,%.3f,%.3f,%.3f,%.3f,%.3f,%+.3f,%.6f,%.6f\n",
                    timestamp, reading.magneticX, reading.magneticY,
                    reading.magneticZ, reading.totalField,
                    baselineMagnetic, reading.deviation,
                    reading.latitude, reading.longitude));
            }

            writer.close();
            Toast.makeText(this, "Exported: " + csvFile.getName(), Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // Tab switching
    private void showLiveTab() {
        isChartsTabVisible = false;
        liveLayout.setVisibility(View.VISIBLE);
        mapLayout.setVisibility(View.GONE);
        chartsLayout.setVisibility(View.GONE);
        historyLayout.setVisibility(View.GONE);
    }

    private void showMapTab() {
        isChartsTabVisible = false;
        liveLayout.setVisibility(View.GONE);
        mapLayout.setVisibility(View.VISIBLE);
        chartsLayout.setVisibility(View.GONE);
        historyLayout.setVisibility(View.GONE);
        mapView.invalidate(); // Refresh map
    }

    private void showChartsTab() {
        isChartsTabVisible = true;
        liveLayout.setVisibility(View.GONE);
        mapLayout.setVisibility(View.GONE);
        chartsLayout.setVisibility(View.VISIBLE);
        historyLayout.setVisibility(View.GONE);
        updateChart();
    }

    private void showHistoryTab() {
        isChartsTabVisible = false;
        liveLayout.setVisibility(View.GONE);
        mapLayout.setVisibility(View.GONE);
        chartsLayout.setVisibility(View.GONE);
        historyLayout.setVisibility(View.VISIBLE);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override
    public void onLocationChanged(@NonNull Location location) {
        currentLatitude = location.getLatitude();
        currentLongitude = location.getLongitude();
        hasGPS = true;

        // Update location overlay on map
        if (locationOverlay != null) {
            locationOverlay.updateLocation(currentLatitude, currentLongitude);
            mapView.invalidate();
        }
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {}

    @Override
    public void onProviderEnabled(@NonNull String provider) {}

    @Override
    public void onProviderDisabled(@NonNull String provider) {}
}
