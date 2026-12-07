package com.greenchoice.app.capture

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.greenchoice.app.service.FloatingAssistantService

/** Invisible screen whose only job is to show Android's screen-capture consent prompt. */
class CaptureConsentActivity : ComponentActivity() {

    private val consent = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            ScreenCaptureService.start(
                this, result.resultCode, data,
                intent.getStringExtra(ScreenCaptureService.EXTRA_MODE) ?: ScreenCaptureService.MODE_ONE_SHOT
            )
        } else {
            FloatingAssistantService.reportCaptureFailed(this, "Screen capture was cancelled")
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            consent.launch(mpm.createScreenCaptureIntent())
        }
    }
}