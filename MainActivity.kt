package com.rideprofit.ai

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.nio.ByteBuffer
import java.util.Locale
import kotlin.math.max

class MainActivity : AppCompatActivity() {
    private val requestCapture = 501
    private lateinit var fareInput: EditText
    private lateinit var kmInput: EditText
    private lateinit var output: TextView
    private var projection: MediaProjection? = null
    private var imageReader: ImageReader? = null
    private var virtualDisplay: android.hardware.display.VirtualDisplay? = null

    private val petrolPerLitre = 103.0
    private val mileage = 60.0
    private val maintenancePerKm = 0.50
    private val minimumNetPerKm = 10.0
    private val costPerKm = petrolPerLitre / mileage + maintenancePerKm

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 24)
        }
        val scroll = ScrollView(this)
        val title = TextView(this).apply {
            text = "RIDE PROFIT AI 2.0"
            textSize = 24f
            setTextColor(0xFF102A43.toInt())
        }
        val subtitle = TextView(this).apply {
            text = "Rapido ride ko scan karo aur asli net profit dekho"
            textSize = 15f
            setPadding(0, 8, 0, 20)
        }
        val settings = TextView(this).apply {
            text = "Bike: 60 KM/L   •   Petrol: ₹103/L\\nMaintenance: ₹0.50/KM   •   Target: ₹10 net/KM"
            textSize = 14f
            setPadding(0, 0, 0, 18)
        }
        fareInput = EditText(this).apply {
            hint = "Ride fare (₹) — OCR ke baad check/correct karein"
            inputType = 8194
        }
        kmInput = EditText(this).apply {
            hint = "Total ride distance (KM) — pickup + drop"
            inputType = 8194
        }
        val scan = Button(this).apply {
            text = "Rapido screen scan karo"
            setOnClickListener { beginCapture() }
        }
        val calculate = Button(this).apply {
            text = "Profit calculate karo"
            setOnClickListener { calculateProfit() }
        }
        output = TextView(this).apply {
            text = "Result yahan dikhega."
            textSize = 18f
            setPadding(0, 22, 0, 10)
        }
        val note = TextView(this).apply {
            text = "Note: Screen capture Android ki permission se hota hai. OCR galat fare/KM padh sakta hai, isliye calculation se pehle dono values verify karein. App Rapido mein ride accept/reject khud nahi karta."
            textSize = 13f
            setPadding(0, 20, 0, 0)
        }

        listOf(title, subtitle, settings, fareInput, kmInput, scan, calculate, output, note).forEach {
            layout.addView(it, LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        scroll.addView(layout)
        setContentView(scroll)
    }

    private fun beginCapture() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(manager.createScreenCaptureIntent(), requestCapture)
    }

    @Deprecated("Deprecated by Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != requestCapture) return
        if (resultCode != Activity.RESULT_OK || data == null) {
            output.text = "Screen capture permission nahi mili."
            return
        }
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = manager.getMediaProjection(resultCode, data)
        captureOneFrame()
    }

    private fun captureOneFrame() {
        try {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
            val width = metrics.widthPixels
            val height = metrics.heightPixels
            imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            virtualDisplay = projection?.createVirtualDisplay(
                "RideProfitScreenCapture", width, height, metrics.densityDpi,
                android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader!!.surface, null, null
            )
            output.text = "Screen scan ho raha hai… Rapido ride offer screen khuli rakhein."
            Handler(Looper.getMainLooper()).postDelayed({
                val image = imageReader?.acquireLatestImage()
                if (image == null) {
                    output.text = "Screen image nahi mili. Dobara scan karein."
                    releaseCapture()
                } else {
                    val bitmap = imageToBitmap(image)
                    image.close()
                    runOcr(bitmap)
                    releaseCapture()
                }
            }, 900)
        } catch (e: Exception) {
            output.text = "Capture error: ${e.message}"
            releaseCapture()
        }
    }

    private fun imageToBitmap(image: Image): Bitmap {
        val plane = image.planes[0]
        val buffer: ByteBuffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * image.width
        val paddedWidth = image.width + rowPadding / pixelStride
        val padded = Bitmap.createBitmap(paddedWidth, image.height, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(buffer)
        return Bitmap.createBitmap(padded, 0, 0, image.width, image.height)
    }

    private fun runOcr(bitmap: Bitmap) {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                val text = result.text
                val fare = findFare(text)
                val km = findDistance(text)
                if (fare != null) fareInput.setText(String.format(Locale.US, "%.0f", fare))
                if (km != null) kmInput.setText(String.format(Locale.US, "%.1f", km))
                output.text = "Screen text read ho gaya.\\nDetected fare: ${fare?.let { "₹%.0f".format(it) } ?: "nahi mila"}\\nDetected distance: ${km?.let { "%.1f KM".format(it) } ?: "nahi mila"}\\n\\nFare aur total KM verify karke Calculate dabayein."
            }
            .addOnFailureListener { output.text = "OCR fail hua: ${it.message}" }
    }

    private fun findFare(text: String): Double? {
        val patterns = listOf(
            Regex("(?i)(?:₹|rs\\.?\\s*)(\\d{2,4}(?:\\.\\d{1,2})?)"),
            Regex("(?i)(\\d{2,4}(?:\\.\\d{1,2})?)\\s*(?:rupees|rs)")
        )
        return patterns.asSequence().flatMap { it.findAll(text).toList().asSequence() }
            .mapNotNull { it.groupValues.getOrNull(1)?.toDoubleOrNull() }
            .firstOrNull { it in 10.0..5000.0 }
    }

    private fun findDistance(text: String): Double? {
        val patterns = listOf(
            Regex("(?i)(\\d{1,2}(?:\\.\\d{1,2})?)\\s*km\\b"),
            Regex("(?i)(\\d{1,2}(?:\\.\\d{1,2})?)\\s*kms\\b")
        )
        return patterns.asSequence().flatMap { it.findAll(text).toList().asSequence() }
            .mapNotNull { it.groupValues.getOrNull(1)?.toDoubleOrNull() }
            .firstOrNull { it in 0.2..100.0 }
    }

    private fun calculateProfit() {
        val fare = fareInput.text.toString().toDoubleOrNull()
        val km = kmInput.text.toString().toDoubleOrNull()
        if (fare == null || km == null || km <= 0.0) {
            output.text = "Sahi fare aur total distance enter karein."
            return
        }
        val costs = km * costPerKm
        val net = fare - costs
        val netPerKm = net / km
        val accept = netPerKm >= minimumNetPerKm
        output.text = buildString {
            append(if (accept) "✅ ACCEPT SUGGESTION" else "⛔ REJECT SUGGESTION")
            append("\\nFare: ₹%.2f".format(fare))
            append("\\nDistance: %.2f KM".format(km))
            append("\\nEstimated petrol + maintenance: ₹%.2f".format(costs))
            append("\\nEstimated net profit: ₹%.2f".format(net))
            append("\\nNet profit per KM: ₹%.2f".format(netPerKm))
            append("\\nTarget: ₹%.2f/KM".format(minimumNetPerKm))
        }
        output.setTextColor(if (accept) 0xFF16803C.toInt() else 0xFFB42318.toInt())
    }

    private fun releaseCapture() {
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        projection?.stop()
        projection = null
    }

    override fun onDestroy() {
        releaseCapture()
        super.onDestroy()
    }
}
