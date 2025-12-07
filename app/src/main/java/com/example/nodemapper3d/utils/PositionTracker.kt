package com.example.nodemapper3d.utils

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import kotlin.math.*

class PositionTracker(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    // Sensors
    private var accelerometer: Sensor? = null
    private var magnetometer: Sensor? = null
    private var gyroscope: Sensor? = null

    // Data storage
    private val lastAccelerometer = FloatArray(3)
    private val lastMagnetometer = FloatArray(3)
    private val lastGyroscope = FloatArray(3)

    private var accelSet = false
    private var magnetSet = false

    // Position tracking
    private var positionX = 0f  // Forward/Backward
    private var positionY = 0f  // Left/Right
    private var positionZ = 0f  // Height/Up-Down

    // Step detection
    private var lastAccelMagnitude = 0f
    private var stepCount = 0
    private var stepLength = 0.7f  // Average step length in meters

    // Orientation
    private var azimuth = 0f  // Compass direction
    private var pitch = 0f    // Tilt up/down
    private var roll = 0f     // Tilt left/right

    fun startTracking() {
        try {
            accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
            gyroscope = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

            accelerometer?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
            magnetometer?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
            gyroscope?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }

            Log.d("PositionTracker", "Started tracking")
        } catch (e: Exception) {
            Log.e("PositionTracker", "Failed to start sensors", e)
        }
    }

    fun stopTracking() {
        sensorManager.unregisterListener(this)
    }

    fun getCurrentPosition(): Triple<Float, Float, Float> {
        return Triple(positionX, positionY, positionZ)
    }

    fun getCurrentOrientation(): Triple<Float, Float, Float> {
        return Triple(azimuth, pitch, roll)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event?.let {
            when (event.sensor.type) {
                Sensor.TYPE_ACCELEROMETER -> {
                    System.arraycopy(event.values, 0, lastAccelerometer, 0, event.values.size)
                    accelSet = true

                    // Step detection
                    detectStep(event.values)

                    // Update height (Z) based on vertical acceleration
                    updateHeight(event.values)
                }

                Sensor.TYPE_MAGNETIC_FIELD -> {
                    System.arraycopy(event.values, 0, lastMagnetometer, 0, event.values.size)
                    magnetSet = true
                }

                Sensor.TYPE_GYROSCOPE -> {
                    System.arraycopy(event.values, 0, lastGyroscope, 0, event.values.size)
                }
            }

            // Calculate orientation when both sensors are ready
            if (accelSet && magnetSet) {
                calculateOrientation()
                updatePosition()
            }
        }
    }

    private fun detectStep(accelValues: FloatArray) {
        val magnitude = sqrt(
            accelValues[0] * accelValues[0] +
                    accelValues[1] * accelValues[1] +
                    accelValues[2] * accelValues[2]
        )

        // Simple step detection - look for peaks in acceleration
        val delta = magnitude - lastAccelMagnitude
        lastAccelMagnitude = magnitude

        // Threshold for step detection
        if (abs(delta) > 2.0f) {
            stepCount++

            // Update position based on step and direction
            val stepX = stepLength * sin(azimuth)  // Forward component
            val stepY = stepLength * cos(azimuth)  // Right component

            positionX += stepX
            positionY += stepY

            Log.d("PositionTracker", "Step detected! Position: ($positionX, $positionY, $positionZ)")
        }
    }

    private fun updateHeight(accelValues: FloatArray) {
        // Simple height estimation based on vertical acceleration
        // This is very simplified - real height tracking requires barometer
        val verticalAccel = accelValues[2]  // Z-axis (when phone is upright)

        // Integrate acceleration to estimate vertical movement
        positionZ += verticalAccel * 0.01f  // Small factor to scale

        // Keep Z positive (above ground)
        if (positionZ < 0) positionZ = 0f
    }

    private fun calculateOrientation() {
        val rotationMatrix = FloatArray(9)
        val inclinationMatrix = FloatArray(9)

        if (SensorManager.getRotationMatrix(
                rotationMatrix,
                inclinationMatrix,
                lastAccelerometer,
                lastMagnetometer
            )) {

            val orientation = FloatArray(3)
            SensorManager.getOrientation(rotationMatrix, orientation)

            // Convert from radians to degrees
            azimuth = Math.toDegrees(orientation[0].toDouble()).toFloat()  // Yaw
            pitch = Math.toDegrees(orientation[1].toDouble()).toFloat()    // Pitch
            roll = Math.toDegrees(orientation[2].toDouble()).toFloat()     // Roll

            // Normalize azimuth to 0-360
            if (azimuth < 0) azimuth += 360f
        }
    }

    private fun updatePosition() {
        // Use gyroscope for more precise position updates
        lastGyroscope?.let { gyro ->
            // Small adjustments based on gyroscope
            // This is very simplified - real dead reckoning is more complex
            val rotationX = gyro[0] * 0.01f
            val rotationY = gyro[1] * 0.01f

            positionX += rotationX
            positionY += rotationY
        }
    }

    fun resetPosition() {
        positionX = 0f
        positionY = 0f
        positionZ = 0f
        stepCount = 0
        Log.d("PositionTracker", "Position reset")
    }

    fun getStepCount(): Int {
        return stepCount
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Not needed for basic tracking
    }
}