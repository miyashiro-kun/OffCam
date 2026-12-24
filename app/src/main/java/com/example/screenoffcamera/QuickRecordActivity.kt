package com.example.screenoffcamera

/**
 * Dibuka oleh tile Quick Settings dan langsung mulai merekam. Android tidak mengizinkan
 * akses kamera dimulai dari background, jadi harus lewat activity yang terlihat.
 * exported=false, sehingga aplikasi lain tidak bisa memicunya.
 */
class QuickRecordActivity : PopupActivity() {
    override val autoStartFront: Boolean
        get() = intent.getBooleanExtra(RecordingService.EXTRA_FRONT, false)
}
