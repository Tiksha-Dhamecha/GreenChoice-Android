package com.greenchoice.app.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager

/**
 * Phase 6 Architecture Preparation: Screen Capture Architecture (Explicit Consent Only).
 *
 * Privacy Guarantees:
 * 1. ZERO background monitoring: No automatic screen reading or passive scanning.
 * 2. Explicit User Consent: Every capture requires manual tap on "Analyse this product"
 *    and system-level MediaProjection permission.
 * 3. Ephemeral Single-Frame Processing: Captures exactly one frame for product
 *    sustainability analysis, then immediately releases the projection.
 * 4. No Storage: Screen frames are never stored locally or transmitted unencrypted.
 */
object ScreenCaptureManager {

    /**
     * Request code for MediaProjection permission intent (if using legacy onActivityResult)
     */
    const val REQUEST_MEDIA_PROJECTION = 2001

    /**
     * Creates the Android system screen-capture intent that prompts the user
     * with the OS dialog: "GreenChoice will start capturing everything that's displayed on your screen."
     */
    fun createScreenCaptureIntent(context: Context): Intent {
        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        return manager.createScreenCaptureIntent()
    }

    /**
     * Architecture stub for obtaining MediaProjection after user grants consent.
     * In the production implementation:
     * - The token is passed to ScreenCaptureService
     * - A single ImageReader frame is acquired
     * - The frame is cropped to the shopping product region
     * - MediaProjection is immediately stopped via projection.stop()
     */
    fun handleCaptureResult(
        context: Context,
        resultCode: Int,
        resultData: Intent,
        onFrameCaptured: (Boolean) -> Unit
    ) {
        if (resultCode != Activity.RESULT_OK) {
            onFrameCaptured(false)
            return
        }
        // In Phase 6 prep, projection lifecycle is stubbed
        // Actual single-frame extraction will be wired when AI backend is connected
        onFrameCaptured(true)
    }
}
