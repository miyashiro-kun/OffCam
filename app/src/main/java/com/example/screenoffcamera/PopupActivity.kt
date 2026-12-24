package com.example.screenoffcamera

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.color.DynamicColors

/** Popup kecil di atas layar; langsung menutup setelah pilihan dibuat. */
open class PopupActivity : AppCompatActivity() {

    /** null: tampilkan pilihan; selain itu langsung rekam dengan kamera tersebut. */
    protected open val autoStartFront: Boolean? = null
    private var autoStartPending = false

    private var useFront = false
    private var closeWhenRecording = false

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
        DynamicColors.applyToActivityIfAvailable(this)
        super.onCreate(savedInstanceState)
        autoStartPending = savedInstanceState == null
        setContentView(R.layout.popup)

        useFront = savedInstanceState?.getBoolean(KEY_FRONT) ?: false
        closeWhenRecording = savedInstanceState?.getBoolean(KEY_CLOSE) ?: false

        val back = findViewById<Button>(R.id.recordBack)
        val front = findViewById<Button>(R.id.recordFront)
        val stop = findViewById<Button>(R.id.stop)

        back.setOnClickListener { choose(front = false) }
        front.setOnClickListener { choose(front = true) }
        stop.setOnClickListener {
            startService(
                Intent(this, RecordingService::class.java).setAction(RecordingService.ACTION_STOP)
            )
            finish()
        }

        RecordingService.isRecording.observe(this) { recording ->
            // Tutup setelah service benar-benar berjalan di foreground.
            if (recording && closeWhenRecording) {
                finish()
                return@observe
            }
            back.visibility = if (recording) View.GONE else View.VISIBLE
            front.visibility = if (recording) View.GONE else View.VISIBLE
            stop.visibility = if (recording) View.VISIBLE else View.GONE
        }
    }

    override fun onPostResume() {
        super.onPostResume()
        // Dijalankan setelah activity terlihat, agar akses kamera diizinkan sistem.
        val front = autoStartFront ?: return
        if (autoStartPending && RecordingService.isRecording.value != true) choose(front)
        autoStartPending = false
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_FRONT, useFront)
        outState.putBoolean(KEY_CLOSE, closeWhenRecording)
    }

    private fun choose(front: Boolean) {
        useFront = front
        if (hasPermissions()) startRecording() else permissionRequest.launch(permissions)
    }

    private fun hasPermissions() = permissions.all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun startRecording() {
        closeWhenRecording = true
        val intent = Intent(this, RecordingService::class.java)
            .setAction(RecordingService.ACTION_START)
            .putExtra(RecordingService.EXTRA_FRONT, useFront)
        ContextCompat.startForegroundService(this, intent)
    }

    private companion object {
        const val KEY_FRONT = "front"
        const val KEY_CLOSE = "close"
    }
}
