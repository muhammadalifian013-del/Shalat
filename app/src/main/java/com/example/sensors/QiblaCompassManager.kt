package com.example.sensors

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI

data class CompassReading(
    val azimuthDeg: Float = 0f,
    val accuracy: Int = SensorManager.SENSOR_STATUS_ACCURACY_HIGH,
    val hasCompassSensor: Boolean = true,
    val isUsingRotationVector: Boolean = false
) {
    val needsCalibration: Boolean
        get() = hasCompassSensor &&
            (accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE ||
                accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW)
}

class QiblaCompassManager(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationVectorSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometerSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometerSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val hasSensor: Boolean =
        rotationVectorSensor != null || (accelerometerSensor != null && magnetometerSensor != null)

    private val _reading = MutableStateFlow(
        CompassReading(
            hasCompassSensor = hasSensor,
            isUsingRotationVector = rotationVectorSensor != null
        )
    )
    val reading: StateFlow<CompassReading> = _reading.asStateFlow()

    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val lastAccelerometer = FloatArray(3)
    private val lastMagnetometer = FloatArray(3)
    private var hasAccel = false
    private var hasMag = false

    private var smoothedAzimuth = 0f
    private var hasInitialReading = false
    private var declinationDeg = 0f

    fun updateLocationCoordinates(latitude: Double, longitude: Double) {
        val field = GeomagneticField(
            latitude.toFloat(),
            longitude.toFloat(),
            0f,
            System.currentTimeMillis()
        )
        declinationDeg = field.declination
    }

    fun start() {
        if (!hasSensor) {
            _reading.value = CompassReading(hasCompassSensor = false)
            return
        }
        if (rotationVectorSensor != null) {
            sensorManager.registerListener(this, rotationVectorSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            accelerometerSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
            }
            magnetometerSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
            }
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientationAngles)
                val magneticAzimuth = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
                publishAzimuth(magneticAzimuth)
            }
            Sensor.TYPE_ACCELEROMETER -> {
                lowPassFilter(event.values, lastAccelerometer)
                hasAccel = true
                if (hasMag) computeFallbackOrientation()
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                lowPassFilter(event.values, lastMagnetometer)
                hasMag = true
                if (hasAccel) computeFallbackOrientation()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
        if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD || sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
            _reading.value = _reading.value.copy(accuracy = accuracy)
        }
    }

    private fun computeFallbackOrientation() {
        val success = SensorManager.getRotationMatrix(
            rotationMatrix,
            null,
            lastAccelerometer,
            lastMagnetometer
        )
        if (success) {
            SensorManager.getOrientation(rotationMatrix, orientationAngles)
            val magneticAzimuth = (orientationAngles[0] * 180f / PI.toFloat())
            publishAzimuth(magneticAzimuth)
        }
    }

    private fun publishAzimuth(magneticAzimuthDeg: Float) {
        val trueAzimuth = ((magneticAzimuthDeg + declinationDeg) % 360f + 360f) % 360f
        if (!hasInitialReading) {
            smoothedAzimuth = trueAzimuth
            hasInitialReading = true
        } else {
            var delta = trueAzimuth - smoothedAzimuth
            if (delta > 180f) delta -= 360f
            if (delta < -180f) delta += 360f
            smoothedAzimuth = ((smoothedAzimuth + delta * 0.22f) % 360f + 360f) % 360f
        }
        _reading.value = _reading.value.copy(
            azimuthDeg = smoothedAzimuth,
            hasCompassSensor = true
        )
    }

    private fun lowPassFilter(input: FloatArray, output: FloatArray) {
        val alpha = 0.25f
        for (i in input.indices) {
            output[i] = output[i] + alpha * (input[i] - output[i])
        }
    }
}
