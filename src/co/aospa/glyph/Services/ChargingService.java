/*
 * Copyright (C) 2015 The CyanogenMod Project
 *               2017-2018 The LineageOS Project
 *               2020-2024 Paranoid Android
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package co.aospa.glyph.Services;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.BatteryManager;
import android.os.IBinder;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import co.aospa.glyph.Manager.AnimationManager;

public class ChargingService extends Service {

    private static final String TAG = "GlyphChargingService";
    private static final boolean DEBUG = true;

    private HandlerThread thread;
    private Handler mThreadHandler;

    private BatteryManager mBatteryManager;
    private SensorManager mSensorManager;

    private PowerManager mPowerManager;

    private Sensor mAccelerometerSensor;
    private PowerManager.WakeLock mWakeLock;
    private boolean mPowerConnected;
    private long mLastShake;
    private static final long CHARGING_DISPLAY_DURATION_MS = 1190;
    private static final float SHAKE_DELTA_THRESHOLD = 2.5f;
    private static final float ZFACEDOWN_THRESHOLD = -5.0f;

    private Runnable dismissCharging = new Runnable() {
        @Override
        public void run() {
            AnimationManager.dismissCharging();
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        if (DEBUG) Log.d(TAG, "Creating service");

        // Add a handler thread
        thread = new HandlerThread("ChargingService");
        thread.start();
        Looper looper = thread.getLooper();
        mThreadHandler = new Handler(looper);

        mBatteryManager = (BatteryManager) getSystemService(Context.BATTERY_SERVICE);
        mSensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        mPowerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);

        mAccelerometerSensor = mSensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true);
        if (mAccelerometerSensor == null) {
            mAccelerometerSensor = mSensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }
        if (mAccelerometerSensor != null && !mAccelerometerSensor.isWakeUpSensor()) {
            mWakeLock = mPowerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG);
        }

        // BATTERY_CHANGED is sticky, so starting while already plugged in also works.
        registerReceiver(mPowerMonitor, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (DEBUG) Log.d(TAG, "Starting service");
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        if (DEBUG) Log.d(TAG, "Destroying service");
        this.unregisterReceiver(mPowerMonitor);
        onPowerDisconnected();
        thread.quitSafely();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private int getBatteryLevel() {
        return mBatteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
    }

    private void onPowerConnected() {
        if (DEBUG) Log.d(TAG, "Power connected");
        if (DEBUG) Log.d(TAG, "Battery level: " + getBatteryLevel());
        playChargingAnimation(true);
        if (mWakeLock != null && !mWakeLock.isHeld()) {
            mWakeLock.acquire();
        }
        if (mAccelerometerSensor != null) {
            mSensorManager.registerListener(mSensorEventListener,
                    mAccelerometerSensor, SensorManager.SENSOR_DELAY_NORMAL);
        }
    }

    private void onPowerDisconnected() {
        if (DEBUG) Log.d(TAG, "Power disconnected");
        mPowerConnected = false;
        mSensorManager.unregisterListener(mSensorEventListener);
        if (mWakeLock != null && mWakeLock.isHeld()) {
            mWakeLock.release();
        }
        mThreadHandler.removeCallbacksAndMessages(null);
        mThreadHandler.post(dismissCharging);
    }

    private void playChargingAnimation(boolean wait) {
        if (mThreadHandler.hasCallbacks(dismissCharging))
            mThreadHandler.removeCallbacks(dismissCharging);
        mThreadHandler.post(() -> {
            AnimationManager.playCharging(getBatteryLevel(), wait);
        });
        mThreadHandler.postDelayed(dismissCharging, CHARGING_DISPLAY_DURATION_MS);
    }

    private final BroadcastReceiver mPowerMonitor = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            boolean connected = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
            if (connected == mPowerConnected) return;
            mPowerConnected = connected;
            if (connected) {
                onPowerConnected();
            } else {
                onPowerDisconnected();
            }
        }
    };

    private final SensorEventListener mSensorEventListener = new SensorEventListener() {
        @Override
        public void onSensorChanged(SensorEvent event) {
            if (!mPowerConnected) return;
            float x = event.values[0];
            float y = event.values[1];
            float z = event.values[2];
            float acceleration = (float) Math.sqrt(x * x + y * y + z * z);
            long now = SystemClock.elapsedRealtime();

            float delta = Math.abs(acceleration - SensorManager.GRAVITY_EARTH);
            if (delta > SHAKE_DELTA_THRESHOLD && z <= ZFACEDOWN_THRESHOLD
                    && !mPowerManager.isInteractive()
                    && now - mLastShake >= CHARGING_DISPLAY_DURATION_MS) {
                mLastShake = now;
                playChargingAnimation(false);
            }
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
        }
    };
}
