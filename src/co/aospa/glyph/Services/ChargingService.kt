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

package co.aospa.glyph.Services

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import co.aospa.glyph.Manager.AnimationManager
import co.aospa.glyph.Sensors.ShakeDetector

class ChargingService : Service() {

    private lateinit var thread: HandlerThread
    private lateinit var threadHandler: Handler
    private lateinit var batteryManager: BatteryManager
    private lateinit var sensorManager: SensorManager
    private lateinit var powerManager: PowerManager

    private var accelerometerSensor: Sensor? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var powerConnected = false
    private val shakeDetector = ShakeDetector()

    private val dismissCharging = Runnable {
        AnimationManager.dismissCharging()
    }

    override fun onCreate() {
        super.onCreate()
        if (DEBUG) Log.d(TAG, "Creating service")

        thread = HandlerThread("ChargingService").apply { start() }
        threadHandler = Handler(thread.looper)

        batteryManager = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager

        accelerometerSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        val sensor = accelerometerSensor
        if (sensor != null && !sensor.isWakeUpSensor) {
            wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG)
        }

        registerReceiver(powerMonitor, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (DEBUG) Log.d(TAG, "Starting service")
        return START_STICKY
    }

    override fun onDestroy() {
        if (DEBUG) Log.d(TAG, "Destroying service")
        unregisterReceiver(powerMonitor)
        onPowerDisconnected()
        thread.quitSafely()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun getBatteryLevel(): Int =
        batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

    private fun onPowerConnected() {
        if (DEBUG) {
            Log.d(TAG, "Power connected")
            Log.d(TAG, "Battery level: ${getBatteryLevel()}")
        }
        playChargingAnimation(true)
        wakeLock?.let { if (!it.isHeld) it.acquire() }
        accelerometerSensor?.let {
            sensorManager.registerListener(sensorEventListener, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    private fun onPowerDisconnected() {
        if (DEBUG) Log.d(TAG, "Power disconnected")
        powerConnected = false
        shakeDetector.reset()
        sensorManager.unregisterListener(sensorEventListener)
        wakeLock?.let { if (it.isHeld) it.release() }
        threadHandler.removeCallbacksAndMessages(null)
        threadHandler.post(dismissCharging)
    }

    private fun playChargingAnimation(wait: Boolean) {
        if (threadHandler.hasCallbacks(dismissCharging)) {
            threadHandler.removeCallbacks(dismissCharging)
        }
        threadHandler.post {
            AnimationManager.playCharging(getBatteryLevel(), wait)
        }
        threadHandler.postDelayed(dismissCharging, CHARGING_DISPLAY_DURATION_MS)
    }

    private val powerMonitor = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val connected = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            if (connected == powerConnected) return
            powerConnected = connected
            if (connected) onPowerConnected() else onPowerDisconnected()
        }
    }

    private val sensorEventListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (!powerConnected) return
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            if (shakeDetector.sample(event.timestamp, x, y, z)
                && z <= ZFACEDOWN_THRESHOLD
                && !powerManager.isInteractive
            ) {
                playChargingAnimation(false)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    private companion object {
        const val TAG = "GlyphChargingService"
        const val DEBUG = true
        const val CHARGING_DISPLAY_DURATION_MS = 1190L
        const val ZFACEDOWN_THRESHOLD = -5.0f
    }
}