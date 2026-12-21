package com.tiendakids.studiocam.ui.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tiendakids.studiocam.domain.level.AccelerometerSample
import com.tiendakids.studiocam.domain.level.FlatLayLevelEvaluator
import com.tiendakids.studiocam.domain.level.FlatLayLevelState
import com.tiendakids.studiocam.domain.level.LevelHint

data class CameraScreenCallbacks(
    val onPhotoReady: (Bitmap) -> Unit,
    val onOpenSettings: () -> Unit,
)

private data class TopBarUiModel(
    val hdrActive: Boolean,
    val levelState: FlatLayLevelState,
    val onOpenSettings: () -> Unit,
)

private data class BottomControlsUiModel(
    val exposureFraction: Float,
    val onExposureChange: (Float) -> Unit,
    val capturing: Boolean,
    val onPickFromGallery: () -> Unit,
    val onShutterClick: () -> Unit,
)

private data class CameraBindRequest(
    val previewView: PreviewView,
    val lifecycleOwner: LifecycleOwner,
    val onBound: (Camera, ImageCapture, Boolean) -> Unit,
)

private data class CapturePhotoRequest(
    val imageCapture: ImageCapture,
    val onCaptured: (Bitmap) -> Unit,
    val onError: () -> Unit,
)

@Composable
fun CameraScreen(callbacks: CameraScreenCallbacks) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasCameraPermission = granted }

    val galleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)?.let(callbacks.onPhotoReady)
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (!hasCameraPermission) {
        PermissionPrompt(onRequest = { permissionLauncher.launch(Manifest.permission.CAMERA) })
        return
    }

    CameraCaptureContent(
        callbacks = callbacks,
        onPickFromGallery = { galleryPicker.launch("image/*") },
    )
}

@Composable
private fun CameraCaptureContent(
    callbacks: CameraScreenCallbacks,
    onPickFromGallery: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val levelState = rememberFlatLayLevelState(context)

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var hdrActive by remember { mutableStateOf(false) }
    var exposureFraction by remember { mutableFloatStateOf(0.5f) }
    var capturing by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
                bindHighQualityCamera(
                    context = ctx,
                    request = CameraBindRequest(
                        previewView = previewView,
                        lifecycleOwner = lifecycleOwner,
                        onBound = { camera, capture, isHdr ->
                            boundCamera = camera
                            imageCapture = capture
                            hdrActive = isHdr
                        },
                    ),
                )
                previewView
            },
        )

        GridAndLevelOverlay(levelState = levelState)

        TopCameraBar(
            model = TopBarUiModel(
                hdrActive = hdrActive,
                levelState = levelState,
                onOpenSettings = callbacks.onOpenSettings,
            ),
            modifier = Modifier.align(Alignment.TopCenter),
        )

        BottomCameraControls(
            model = BottomControlsUiModel(
                exposureFraction = exposureFraction,
                onExposureChange = { value ->
                    exposureFraction = value
                    applyExposure(boundCamera, value)
                },
                capturing = capturing,
                onPickFromGallery = onPickFromGallery,
                onShutterClick = {
                    val capture = imageCapture ?: return@BottomControlsUiModel
                    capturing = true
                    takeMaxQualityPhoto(
                        context = context,
                        request = CapturePhotoRequest(
                            imageCapture = capture,
                            onCaptured = { bmp ->
                                capturing = false
                                callbacks.onPhotoReady(bmp)
                            },
                            onError = { capturing = false },
                        ),
                    )
                },
            ),
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun TopCameraBar(
    model: TopBarUiModel,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            color = if (model.levelState.isLevel) Color(0xCC2E7D32) else Color(0x99000000),
            shape = RoundedCornerShape(20.dp),
        ) {
            val label = when (model.levelState.hint) {
                LevelHint.LEVEL_LOCKED -> "Nivelado ✓"
                LevelHint.NOT_POINTING_DOWN -> "Apunta hacia abajo"
                else -> "Alinea el celular"
            }
            val suffix = if (model.hdrActive) " • HDR" else ""
            Text(
                text = "$label$suffix",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }

        IconButton(
            onClick = model.onOpenSettings,
            modifier = Modifier.background(Color(0x99000000), CircleShape),
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Ajustes de la tienda",
                tint = Color.White,
            )
        }
    }
}

