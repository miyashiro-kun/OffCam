package com.example.screenoffcamera

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private val permissions = buildList {
        add(Manifest.permission.CAMERA)
        add(Manifest.permission.RECORD_AUDIO)
        // Wajib, supaya status rekaman dan tombol Stop selalu terlihat.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()

    private val permissionRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (hasPermissions()) {
                startRecording()
            } else {
                Toast.makeText(this, R.string.permission_needed, Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val toggle = findViewById<Button>(R.id.toggle)
        val cameraGroup = findViewById<RadioGroup>(R.id.cameraGroup)
        val front = findViewById<RadioButton>(R.id.front)
        val back = findViewById<RadioButton>(R.id.back)

        toggle.setOnClickListener {
            when {
                RecordingService.isRecording.value == true -> stopRecording()
                hasPermissions() -> startRecording()
                else -> permissionRequest.launch(permissions)
            }
        }

        RecordingService.isRecording.observe(this) { recording ->
            toggle.setText(if (recording) R.string.stop else R.string.start)
            cameraGroup.isEnabled = !recording
            front.isEnabled = !recording
            back.isEnabled = !recording
        }
    }

    private fun hasPermissions() = permissions.all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun startRecording() {
        val useFront = findViewById<RadioButton>(R.id.front).isChecked
        val intent = Intent(this, RecordingService::class.java)
            .setAction(RecordingService.ACTION_START)
            .putExtra(RecordingService.EXTRA_FRONT, useFront)
        ContextCompat.startForegroundService(this, intent)
    }

    private fun stopRecording() {
        startService(
            Intent(this, RecordingService::class.java).setAction(RecordingService.ACTION_STOP)
        )
    }
}
