
package com.kyz.walldetector;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity implements SensorEventListener {

    private SensorManager sensorManager;
    private Sensor proximitySensor;
    private CameraManager cameraManager;
    private String cameraId;

    private ToneGenerator tone;
    private Handler handler = new Handler(Looper.getMainLooper());

    private TextView statusText;
    private TextView sensorText;
    private Button startButton;

    private boolean running = false;
    private boolean detected = false;
    private boolean flashOn = false;

    private final int CAMERA_REQUEST = 100;

    private final Runnable alertRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running || !detected) return;

            flashOn = !flashOn;
            setFlash(flashOn);

            if (tone != null) {
                tone.startTone(ToneGenerator.TONE_PROP_BEEP, 120);
            }

            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        proximitySensor = sensorManager.getDefaultSensor(
                Sensor.TYPE_PROXIMITY
        );

        cameraManager = (CameraManager) getSystemService(CAMERA_SERVICE);

        try {
            for (String id : cameraManager.getCameraIdList()) {
                if (cameraManager.getCameraCharacteristics(id)
                        .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE)
                        != null &&
                    Boolean.TRUE.equals(cameraManager.getCameraCharacteristics(id)
                        .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
                    cameraId = id;
                    break;
                }
            }
        } catch (Exception ignored) {}

        tone = new ToneGenerator(AudioManager.STREAM_ALARM, 80);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(30, 30, 30, 30);
        layout.setBackgroundColor(0xFF101820);

        TextView title = new TextView(this);
        title.setText("KYZ WALL DETECTOR");
        title.setTextColor(0xFF00E5FF);
        title.setTextSize(26);
        title.setGravity(Gravity.CENTER);
        layout.addView(title);

        sensorText = new TextView(this);
        sensorText.setText("Sensor: memeriksa...");
        sensorText.setTextColor(0xFFFFFFFF);
        sensorText.setTextSize(17);
        sensorText.setGravity(Gravity.CENTER);
        sensorText.setPadding(0, 35, 0, 20);
        layout.addView(sensorText);

        statusText = new TextView(this);
        statusText.setText("STATUS: MATI");
        statusText.setTextColor(0xFFFFFFFF);
        statusText.setTextSize(22);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(0, 20, 0, 35);
        layout.addView(statusText);

        startButton = new Button(this);
        startButton.setText("MULAI DETEKTOR");
        layout.addView(startButton);

        startButton.setOnClickListener(v -> {
            if (!running) {
                startDetector();
            } else {
                stopDetector();
            }
        });

        TextView note = new TextView(this);
        note.setText(
            "Detektor menggunakan sensor proximity.\n" +
            "Jarak deteksi sangat dekat dan tidak mengukur meter."
        );
        note.setTextColor(0xFFBBBBBB);
        note.setTextSize(13);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, 35, 0, 0);
        layout.addView(note);

        setContentView(layout);

        if (proximitySensor == null) {
            sensorText.setText("Sensor proximity tidak tersedia!");
            startButton.setEnabled(false);
        } else {
            sensorText.setText("Sensor: siap");
        }
    }

    private void startDetector() {
        if (proximitySensor == null) return;

        if (cameraId != null &&
            checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                new String[]{Manifest.permission.CAMERA},
                CAMERA_REQUEST
            );
            return;
        }

        running = true;
        detected = false;

        sensorManager.registerListener(
            this,
            proximitySensor,
            SensorManager.SENSOR_DELAY_NORMAL
        );

        startButton.setText("STOP DETEKTOR");
        statusText.setText("STATUS: AKTIF\nDekatkan benda ke sensor");
    }

    private void stopDetector() {
        running = false;
        detected = false;

        sensorManager.unregisterListener(this);
        handler.removeCallbacks(alertRunnable);
        setFlash(false);

        startButton.setText("MULAI DETEKTOR");
        statusText.setText("STATUS: MATI");
        sensorText.setText("Sensor: siap");
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!running) return;

        float distance = event.values[0];
        boolean near = distance < proximitySensor.getMaximumRange();

        sensorText.setText("Nilai sensor: " + distance);

        if (near && !detected) {
            detected = true;
            statusText.setText("AWAS! BENDA DEKAT");
            statusText.setTextColor(0xFFFF5252);
            handler.post(alertRunnable);

        } else if (!near && detected) {
            detected = false;
            handler.removeCallbacks(alertRunnable);
            setFlash(false);
            statusText.setText("AMAN: TIDAK TERDETEKSI");
            statusText.setTextColor(0xFFFFFFFF);

        } else if (!near) {
            statusText.setText("AREA SENSOR KOSONG");
        }
    }

    private void setFlash(boolean enabled) {
        if (cameraId == null) return;

        try {
            if (checkSelfPermission(Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                cameraManager.setTorchMode(cameraId, enabled);
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults) {
        super.onRequestPermissionsResult(
            requestCode, permissions, grantResults
        );

        if (requestCode == CAMERA_REQUEST &&
            grantResults.length > 0 &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startDetector();
        }
    }

    @Override
    protected void onDestroy() {
        stopDetector();

        if (tone != null) {
            tone.release();
            tone = null;
        }

        super.onDestroy();
    }
}
