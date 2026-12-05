package com.greenchoice.app.share

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ScrollView
import android.widget.TextView
import com.greenchoice.app.network.BackendClient
import com.greenchoice.app.network.NoProductException

/** Receives "Share" from shopping apps and shows the sustainability result in a small dialog. */
class ShareReceiverActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val subject = intent?.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty().trim()
        val shared = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
        val text = listOf(subject, shared).filter { it.isNotEmpty() }.joinToString("\n")

        val pad = (20 * resources.displayMetrics.density).toInt()
        val message = TextView(this).apply {
            textSize = 15f
            setPadding(pad, pad, pad, pad)
            this.text = "Analysing…"
        }
        setContentView(ScrollView(this).apply { addView(message) })

        if (text.length < 20) {
            message.text = "Nothing to analyse in what was shared."
            return
        }

        Thread {
            val result = BackendClient.analyzeText(text)
            handler.post {
                if (isFinishing || isDestroyed) return@post
                // The shared text is shown below the result while we learn what each app sends (debug)
                val debug = "\n\n— Shared text —\n${text.take(300)}"
                message.text = result.fold(
                    onSuccess = { r ->
                        "${r.detectedTitle}\n\nGrade ${r.grade} · ${r.score}/10\n\n${r.explanation}$debug"
                    },
                    onFailure = { e ->
                        if (e is NoProductException) {
                            "No product found in the shared text.$debug"
                        } else {
                            "Couldn't reach backend: ${e.message}$debug"
                        }
                    }
                )
            }
        }.start()
    }
}