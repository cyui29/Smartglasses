package com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.location

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import com.meta.wearable.dat.externalsampleapps.displayaccess.navigation.domain.TrackingQuality

enum class HeadingSource {
  ROTATION_VECTOR,
  ACCELEROMETER_MAGNETOMETER,
  MOVEMENT_BEARING,
}

data class HeadingSample(
    val trueHeadingDeg: Float,
    val accuracyDeg: Float?,
    val quality: TrackingQuality,
    val source: HeadingSource,
)

class AndroidHeadingTracker(
    context: Context,
    private val sensorManager: SensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager,
    private val windowManager: WindowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager,
) {
  private val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
  private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
  private val magneticField = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
  private var listener: SensorEventListener? = null
  private var latestGravity: FloatArray? = null
  private var latestMagnetic: FloatArray? = null
  private var latestDeclinationDeg: Float = 0f
  private var onHeading: ((HeadingSample) -> Unit)? = null

  fun start(onHeading: (HeadingSample) -> Unit, onError: (String) -> Unit) {
    if (listener != null) return
    this.onHeading = onHeading

    val nextListener =
        object : SensorEventListener {
          override fun onSensorChanged(event: SensorEvent) {
            when (event.sensor.type) {
              Sensor.TYPE_ROTATION_VECTOR -> emitRotationVector(event.values)
              Sensor.TYPE_ACCELEROMETER -> {
                latestGravity = event.values.clone()
                emitAccelMagIfReady()
              }
              Sensor.TYPE_MAGNETIC_FIELD -> {
                latestMagnetic = event.values.clone()
                emitAccelMagIfReady()
              }
            }
          }

          override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
    listener = nextListener

    val registered =
        when {
          rotationSensor != null ->
              sensorManager.registerListener(
                  nextListener,
                  rotationSensor,
                  SensorManager.SENSOR_DELAY_UI,
              )
          accelerometer != null && magneticField != null ->
              sensorManager.registerListener(
                  nextListener,
                  accelerometer,
                  SensorManager.SENSOR_DELAY_UI,
              ) &&
                  sensorManager.registerListener(
                      nextListener,
                      magneticField,
                      SensorManager.SENSOR_DELAY_UI,
                  )
          else -> false
        }

    if (!registered) {
      listener = null
      onError("Heading sensors are unavailable")
    }
  }

  fun updateLocationForDeclination(latitude: Double, longitude: Double, altitudeM: Double = 0.0) {
    latestDeclinationDeg =
        GeomagneticField(
                latitude.toFloat(),
                longitude.toFloat(),
                altitudeM.toFloat(),
                System.currentTimeMillis(),
            )
            .declination
  }

  fun useMovementBearingFallback(bearingDeg: Float?) {
    val bearing = bearingDeg ?: return
    onHeading?.invoke(
        HeadingSample(
            trueHeadingDeg = normalizeDegrees(bearing),
            accuracyDeg = null,
            quality = TrackingQuality.LOW,
            source = HeadingSource.MOVEMENT_BEARING,
        ),
    )
  }

  fun stop() {
    listener?.let(sensorManager::unregisterListener)
    listener = null
    onHeading = null
    latestGravity = null
    latestMagnetic = null
  }

  private fun emitRotationVector(values: FloatArray) {
    val matrix = FloatArray(9)
    SensorManager.getRotationMatrixFromVector(matrix, values)
    emitHeadingFromMatrix(matrix, TrackingQuality.GOOD, HeadingSource.ROTATION_VECTOR)
  }

  private fun emitAccelMagIfReady() {
    val gravity = latestGravity ?: return
    val magnetic = latestMagnetic ?: return
    val matrix = FloatArray(9)
    if (!SensorManager.getRotationMatrix(matrix, null, gravity, magnetic)) return
    emitHeadingFromMatrix(matrix, TrackingQuality.LOW, HeadingSource.ACCELEROMETER_MAGNETOMETER)
  }

  private fun emitHeadingFromMatrix(
      matrix: FloatArray,
      quality: TrackingQuality,
      source: HeadingSource,
  ) {
    val remapped = FloatArray(9)
    remapForDisplayRotation(matrix, remapped)
    val orientation = FloatArray(3)
    SensorManager.getOrientation(remapped, orientation)
    val magneticHeading = Math.toDegrees(orientation[0].toDouble()).toFloat()
    onHeading?.invoke(
        HeadingSample(
            trueHeadingDeg = normalizeDegrees(magneticHeading + latestDeclinationDeg),
            accuracyDeg = if (quality == TrackingQuality.GOOD) 10f else null,
            quality = quality,
            source = source,
        ),
    )
  }

  private fun remapForDisplayRotation(input: FloatArray, output: FloatArray) {
    when (windowManager.defaultDisplay.rotation) {
      Surface.ROTATION_90 ->
          SensorManager.remapCoordinateSystem(input, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, output)
      Surface.ROTATION_180 ->
          SensorManager.remapCoordinateSystem(input, SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y, output)
      Surface.ROTATION_270 ->
          SensorManager.remapCoordinateSystem(input, SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, output)
      else -> input.copyInto(output)
    }
  }

  private fun normalizeDegrees(degrees: Float): Float = ((degrees % 360f) + 360f) % 360f
}
