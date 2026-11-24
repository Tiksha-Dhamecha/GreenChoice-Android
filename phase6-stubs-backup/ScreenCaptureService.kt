package com.greenchoice.app.service

import android.app.Service
import android.content.Intent
import android.os.IBinder

/**
 * Phase 6 preparation stub — ScreenCaptureService.
 *
 * This service is declared in AndroidManifest.xml with
 * foregroundServiceType="mediaProjection" so it can receive a
 * MediaProjection token when the user explicitly grants screen capture.
 *
 * Full implementation is deferred to a later phase. No automatic or
 * background capture is performed.
 *
 * Required architecture (future work):
 *   1. User explicitly presses "Analyse" in the floating panel.
 *   2. App shows an explanation dialog and calls
 *      MediaProjectionManager.createScreenCaptureIntent().
 *   3. User reviews the Android system dialog and grants permission.
 *   4. This service is started with the MediaProjection token.
 *   5. A single frame is captured, sent to the AI backend, and the
 *      result is shown to the user.
 *   6. Capture stops immediately — no continuous or background monitoring.
 */
class ScreenCaptureService : Service() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Stub — full implementation in Phase 6
        stopSelf()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
