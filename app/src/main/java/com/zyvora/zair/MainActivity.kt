package com.zyvora.zair

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.*
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import java.util.concurrent.Executors
import kotlin.math.hypot

class MainActivity : ComponentActivity() {
    companion object {
        init { System.loadLibrary("zair_core") }
    }

    private external fun nativeNormalizeBrushSize(value: Float): Float
    private external fun nativeSmoothCoordinate(previous: Float, current: Float, alpha: Float): Float
    private var lastSmoothX = Float.NaN
    private var lastSmoothY = Float.NaN

    private var cameraProvider: ProcessCameraProvider? = null
    private var analyzerExecutor = Executors.newSingleThreadExecutor()
    private var landmarker: HandLandmarker? = null
    private var surface: DrawSurface? = null
    private var status by mutableStateOf("برای شروع، اجازه دوربین را بده")
    private var cameraReady by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ZairScreen() }
    }

    @Composable private fun ZairScreen() {
        val context = LocalContext.current
        var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; if (it) startCamera() }
        var selectedColor by remember { mutableIntStateOf(Color.Cyan.value.toLong().toInt()) }
        var brush by remember { mutableIntStateOf(9) }
        val colors = listOf(0xFF58D9FF.toInt(), 0xFFFF5C8A.toInt(), 0xFFFFD166.toInt(), 0xFF7CFF9B.toInt(), 0xFFFFFFFF.toInt())
        Surface(Modifier.fillMaxSize(), color = Color(0xFF080D19)) {
            Column(Modifier.fillMaxSize().padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).background(Color(0xFF142544), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        Text("Z", color = Color(0xFF58D9FF), fontSize = 27.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("ZAIR", color = Color.White, fontSize = 20.sp)
                        Text("AIR GESTURE DRAWING", color = Color(0xFF58D9FF), fontSize = 10.sp, letterSpacing = 2.sp)
                    }
                    Text("● LIVE", color = if (cameraReady) Color(0xFF7CFF9B) else Color.Gray, fontSize = 12.sp)
                }
                Spacer(Modifier.height(14.dp))
                Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF101A2D), RoundedCornerShape(22.dp))) {
                    AndroidView(factory = { ctx ->
                        PreviewView(ctx).also { preview ->
                            previewRef = preview
                            preview.scaleType = PreviewView.ScaleType.FILL_CENTER
                            preview.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            preview.tag = "zair_preview"
                            if (granted) startCamera(preview)
                        }
                    }, modifier = Modifier.fillMaxSize())
                    AndroidView(factory = { ctx -> DrawSurface(ctx).also { surface = it } }, modifier = Modifier.fillMaxSize())
                    if (!granted) {
                        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.CameraAlt, null, tint = Color(0xFF58D9FF), modifier = Modifier.size(42.dp))
                            Spacer(Modifier.height(10.dp))
                            Text("دوربین برای تشخیص دست لازم است", color = Color.White)
                            Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("فعال‌سازی دوربین") }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(status, color = Color(0xFFB7C7E5), fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { surface?.undo() }) { Icon(Icons.Default.Undo, "Undo", tint = Color.White) }
                    IconButton(onClick = { surface?.clear() }) { Icon(Icons.Default.DeleteOutline, "Clear", tint = Color.White) }
                    IconButton(onClick = { saveDrawing() }) { Icon(Icons.Default.SaveAlt, "Save PNG", tint = Color(0xFF58D9FF)) }
                    Spacer(Modifier.weight(1f))
                    colors.forEach { c ->
                        IconButton(onClick = { selectedColor = c; surface?.paintColor = c }) {
                            Box(Modifier.size(22.dp).background(Color(c), RoundedCornerShape(50)))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("ضخامت", color = Color.White, fontSize = 12.sp)
                    Slider(value = brush.toFloat(), onValueChange = { brush = nativeNormalizeBrushSize(it).toInt().coerceIn(1, 64); surface?.strokeWidth = brush.toFloat() }, valueRange = 3f..24f, modifier = Modifier.weight(1f))
                    Text("$brush", color = Color(0xFF58D9FF), fontSize = 12.sp)
                }
                Text("☝ یک انگشت: نقاشی     ✌ دو انگشت: پاک‌کن     👌 OK: توقف/انتخاب     👍 شست بالا: Undo", color = Color(0xFF899BB9), fontSize = 10.sp)
            }
        }
        LaunchedEffect(granted) { if (granted) startCamera() }
    }

    private fun startCamera(target: PreviewView? = null) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            cameraProvider = provider
            val previewView = target ?: findPreview()
            if (previewView == null) return@addListener
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            try {
                if (landmarker == null) {
                    val options = HandLandmarker.HandLandmarkerOptions.builder()
                        .setBaseOptions(BaseOptions.builder().setModelAssetPath("hand_landmarker.task").build())
                        .setRunningMode(RunningMode.VIDEO).setNumHands(1).build()
                    landmarker = HandLandmarker.createFromOptions(this, options)
                }
                analysis.setAnalyzer(analyzerExecutor) { image ->
                    try {
                        val bmp = image.toBitmap()
                        val mp = BitmapImageBuilder(bmp).build()
                        val result = landmarker?.detectForVideo(mp, System.currentTimeMillis())
                        if (result != null) processHand(result, bmp.width, bmp.height)
                        bmp.recycle()
                    } catch (_: Exception) { } finally { image.close() }
                }
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
                runOnUiThread { cameraReady = true; status = "دستت را مقابل دوربین نگه دار" }
            } catch (e: Exception) { runOnUiThread { status = "خطای دوربین: ${e.message}" } }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun findPreview(): PreviewView? {
        // The PreviewView is retained by the Compose AndroidView factory.
        return previewRef
    }
    private var previewRef: PreviewView? = null

    private fun processHand(result: HandLandmarkerResult, width: Int, height: Int) {
        val hand = result.landmarks().firstOrNull() ?: return
        fun p(i: Int) = hand[i]
        val indexUp = p(8).y() < p(6).y()
        val middleUp = p(12).y() < p(10).y()
        val ringUp = p(16).y() < p(14).y()
        val pinkyUp = p(20).y() < p(18).y()
        val thumbUp = p(4).y() < p(3).y()
        val pinch = hypot((p(4).x()-p(8).x()).toDouble(), (p(4).y()-p(8).y()).toDouble()) < 0.055
        val x = (1f - p(8).x()) * width
        val y = p(8).y() * height
        val filteredX = if (lastSmoothX.isNaN()) x else nativeSmoothCoordinate(lastSmoothX, x, 0.42f)
        val filteredY = if (lastSmoothY.isNaN()) y else nativeSmoothCoordinate(lastSmoothY, y, 0.42f)
        when {
            pinch -> { surface?.endStroke(); status = "👌 حالت انتخاب" }
            thumbUp && !indexUp && !middleUp && !ringUp -> { surface?.undo(); status = "👍 بازگشت انجام شد" }
            indexUp && middleUp -> { surface?.eraseAt(x,y); status = "✌ پاک‌کن" }
            indexUp -> { lastSmoothX = filteredX; lastSmoothY = filteredY; surface?.drawAt(filteredX,filteredY); status = "☝ در حال نقاشی" }
            else -> { surface?.endStroke(); lastSmoothX = Float.NaN; lastSmoothY = Float.NaN }
        }
    }

    private fun saveDrawing() {
        val bmp = surface?.exportBitmap() ?: return
        val values = ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, "ZAIR-${System.currentTimeMillis()}.png"); put(MediaStore.Images.Media.MIME_TYPE, "image/png"); put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ZAIR") }
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        status = if (uri != null) "تصویر در گالری ذخیره شد" else "ذخیره تصویر ناموفق بود"
    }

    override fun onDestroy() { super.onDestroy(); cameraProvider?.unbindAll(); landmarker?.close(); analyzerExecutor.shutdown() }
}

