package com.example.gpscamera

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var status: TextView
    private lateinit var locationManager: LocationManager
    private lateinit var cameraExecutor: ExecutorService
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null
    private var camera: Camera? = null
    private var latestLocation: Location? = null
    private var currentLens = CameraSelector.LENS_FACING_BACK
    private var torchOn = false
    private var zoomRatio = 1f
    private var addressText = "Address: looking up…"

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.CAMERA] == true) startCamera()
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true) startLocation()
        refreshStatus()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraExecutor = Executors.newSingleThreadExecutor()
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        buildUi()
        val required = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        permissionLauncher.launch(required)
    }

    private fun buildUi() {
        // Draw edge-to-edge, then apply system-bar insets to the root so the
        // bottom controls are never placed underneath the Android navigation bar.
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(13, 20, 28))
            setPadding(8, 6, 8, 8)
            clipToPadding = false
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(8, 6 + bars.top, 8, 8 + bars.bottom)
            insets
        }

        val heading = TextView(this).apply {
            text = "GPS CAMERA PRO  •  PHOTO / VIDEO"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(6, 5, 6, 5)
            maxLines = 1
        }
        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            // Keep a useful preview while allowing the control area to retain its height.
            minimumHeight = (160 * resources.displayMetrics.density).toInt()
        }
        previewView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP) focusAt(event.x, event.y)
            true
        }
        status = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.WHITE)
            setPadding(dp(10), dp(7), dp(10), dp(7))
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                setColor(Color.rgb(24, 38, 48))
                setStroke(dp(1), Color.rgb(42, 75, 82))
            }
            text = "● GPS SEARCHING…  Enable location for coordinates"
        }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val row1 = controlRow()
        row1.addView(controlButton("🔄", "Switch camera", Color.rgb(47, 91, 126)) { switchCamera() })
        row1.addView(controlButton("⚡", "Flash / torch", Color.rgb(154, 105, 27)) { toggleTorch() })
        row1.addView(controlButton("−", "Zoom out", Color.rgb(55, 75, 91)) { changeZoom(0.5f) })
        row1.addView(controlButton("+", "Zoom in", Color.rgb(55, 75, 91)) { changeZoom(0.5f, true) })
        val row2 = controlRow()
        row2.addView(controlButton("📍", "Google Maps", Color.rgb(30, 119, 91)) { showMap() })
        row2.addView(controlButton("⏺", "Start or stop video", Color.rgb(159, 48, 55)) { toggleVideo() })
        row2.addView(controlButton("📷", "Take photo", Color.rgb(26, 133, 112), LinearLayout.LayoutParams(0, dp(46), 1.2f)) { takePhoto() })
        controls.addView(row1)
        controls.addView(row2)

        // A scroll container is a safety net for compact phones, large font settings,
        // and split-screen mode; on normal screens the two rows remain fully visible.
        val controlsScroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            addView(controls)
        }

        root.addView(heading, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        root.addView(previewView)
        root.addView(status, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        root.addView(controlsScroll)
        setContentView(root)
        ViewCompat.requestApplyInsets(root)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun controlRow() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun controlButton(
        icon: String,
        description: String,
        tint: Int,
        params: LinearLayout.LayoutParams? = null,
        action: () -> Unit
    ): Button = Button(this).apply {
        text = icon
        contentDescription = description
        textSize = 21f
        isAllCaps = false
        gravity = Gravity.CENTER
        minWidth = 0
        minimumWidth = 0
        minHeight = dp(46)
        minimumHeight = dp(46)
        maxLines = 1
        setPadding(2, 0, 2, 0)
        setTextColor(Color.WHITE)
        backgroundTintList = ColorStateList.valueOf(tint)
        layoutParams = (params ?: LinearLayout.LayoutParams(0, dp(46), 1f)).apply {
            marginStart = dp(3)
            marginEnd = dp(3)
            topMargin = dp(2)
            bottomMargin = dp(2)
        }
        setOnClickListener { action() }
    }

    private fun startCamera() {
        if (!hasPermission(Manifest.permission.CAMERA)) return
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .setFlashMode(ImageCapture.FLASH_MODE_OFF)
                    .build()
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.HIGHEST))
                    .build()
                val video = VideoCapture.withOutput(recorder)
                val selector = CameraSelector.Builder().requireLensFacing(currentLens).build()
                provider.unbindAll()
                camera = provider.bindToLifecycle(this, selector, preview, capture, video)
                imageCapture = capture
                videoCapture = video
                torchOn = false
                zoomRatio = 1f
            } catch (e: Exception) {
                toast("Camera could not start: ${e.localizedMessage}")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun switchCamera() {
        if (activeRecording != null) { toast("Stop video before switching camera"); return }
        currentLens = if (currentLens == CameraSelector.LENS_FACING_BACK) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
        startCamera()
    }

    private fun toggleTorch() {
        val cam = camera ?: return toast("Camera is not ready")
        if (currentLens == CameraSelector.LENS_FACING_FRONT) return toast("Torch is unavailable on the front camera")
        torchOn = !torchOn
        cam.cameraControl.enableTorch(torchOn)
        imageCapture?.flashMode = if (torchOn) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
        toast(if (torchOn) "Torch on" else "Torch off")
    }

    private fun changeZoom(step: Float, increase: Boolean = false) {
        val state = camera?.cameraInfo?.zoomState?.value ?: return
        zoomRatio = (zoomRatio + if (increase) step else -step).coerceIn(state.minZoomRatio, state.maxZoomRatio)
        camera?.cameraControl?.setZoomRatio(zoomRatio)
    }

    private fun focusAt(x: Float, y: Float) {
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS).build()
        camera?.cameraControl?.startFocusAndMetering(action)
    }

    private fun startLocation() {
        if (!hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) && !hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)) return
        try {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).forEach { provider ->
                if (locationManager.isProviderEnabled(provider)) {
                    locationManager.getLastKnownLocation(provider)?.let { acceptLocation(it) }
                    locationManager.requestLocationUpdates(provider, 1500L, 1f, locationListener, mainLooper)
                }
            }
        } catch (_: SecurityException) { }
        refreshStatus()
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) = acceptLocation(location)
    }

    private fun acceptLocation(location: Location) {
        if (latestLocation == null || location.accuracy <= (latestLocation?.accuracy ?: Float.MAX_VALUE)) {
            latestLocation = location
            lookupAddress(location)
            runOnUiThread { refreshStatus() }
        }
    }

    @Suppress("DEPRECATION")
    private fun lookupAddress(location: Location) {
        if (!Geocoder.isPresent()) { addressText = "Address unavailable"; return }
        Thread {
            try {
                val result = Geocoder(this, Locale.getDefault()).getFromLocation(location.latitude, location.longitude, 1)
                val a = result?.firstOrNull()
                addressText = if (a != null) listOfNotNull(a.featureName, a.subLocality, a.locality, a.subAdminArea, a.adminArea, a.countryName).distinct().joinToString(", ") else "Address unavailable"
                runOnUiThread { refreshStatus() }
            } catch (_: Exception) { addressText = "Address unavailable" }
        }.start()
    }

    private fun refreshStatus() {
        val loc = latestLocation
        val line = SpannableStringBuilder()
        fun add(value: String, color: Int) {
            val start = line.length
            line.append(value)
            line.setSpan(ForegroundColorSpan(color), start, line.length, 0)
        }
        if (loc == null) {
            add("● GPS SEARCHING  ", Color.rgb(255, 190, 65))
            add("Waiting for satellite location…", Color.LTGRAY)
        } else {
            add("● GPS ACTIVE  ", Color.rgb(68, 220, 139))
            add(addressText.take(90), Color.WHITE)
            line.append("\n")
            add("${"%.6f".format(Locale.US, loc.latitude)}, ${"%.6f".format(Locale.US, loc.longitude)}", Color.rgb(91, 205, 255))
            add("  •  ±${loc.accuracy.toInt()} m", Color.rgb(255, 205, 92))
            add("  •  ${stampDate()}", Color.LTGRAY)
        }
        status.text = line
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return toast("Camera is not ready")
        val temp = File(cacheDir, "gps_${System.currentTimeMillis()}.jpg")
        val options = ImageCapture.OutputFileOptions.Builder(temp).build()
        capture.takePicture(options, cameraExecutor, object : ImageCapture.OnImageSavedCallback {
            override fun onError(exception: ImageCaptureException) {
                runOnUiThread { toast("Capture failed: ${exception.localizedMessage}") }
            }
            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                try {
                    val stamped = stampImage(temp, latestLocation)
                    val saved = saveToGallery(stamped)
                    stamped.delete(); temp.delete()
                    runOnUiThread { toast(if (saved) "GPS photo saved to Pictures/GPS Camera" else "Could not save photo") }
                } catch (e: Exception) {
                    temp.delete()
                    runOnUiThread { toast("Photo processing failed: ${e.localizedMessage}") }
                }
            }
        })
    }

    private fun toggleVideo() {
        if (activeRecording != null) {
            activeRecording?.stop()
            activeRecording = null
            toast("Stopping video…")
            return
        }
        val video = videoCapture ?: return toast("Video camera is not ready")
        val name = "GPS_VIDEO_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/GPS Camera")
        }
        val output = MediaStoreOutputOptions.Builder(contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
            .setContentValues(values).build()
        activeRecording = video.output.prepareRecording(this, output).start(ContextCompat.getMainExecutor(this)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> toast("Video recording started")
                is VideoRecordEvent.Finalize -> {
                    activeRecording = null
                    if (event.hasError()) toast("Video failed: ${event.error}") else toast("Video saved to Movies/GPS Camera")
                }
            }
        }
    }

    private fun showMap() {
        val loc = latestLocation ?: return toast("Waiting for GPS location")
        val mapView = MapView(this)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(mapView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 520))
        }
        val dialog = AlertDialog.Builder(this).setTitle("Current GPS location").setView(container)
            .setPositiveButton("Open in Google Maps") { _, _ ->
                val uri = Uri.parse("geo:${loc.latitude},${loc.longitude}?q=${loc.latitude},${loc.longitude}(GPS%20Camera%20location)")
                startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri).setPackage("com.google.android.apps.maps"))
            }
            .setNegativeButton("Close", null).create()
        mapView.onCreate(null)
        mapView.getMapAsync(OnMapReadyCallback { map: GoogleMap ->
            val point = LatLng(loc.latitude, loc.longitude)
            map.addMarker(MarkerOptions().position(point).title("Your GPS location").snippet(addressText))
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(point, 16f))
            map.uiSettings.isZoomControlsEnabled = true
        })
        dialog.setOnDismissListener { mapView.onPause(); mapView.onDestroy() }
        dialog.show()
        mapView.onResume()
    }

    private fun stampImage(source: File, loc: Location?): File {
        val bitmap = BitmapFactory.decodeFile(source.absolutePath) ?: throw IllegalStateException("Image could not be decoded")
        val result = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        bitmap.recycle()
        val canvas = Canvas(result)
        val width = result.width.toFloat(); val height = result.height.toFloat()
        val lines = mutableListOf("GPS CAMERA PRO  •  ${stampDate()}")
        if (loc != null) {
            lines += "Lat ${"%.6f".format(Locale.US, loc.latitude)}  Lon ${"%.6f".format(Locale.US, loc.longitude)}"
            lines += "Accuracy ±${loc.accuracy.toInt()} m  •  ${addressText.take(100)}"
            if (loc.hasAltitude()) lines += "Altitude ${"%.1f".format(Locale.US, loc.altitude)} m"
        } else lines += "GPS location unavailable - not location verified"
        val textSize = (width * 0.024f).coerceIn(22f, 48f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setShadowLayer(textSize * 0.08f, 0f, 1f, Color.BLACK)
        }
        val lineHeight = textSize * 1.5f; val pad = textSize * 0.6f
        val boxHeight = lineHeight * lines.size + pad * 2
        val top = height - boxHeight
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(205, 8, 18, 25) }
        canvas.drawRect(RectF(0f, top, width, height), bg)
        lines.forEachIndexed { i, line ->
            paint.color = when {
                i == 0 -> Color.rgb(90, 235, 157)
                i == 1 && loc != null -> Color.rgb(100, 210, 255)
                i == 2 && loc != null -> Color.rgb(255, 211, 110)
                else -> Color.WHITE
            }
            canvas.drawText(line, pad, top + pad + textSize + i * lineHeight, paint)
        }
        val out = File(cacheDir, "stamped_${System.currentTimeMillis()}.jpg")
        FileOutputStream(out).use { result.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        result.recycle()
        if (loc != null) {
            val exif = ExifInterface(out.absolutePath)
            exif.setLatLong(loc.latitude, loc.longitude)
            exif.setAttribute(ExifInterface.TAG_DATETIME, SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).format(Date()))
            exif.setAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION, "GPS Camera Pro; accuracy=${loc.accuracy}m; $addressText")
            exif.saveAttributes()
        }
        return out
    }

    private fun saveToGallery(file: File): Boolean {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "GPS_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/GPS Camera")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        return try {
            contentResolver.openOutputStream(uri)?.use { output -> file.inputStream().use { it.copyTo(output) } }
            values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0)
            contentResolver.update(uri, values, null, null)
            true
        } catch (_: Exception) { contentResolver.delete(uri, null, null); false }
    }

    private fun stampDate() = SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.getDefault()).format(Date())
    private fun hasPermission(permission: String) = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    override fun onResume() { super.onResume() }

    override fun onDestroy() {
        super.onDestroy()
        try { locationManager.removeUpdates(locationListener) } catch (_: Exception) { }
        activeRecording?.stop()
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
    }
}
