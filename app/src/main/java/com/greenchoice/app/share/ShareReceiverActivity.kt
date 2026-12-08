package com.greenchoice.app.share

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.greenchoice.app.data.PendingScanSave
import com.greenchoice.app.data.ProductIdentityExtractor
import com.greenchoice.app.data.ScanHistoryRepository
import com.greenchoice.app.network.BackendClient
import com.greenchoice.app.network.NoProductException
import kotlinx.coroutines.runBlocking

/** Receives "Share" from shopping apps and shows the sustainability result in a small dialog. */
class ShareReceiverActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var pendingRetryScan: PendingScanSave? = null
    private var isRetrying = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val subject = intent?.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty().trim()
        val shared = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
        val text = listOf(subject, shared).filter { it.isNotEmpty() }.joinToString("\n")

        val pad = (20 * resources.displayMetrics.density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        val message = TextView(this).apply {
            textSize = 15f
            this.text = "Analysing…"
        }
        val saveStatus = TextView(this).apply {
            textSize = 12f
            setPadding(0, (12 * resources.displayMetrics.density).toInt(), 0, 0)
            visibility = View.GONE
        }
        val retryButton = Button(this).apply {
            this.text = "Retry save"
            visibility = View.GONE
        }

        container.addView(message)
        container.addView(saveStatus)
        container.addView(retryButton)
        setContentView(ScrollView(this).apply { addView(container) })

        if (text.length < 20) {
            message.text = "Nothing to analyse in what was shared."
            return
        }

        retryButton.setOnClickListener {
            val pending = pendingRetryScan ?: return@setOnClickListener
            if (isRetrying) return@setOnClickListener
            isRetrying = true
            retryButton.isEnabled = false
            saveStatus.setTextColor(Color.parseColor("#285C52"))
            saveStatus.text = "Saving to History…"
            Thread {
                val retryResult = runBlocking {
                    ScanHistoryRepository.getInstance(applicationContext).saveScan(pending)
                }
                handler.post {
                    isRetrying = false
                    retryButton.isEnabled = true
                    if (isFinishing || isDestroyed) return@post
                    if (retryResult.isSuccess) {
                        pendingRetryScan = null
                        saveStatus.setTextColor(Color.parseColor("#285C52"))
                        saveStatus.text = "Saved to History"
                        saveStatus.visibility = View.VISIBLE
                        retryButton.visibility = View.GONE
                    } else {
                        saveStatus.setTextColor(Color.parseColor("#B45309"))
                        saveStatus.text = "Could not save to History"
                        saveStatus.visibility = View.VISIBLE
                        retryButton.visibility = View.VISIBLE
                    }
                }
            }.start()
        }

        Thread {
            val result = BackendClient.analyzeText(text)
            if (result.isSuccess) {
                val r = result.getOrThrow()
                val identity = ProductIdentityExtractor.fromSharedText(text)
                val pending = PendingScanSave.fromAnalysis(r, identity)
                val saveResult = if (pending != null) {
                    runBlocking {
                        ScanHistoryRepository.getInstance(applicationContext).saveScan(pending)
                    }
                } else {
                    null
                }
                handler.post {
                    if (isFinishing || isDestroyed) return@post
                    message.text = "${r.detectedTitle}\n\nGrade ${r.grade} · ${r.score}/10\n\n${r.explanation}"
                    when {
                        saveResult == null -> {
                            saveStatus.visibility = View.GONE
                            retryButton.visibility = View.GONE
                        }
                        saveResult.isSuccess -> {
                            pendingRetryScan = null
                            saveStatus.setTextColor(Color.parseColor("#285C52"))
                            saveStatus.text = "Saved to History"
                            saveStatus.visibility = View.VISIBLE
                            retryButton.visibility = View.GONE
                        }
                        else -> {
                            pendingRetryScan = pending
                            saveStatus.setTextColor(Color.parseColor("#B45309"))
                            saveStatus.text = "Could not save to History"
                            saveStatus.visibility = View.VISIBLE
                            retryButton.visibility = View.VISIBLE
                        }
                    }
                }
            } else {
                val e = result.exceptionOrNull()
                handler.post {
                    if (isFinishing || isDestroyed) return@post
                    saveStatus.visibility = View.GONE
                    retryButton.visibility = View.GONE
                    message.text = if (e is NoProductException) {
                        "No product found in the shared text."
                    } else {
                        "Couldn't reach backend: ${e?.message}"
                    }
                }
            }
        }.start()
    }
}