@Composable
private fun GridAndLevelOverlay(levelState: FlatLayLevelState) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val gridColor = Color(0x55FFFFFF)
        val thirdW = size.width / 3f
        val thirdH = size.height / 3f
        drawLine(gridColor, Offset(thirdW, 0f), Offset(thirdW, size.height), strokeWidth = 1.5f)
        drawLine(gridColor, Offset(thirdW * 2, 0f), Offset(thirdW * 2, size.height), strokeWidth = 1.5f)
        drawLine(gridColor, Offset(0f, thirdH), Offset(size.width, thirdH), strokeWidth = 1.5f)
        drawLine(gridColor, Offset(0f, thirdH * 2), Offset(size.width, thirdH * 2), strokeWidth = 1.5f)

        val center = Offset(size.width / 2f, size.height / 2f)
        val indicatorColor = if (levelState.isLevel) Color(0xFF66BB6A) else Color(0xCCFFFFFF)
        drawCircle(color = indicatorColor, radius = 26f, center = center, style = Stroke(width = 3f))

        val offsetX = (levelState.tiltXDegrees * 3.2f).coerceIn(-60f, 60f)
        val offsetY = (levelState.tiltYDegrees * 3.2f).coerceIn(-60f, 60f)
        drawCircle(
            color = indicatorColor,
            radius = 10f,
            center = Offset(center.x + offsetX, center.y + offsetY),
        )
    }
}

@Composable
private fun BottomCameraControls(
    model: BottomControlsUiModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0x99000000))
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "Luz", color = Color.White, style = MaterialTheme.typography.labelMedium)
            Slider(
                value = model.exposureFraction,
                onValueChange = model.onExposureChange,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = model.onPickFromGallery, modifier = Modifier.size(52.dp)) {
                Icon(
                    imageVector = Icons.Default.PhotoLibrary,
                    contentDescription = "Elegir de galería",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp),
                )
            }

            IconButton(
                onClick = model.onShutterClick,
                enabled = !model.capturing,
                modifier = Modifier
                    .size(76.dp)
                    .background(Color.White, CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = "Tomar foto",
                    tint = Color(0xFF2B2623),
                    modifier = Modifier.size(36.dp),
                )
            }

            Box(modifier = Modifier.size(52.dp))
        }
    }
}

@Composable
private fun PermissionPrompt(onRequest: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Necesitamos permiso de cámara para sacar fotos de tus prendas en máxima calidad.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Button(onClick = onRequest, modifier = Modifier.padding(top = 16.dp)) {
            Text("Permitir cámara")
        }
    }
}

@Composable
private fun rememberFlatLayLevelState(context: Context): FlatLayLevelState {
    var state by remember {
        mutableStateOf(
            FlatLayLevelState(0f, 0f, false, LevelHint.NOT_POINTING_DOWN),
        )
    }

    DisposableEffect(context) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                state = FlatLayLevelEvaluator.evaluate(
                    AccelerometerSample(event.values[0], event.values[1], event.values[2]),
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose { manager.unregisterListener(listener) }
    }
    return state
}

private fun bindHighQualityCamera(context: Context, request: CameraBindRequest) {
    val executor = ContextCompat.getMainExecutor(context)
    val providerFuture = ProcessCameraProvider.getInstance(context)
    providerFuture.addListener({
        val provider = providerFuture.get()
        val extensionsFuture = ExtensionsManager.getInstanceAsync(context, provider)
        extensionsFuture.addListener({
            val extensions = extensionsFuture.get()
            val baseSelector = CameraSelector.DEFAULT_BACK_CAMERA
            val supportsHdr = extensions.isExtensionAvailable(baseSelector, ExtensionMode.HDR)
            val selector = if (supportsHdr) {
                extensions.getExtensionEnabledCameraSelector(baseSelector, ExtensionMode.HDR)
            } else {
                baseSelector
            }

            val preview = Preview.Builder().build().apply {
                surfaceProvider = request.previewView.surfaceProvider
            }
            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setJpegQuality(98)
                .build()

            provider.unbindAll()
            val camera = provider.bindToLifecycle(request.lifecycleOwner, selector, preview, capture)
            request.onBound(camera, capture, supportsHdr)
        }, executor)
    }, executor)
}

private fun applyExposure(camera: Camera?, fraction: Float) {
    val state = camera?.cameraInfo?.exposureState ?: return
    if (!state.isExposureCompensationSupported) return
    val range = state.exposureCompensationRange
    val target = range.lower + ((range.upper - range.lower) * fraction).toInt()
    camera.cameraControl.setExposureCompensationIndex(target)
}

private fun takeMaxQualityPhoto(context: Context, request: CapturePhotoRequest) {
    request.imageCapture.takePicture(
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val bitmap = imageProxyToRotatedBitmap(image)
                image.close()
                if (bitmap != null) request.onCaptured(bitmap) else request.onError()
            }

            override fun onError(exception: ImageCaptureException) {
                request.onError()
            }
        },
    )
}

private fun imageProxyToRotatedBitmap(image: ImageProxy): Bitmap? {
    val buffer = image.planes.firstOrNull()?.buffer ?: return null
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val rotation = image.imageInfo.rotationDegrees
    if (rotation == 0) return decoded

    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    decoded.recycle()
    return rotated
}
