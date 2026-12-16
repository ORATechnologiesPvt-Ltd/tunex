package com.zyvo.tunex.vision

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.Base64
import android.view.WindowManager
import com.zyvo.tunex.core.Outcome
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** On-demand screenshot capture through user-granted MediaProjection consent. */
class ScreenCapture(private val context: Context) {
    private val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var bitmap: Bitmap? = null
    var lastCaptureAt: Long = 0L
        private set

    fun permissionIntent(): Intent = manager.createScreenCaptureIntent()

    fun hasConsent(): Boolean = projection != null

    fun setResult(resultCode: Int, data: Intent) {
        stop()
        projection = manager.getMediaProjection(resultCode, data)
    }

    /** Captures ONE frame. Never runs continuously. */
    fun capture(): Outcome<Bitmap> {
        val mp = projection ?: return Outcome.Failure("Screen capture permission not granted")
        return try {
            val wm = context.getSystemService(WindowManager::class.java)
            val (w, h, density) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val m = wm.currentWindowMetrics
                Triple(m.bounds.width().coerceAtLeast(1), m.bounds.height().coerceAtLeast(1),
                    context.resources.displayMetrics.densityDpi)
            } else {
                @Suppress("DEPRECATION")
                val d = wm.defaultDisplay
                Triple(d.width.coerceAtLeast(1), d.height.coerceAtLeast(1),
                    context.resources.displayMetrics.densityDpi)
            }
            // Downscale before capture: smaller virtual display = less memory and fewer tokens.
            val scale = (1280f / maxOf(w, h)).coerceAtMost(1f)
            val cw = (w * scale).toInt().coerceAtLeast(1)
            val ch = (h * scale).toInt().coerceAtLeast(1)

            thread = HandlerThread("tunex-capture").also { it.start(); handler = Handler(it.looper) }
            reader = ImageReader.newInstance(cw, ch, PixelFormat.RGBA_8888, 2)
            val latch = CountDownLatch(1)
            reader?.setOnImageAvailableListener({ r ->
                val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val plane = image.planes[0]
                    val buf = plane.buffer
                    val out = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888)
                    out.copyPixelsFromBuffer(buf)
                    bitmap = out
                    lastCaptureAt = System.currentTimeMillis()
                } finally {
                    image.close()
                    latch.countDown()
                }
            }, handler)

            display = mp.createVirtualDisplay(
                "TuneXCapture", cw, ch, density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader?.surface, null, handler
            )
            if (!latch.await(2, TimeUnit.SECONDS)) return Outcome.Failure("Screen capture timed out")
            val out = bitmap ?: return Outcome.Failure("No screen frame received")
            Outcome.Success(out)
        } catch (t: Throwable) {
            Outcome.Failure(t.message ?: t::class.java.simpleName, t)
        } finally {
            releaseDisplay()
        }
    }

    /** JPEG data URL payload for the vision provider, or null when stale/unavailable. */
    fun latestJpegBase64(maxAgeMs: Long = 12_000): String? {
        val b = bitmap ?: return null
        if (System.currentTimeMillis() - lastCaptureAt > maxAgeMs) return null
        return try {
            val baos = ByteArrayOutputStream()
            b.compress(Bitmap.CompressFormat.JPEG, 72, baos)
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        } catch (_: Throwable) {
            null
        }
    }

    fun isStale(maxAgeMs: Long = 12_000): Boolean =
        bitmap == null || System.currentTimeMillis() - lastCaptureAt > maxAgeMs

    private fun releaseDisplay() {
        display?.release(); display = null
        reader?.close(); reader = null
        handler?.removeCallbacksAndMessages(null); handler = null
        thread?.quitSafely(); thread = null
    }

    fun stop() {
        releaseDisplay()
        bitmap = null
        projection = null
    }
}
