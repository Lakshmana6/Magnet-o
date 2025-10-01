# Magnetometer Clean

A minimalist, focused magnetometer app for electromagnetic field research and anomaly detection.

## Features

### Live Tab
- Real-time compass rose with rotating visual indicator
- Magnetic field strength (total magnitude in µT)
- Automatic baseline calculation (first 100 readings)
- Color-coded deviation display:
  - Green: Normal (< 5 µT deviation)
  - Yellow: Medium anomaly (5-10 µT deviation)
  - Red: High anomaly (> 10 µT deviation)
- X, Y, Z components display
- GPS coordinates with reading counter
- Recording toggle button
- CSV export functionality

### Map Tab
- OSMDroid open-source map integration
- Blue dot current location marker (always visible)
- Magnetic heatmap overlay (when recording):
  - Color-coded circles based on field deviation
  - Alpha blending for overlapping readings
  - Gradient glow effect for anomalies
- Center GPS button with smooth animation
- Multi-touch zoom and pan controls

### Charts Tab
Three visualization modes with 10Hz real-time updates:

1. **Time Series** - X, Y, Z components over time (last 100 readings)
   - Red: X-axis | Green: Y-axis | Blue: Z-axis

2. **Anomalies** - Total field vs baseline comparison
   - Purple: Total field | White dashed: Baseline reference

3. **Statistics** - Total field with data points
   - Cyan line with circle markers

### History Tab
- Matrix-style scrolling display (green on black)
- Monospace font for clean data presentation
- Real-time updates (last 600 readings at 10Hz)
- Timestamp, XYZ components, total field, GPS coordinates

## Technical Details

### Architecture
- Single Activity design with tab navigation
- Clean separation of concerns:
  - `MagneticReading.java` - Data model
  - `MagneticHeatmapOverlay.java` - Map visualization
  - `CurrentLocationOverlay.java` - Location marker
  - `MainActivity.java` - Main logic (~660 lines)

### Sensors Used
- `TYPE_MAGNETIC_FIELD` - Primary magnetometer sensor
- `TYPE_ACCELEROMETER` - For compass orientation calculation
- `LocationManager` - GPS tagging when recording

### Dependencies
```gradle
implementation 'androidx.appcompat:appcompat:1.6.1'
implementation 'com.google.android.material:material:1.9.0'
implementation 'org.osmdroid:osmdroid-android:6.1.18'
implementation 'com.github.PhilJay:MPAndroidChart:v3.1.0'
```

### Data Processing
- **Smoothing**: 5-sample moving average
- **Update rates**:
  - Sensor sampling: 60Hz (SENSOR_DELAY_UI)
  - UI updates: 10Hz (throttled)
  - Chart refresh: 10Hz when visible
- **Baseline**: Automatic calculation from first 100 readings

## Installation

### Prerequisites
- Android SDK Platform 34
- Build Tools 34.0.0
- Java 8+

### Build Commands
```bash
# Build APK
./gradlew assembleDebug

# Install to device
adb install -r app/build/outputs/apk/debug/app-debug.apk

# Launch app
adb shell am start -n com.magnetometer.clean/.MainActivity
```

## CSV Export Format

```csv
Timestamp,X_uT,Y_uT,Z_uT,Total_uT,Baseline_uT,Deviation_uT,Latitude,Longitude
2025-10-01 12:34:56.123,12.3,-8.7,45.1,48.3,45.2,+3.1,32.666900,-16.924100
```

Exported files saved to: `Downloads/magnetic_data_<timestamp>.csv`

## Design Philosophy

Minimal, focused, no bloat:
- ~1040 total lines of code (vs 2000+ in previous version)
- Clean black background with high-contrast UI
- Monospace fonts for technical data
- Real-time updates without lag
- Efficient memory usage (buffer limits)

## Code Statistics

| Component | Lines |
|-----------|-------|
| MainActivity.java | 660 |
| MagneticHeatmapOverlay.java | 78 |
| CurrentLocationOverlay.java | 62 |
| MagneticReading.java | 25 |
| activity_main.xml | 260 |
| Other resources | 30 |
| **Total** | **~1040** |

## Permissions Required

```xml
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" />
```

## Usage

1. Launch app - Magnetometer readings start immediately
2. Wait for baseline - "Establishing baseline..." disappears after 100 readings
3. Enable location - Grant GPS permissions for location tagging
4. Start recording - Press record button (turns red)
5. Collect data - Walk around, watch heatmap build on map
6. Export data - Press "Export CSV" to save readings

## Use Cases

- EM field anomaly detection
- Magnetic interference mapping
- Compass calibration
- Scientific research
- Educational demonstrations

## Contributing

This is a clean, focused implementation. PRs welcome for:
- Bug fixes
- Performance improvements
- Additional visualization modes
- Better heatmap algorithms

Not welcome:
- Feature bloat
- UI complexity
- Unnecessary dependencies

## License

MIT License - Use freely, modify as needed

## Credits

Built with:
- [OSMDroid](https://github.com/osmdroid/osmdroid) - Open-source maps
- [MPAndroidChart](https://github.com/PhilJay/MPAndroidChart) - Charting library
- Claude Code - AI pair programming assistant

---

**Clean code. Clean UI. Clean data.**