private class DrawSurface(context: android.content.Context) : View(context) {
    private data class Stroke(val points: MutableList<PointF>, val color: Int, val width: Float, val erase: Boolean)
    private val strokes = mutableListOf<Stroke>()
    private var current: Stroke? = null
    var paintColor: Int = 0xFF58D9FF.toInt()
    var strokeWidth: Float = 9f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    fun drawAt(x: Float, y: Float) { if (current == null || current?.erase == true) { current = Stroke(mutableListOf(), paintColor, strokeWidth, false); strokes.add(current!!) }; current!!.points.add(PointF(x,y)); postInvalidate() }
    fun eraseAt(x: Float, y: Float) { if (current == null || !current!!.erase) { current = Stroke(mutableListOf(), android.graphics.Color.TRANSPARENT, 34f, true); strokes.add(current!!) }; current!!.points.add(PointF(x,y)); postInvalidate() }
    fun endStroke() { current = null }
    fun undo() { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex); current = null; invalidate() }
    fun clear() { strokes.clear(); current = null; invalidate() }
    override fun onDraw(canvas: Canvas) { super.onDraw(canvas); drawAll(canvas, width.toFloat(), height.toFloat(), false) }
    private fun drawAll(canvas: Canvas, w: Float, h: Float, normalized: Boolean) {
        strokes.forEach { s ->
            if (s.points.isEmpty()) return@forEach
            paint.color = if (s.erase) android.graphics.Color.TRANSPARENT else s.color
            paint.strokeWidth = s.width
            paint.xfermode = if (s.erase) PorterDuffXfermode(PorterDuff.Mode.CLEAR) else null
            val path = Path()
            s.points.forEachIndexed { i, pt -> val x=if(normalized)pt.x*w else pt.x; val y=if(normalized)pt.y*h else pt.y; if(i==0)path.moveTo(x,y) else path.lineTo(x,y) }
            if (s.points.size == 1) { val pt=s.points[0]; canvas.drawPoint(if(normalized)pt.x*w else pt.x, if(normalized)pt.y*h else pt.y, paint) } else canvas.drawPath(path, paint)
        }
        paint.xfermode = null
    }
    fun exportBitmap(): Bitmap { val b=Bitmap.createBitmap(width.coerceAtLeast(1),height.coerceAtLeast(1),Bitmap.Config.ARGB_8888); val c=Canvas(b); c.drawColor(android.graphics.Color.WHITE); drawAll(c,width.toFloat(),height.toFloat(),false); return b }
}
