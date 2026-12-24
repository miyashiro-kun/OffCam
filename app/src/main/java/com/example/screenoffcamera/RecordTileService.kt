package com.example.screenoffcamera

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.lifecycle.Observer

abstract class RecordTileService(private val front: Boolean) : TileService() {

    private val observer = Observer<Boolean> { refresh() }

    override fun onStartListening() {
        RecordingService.isRecording.observeForever(observer)
        refresh()
    }

    override fun onStopListening() {
        RecordingService.isRecording.removeObserver(observer)
    }

    override fun onDestroy() {
        RecordingService.isRecording.removeObserver(observer)
        super.onDestroy()
    }

    override fun onClick() {
        if (RecordingService.isRecording.value == true) {
            if (RecordingService.activeFront == front) {
                startService(
                    Intent(this, RecordingService::class.java)
                        .setAction(RecordingService.ACTION_STOP)
                )
            }
            return
        }
        if (isLocked) unlockAndRun { launchRecorder() } else launchRecorder()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun launchRecorder() {
        val intent = Intent(this, QuickRecordActivity::class.java)
            .putExtra(RecordingService.EXTRA_FRONT, front)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(
                    this,
                    if (front) 1 else 2,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val recording = RecordingService.isRecording.value == true
        tile.state = when {
            !recording -> Tile.STATE_INACTIVE
            RecordingService.activeFront == front -> Tile.STATE_ACTIVE
            else -> Tile.STATE_UNAVAILABLE // Kamera yang lain sedang merekam.
        }
        tile.updateTile()
    }
}

class BackCameraTileService : RecordTileService(front = false)

class FrontCameraTileService : RecordTileService(front = true)
