package com.example.screenoffcamera

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.os.Environment
import android.os.PowerManager
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Foreground service yang merekam video tanpa preview, termasuk saat layar mati. */
class RecordingService : LifecycleService() {

    private var recording: Recording? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var starting = false
    private var stopRequested = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> start(intent.getBooleanExtra(EXTRA_FRONT, false))
            ACTION_STOP -> stop()
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun start(useFront: Boolean) {
        if (starting || recording != null) return
        starting = true
        stopRequested = false

        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } catch (e: Exception) {
            fail(e)
            return
        }

        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ScreenOffCamera:recording")
            .apply { acquire(MAX_DURATION_MS) }
        activeFront = useFront
        state.value = true

        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (stopRequested) {
                finish()
                return@addListener
            }
            try {
                val provider = future.get()
                cameraProvider = provider
                record(provider, useFront)
            } catch (e: Exception) {
                fail(e)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    @SuppressLint("MissingPermission") // Izin dicek di PopupActivity.
    @OptIn(ExperimentalCamera2Interop::class)
    private fun record(provider: ProcessCameraProvider, useFront: Boolean) {
        val recorder = Recorder.Builder()
            .setQualitySelector(
                QualitySelector.from(
                    Quality.HD,
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)
                )
            )
            .build()
        val selector = if (useFront) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }

        // OIS (hardware) diutamakan; EIS (software, gambar sedikit terpotong) jadi cadangan.
        val cameraInfo = provider.getCameraInfo(selector)
        val hasOis = Camera2CameraInfo.from(cameraInfo)
            .getCameraCharacteristic(
                CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION
            )
            ?.contains(CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON) == true
        val useEis = !hasOis &&
            Recorder.getVideoCapabilities(cameraInfo).isStabilizationSupported

        val builder = VideoCapture.Builder(recorder)
        if (hasOis) {
            Camera2Interop.Extender(builder).setCaptureRequestOption(
                CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON
            )
        } else if (useEis) {
            builder.setVideoStabilizationEnabled(true)
        }
        val videoCapture = builder.build()
        showStabilizer(
            when {
                hasOis -> R.string.stabilizer_ois
                useEis -> R.string.stabilizer_eis
                else -> R.string.stabilizer_none
            }
        )

        provider.unbindAll()
        provider.bindToLifecycle(this, selector, videoCapture)

        val name = "VID_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(
                MediaStore.Video.Media.RELATIVE_PATH,
                Environment.DIRECTORY_MOVIES + "/ScreenOffCamera"
            )
        }
        val options = MediaStoreOutputOptions
            .Builder(contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(values)
            .build()

        recording = videoCapture.output
            .prepareRecording(this, options)
            .withAudioEnabled()
            .start(ContextCompat.getMainExecutor(this)) { event ->
                if (event is VideoRecordEvent.Finalize) {
                    val message = if (event.hasError()) {
                        Log.e(TAG, "Rekaman berhenti, kode ${event.error}", event.cause)
                        getString(R.string.stopped_error, event.error)
                    } else {
                        getString(R.string.saved)
                    }
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                    recording = null
                    finish()
                }
            }
    }

    private fun stop() {
        stopRequested = true
        val active = recording
        when {
            active != null -> active.stop() // finish() dipanggil setelah file selesai ditulis.
            !starting -> stopSelf()
        }
    }

    private fun fail(e: Exception) {
        Log.e(TAG, "Gagal merekam", e)
        Toast.makeText(this, R.string.start_failed, Toast.LENGTH_LONG).show()
        finish()
    }

    private fun finish() {
        cameraProvider?.unbindAll()
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        starting = false
        state.value = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        recording?.stop()
        recording = null
        wakeLock?.takeIf { it.isHeld }?.release()
        state.value = false
        super.onDestroy()
    }

    private fun showStabilizer(label: Int) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(getString(label)))
    }

    private fun buildNotification(
        text: String = getString(R.string.recording_text)
    ): Notification {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { setSound(null, null) }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val stopIntent = PendingIntent.getService(
            this,
            0,
            Intent(this, RecordingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, PopupActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_record)
            .setContentTitle(getString(R.string.recording_title))
            .setContentText(text)
            .setContentIntent(openIntent)
            .addAction(R.drawable.ic_record, getString(R.string.stop), stopIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        const val ACTION_START = "com.example.screenoffcamera.START"
        const val ACTION_STOP = "com.example.screenoffcamera.STOP"
        const val EXTRA_FRONT = "front"

        private const val TAG = "RecordingService"
        private const val CHANNEL_ID = "recording"
        private const val NOTIFICATION_ID = 1
        private const val MAX_DURATION_MS = 4 * 60 * 60 * 1000L

        /** Kamera yang dipakai rekaman terakhir; dibaca oleh tile. */
        var activeFront = false
            private set

        private val state = MutableLiveData(false)
        val isRecording: LiveData<Boolean> = state
    }
}
