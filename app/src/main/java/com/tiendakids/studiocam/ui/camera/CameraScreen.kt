package com.tiendakids.studiocam.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaActionSound
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tiendakids.studiocam.R
import kotlinx.coroutines.delay
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class CameraScreenCallbacks(
    val activePresetName: String,
    val onPhotoReady: (Bitmap) -> Unit,
    val onBackToStyles: () -> Unit,
)

private data class BottomControlsUiModel(
    val torchEnabled: Boolean,
    val onToggleTorch: () -> Unit,
    val capturing: Boolean,
    val onBackToStyles: () -> Unit,
    val onPickFromGallery: () -> Unit,
    val onShutterClick: () -> Unit,
)

private data class CameraBindRequest(
    val previewView: PreviewView,
    val lifecycleOwner: LifecycleOwner,
    val analysisExecutor: ExecutorService,
    val onLumaMeasured: (Float) -> Unit,
    val onBound: (Camera, ImageCapture) -> Unit,
)

private data class CapturePhotoRequest(
    val imageCapture: ImageCapture,
    val workerExecutor: ExecutorService,
    val onCaptured: (Bitmap) -> Unit,
    val onError: () -> Unit,
)

private data class LabeledCameraAction(
    val icon: ImageVector,
    val label: String,
    val highlighted: Boolean = false,
    val onClick: () -> Unit,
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
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val workerExecutor = remember { Executors.newSingleThreadExecutor() }
    val shutterSound = remember { MediaActionSound().apply { load(MediaActionSound.SHUTTER_CLICK) } }

    DisposableEffect(Unit) {
        onDispose {
            workerExecutor.shutdown()
            shutterSound.release()
        }
    }

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var averageLuma by remember { mutableFloatStateOf(130f) }
    var torchEnabled by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    var flashVisible by remember { mutableStateOf(false) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }

    val flashAlpha by animateFloatAsState(
        targetValue = if (flashVisible) 0.85f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "shutterFlash",
    )

    LaunchedEffect(flashVisible) {
        if (flashVisible) {
            delay(130L)
            flashVisible = false
        }
    }

    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(900L)
            focusPoint = null
        }
    }

    val isLowLight = averageLuma < 68f && !torchEnabled

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(boundCamera, previewViewRef) {
                detectTapGestures { offset ->
                    focusPoint = offset
                    val preview = previewViewRef ?: return@detectTapGestures
                    val camera = boundCamera ?: return@detectTapGestures
                    val meteringPoint = preview.meteringPointFactory.createPoint(offset.x, offset.y)
                    val action = FocusMeteringAction.Builder(meteringPoint)
                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                        .build()
                    camera.cameraControl.startFocusAndMetering(action)
                }
            },
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
                previewViewRef = previewView
                bindSmoothCamera(
                    context = ctx,
                    request = CameraBindRequest(
                        previewView = previewView,
                        lifecycleOwner = lifecycleOwner,
                        analysisExecutor = workerExecutor,
                        onLumaMeasured = { luma -> averageLuma = luma },
                        onBound = { camera, capture ->
                            boundCamera = camera
                            imageCapture = capture
                        },
                    ),
                )
                previewView
            },
        )

        SimpleFramingOverlay(focusPoint = focusPoint)

        // Instant white shutter flash overlay for unmistakable capture feedback
        if (flashAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = flashAlpha)),
            )
        }

        TopCalmHint(
            presetName = callbacks.activePresetName,
            isLowLight = isLowLight,
            capturing = capturing,
            onTurnOnTorch = {
                torchEnabled = true
                boundCamera?.cameraControl?.enableTorch(true)
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )

        BottomCameraControls(
            model = BottomControlsUiModel(
                torchEnabled = torchEnabled,
                onToggleTorch = {
                    val next = !torchEnabled
                    torchEnabled = next
                    boundCamera?.cameraControl?.enableTorch(next)
                },
                capturing = capturing,
                onBackToStyles = callbacks.onBackToStyles,
                onPickFromGallery = onPickFromGallery,
                onShutterClick = {
                    val capture = imageCapture ?: return@BottomControlsUiModel
                    if (capturing) return@BottomControlsUiModel
                    capturing = true
                    flashVisible = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    runCatching { shutterSound.play(MediaActionSound.SHUTTER_CLICK) }

                    takePhotoOffMainThread(
                        request = CapturePhotoRequest(
                            imageCapture = capture,
                            workerExecutor = workerExecutor,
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
private fun TopCalmHint(
    presetName: String,
    isLowLight: Boolean,
    capturing: Boolean,
    onTurnOnTorch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            color = Color(0xB31F1B18),
            shape = RoundedCornerShape(14.dp),
        ) {
            Text(
                text = presetName,
                color = Color(0xFFFAF6EE),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }

        val bgColor = when {
            capturing -> Color(0xE6258A4E)
            isLowLight -> Color(0xE6C65102)
            else -> Color(0xB31F1B18)
        }
        val text = when {
            capturing -> stringResource(R.string.camera_taking_photo)
            isLowLight -> stringResource(R.string.camera_tip_low_light)
            else -> stringResource(R.string.camera_tip_ready)
        }

        Surface(
            color = bgColor,
            shape = RoundedCornerShape(18.dp),
            modifier = if (isLowLight && !capturing) Modifier.clickable(onClick = onTurnOnTorch) else Modifier,
        ) {
            Text(
                text = text,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun SimpleFramingOverlay(focusPoint: Offset?) {
    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val side = minOf(size.width * 0.80f, size.height * 0.50f)
            val left = (size.width - side) / 2f
            val top = (size.height - side) / 2f - size.height * 0.04f

            drawRoundRect(
                color = Color(0xAAFFFFFF),
                topLeft = Offset(left, top),
                size = Size(side, side),
                cornerRadius = CornerRadius(28f, 28f),
                style = Stroke(
                    width = 4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(20f, 16f), 0f),
                ),
            )

            if (focusPoint != null) {
                drawCircle(
                    color = Color(0xFFF8CB4E),
                    radius = 48f,
                    center = focusPoint,
                    style = Stroke(width = 4f),
                )
            }
        }

        Surface(
            color = Color(0x88000000),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 240.dp),
        ) {
            Text(
                text = stringResource(R.string.camera_guide_box),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun BottomCameraControls(
    model: BottomControlsUiModel,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xE01E1B18))
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CameraSideButton(
            LabeledCameraAction(
                icon = Icons.Default.GridView,
                label = stringResource(R.string.camera_btn_styles),
                onClick = model.onBackToStyles,
            ),
        )

        CameraSideButton(
            LabeledCameraAction(
                icon = Icons.Default.PhotoLibrary,
                label = stringResource(R.string.camera_btn_gallery),
                onClick = model.onPickFromGallery,
            ),
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF258A4E),
                border = BorderStroke(4.dp, Color.White),
                modifier = Modifier
                    .size(84.dp)
                    .clickable(enabled = !model.capturing, onClick = model.onShutterClick),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (model.capturing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 4.dp,
                            modifier = Modifier.size(36.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = stringResource(R.string.camera_btn_shutter),
                            tint = Color.White,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = stringResource(
                    if (model.capturing) R.string.camera_taking_photo else R.string.camera_btn_shutter,
                ),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        CameraSideButton(
            LabeledCameraAction(
                icon = if (model.torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                label = stringResource(
                    if (model.torchEnabled) R.string.camera_btn_flash_on else R.string.camera_btn_flash_off,
                ),
                highlighted = model.torchEnabled,
                onClick = model.onToggleTorch,
            ),
        )
    }
}

@Composable
private fun CameraSideButton(action: LabeledCameraAction) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = action.onClick)
            .padding(6.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = if (action.highlighted) Color(0xFFF2DEC9) else Color(0x33FFFFFF),
            modifier = Modifier.size(54.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = action.label,
                    tint = if (action.highlighted) Color(0xFF2B2623) else Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = action.label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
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
            text = stringResource(R.string.camera_permission_message),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = onRequest,
            modifier = Modifier.padding(top = 20.dp).height(56.dp),
        ) {
            Text(stringResource(R.string.camera_permission_button), fontSize = 17.sp)
        }
    }
}

private fun bindSmoothCamera(context: android.content.Context, request: CameraBindRequest) {
    val mainExecutor = ContextCompat.getMainExecutor(context)
    val providerFuture = ProcessCameraProvider.getInstance(context)
    providerFuture.addListener({
        val provider = providerFuture.get()
        val preview = Preview.Builder().build().apply {
            surfaceProvider = request.previewView.surfaceProvider
        }
        // Zero-shutter-lag balanced capture: crisp quality with instant response (no 2.5s HDR freeze)
        val capture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setJpegQuality(95)
            .build()

        var lastMeasuredMs = 0L
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .apply {
                setAnalyzer(request.analysisExecutor) { proxy ->
                    val now = System.currentTimeMillis()
                    if (now - lastMeasuredMs >= 900L) {
                        lastMeasuredMs = now
                        val luma = computeAverageLuma(proxy)
                        Handler(Looper.getMainLooper()).post { request.onLumaMeasured(luma) }
                    }
                    proxy.close()
                }
            }

        provider.unbindAll()
        val camera = provider.bindToLifecycle(
            request.lifecycleOwner,
            CameraSelector.DEFAULT_BACK_CAMERA,
            preview,
            capture,
            analysis,
        )
        request.onBound(camera, capture)
    }, mainExecutor)
}

private fun computeAverageLuma(image: ImageProxy): Float {
    val buffer = image.planes.firstOrNull()?.buffer ?: return 128f
    val totalBytes = buffer.remaining()
    if (totalBytes == 0) return 128f
    val step = (totalBytes / 512).coerceAtLeast(1)
    var sum = 0L
    var count = 0
    var idx = 0
    while (idx < totalBytes) {
        sum += buffer.get(idx).toInt() and 0xFF
        count++
        idx += step
    }
    return if (count == 0) 128f else sum.toFloat() / count.toFloat()
}

private fun takePhotoOffMainThread(request: CapturePhotoRequest) {
    val mainHandler = Handler(Looper.getMainLooper())
    request.imageCapture.takePicture(
        request.workerExecutor,
        object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val bitmap = decodeAndRotateBounded(image, maxSidePx = 2048)
                image.close()
                mainHandler.post {
                    if (bitmap != null) request.onCaptured(bitmap) else request.onError()
                }
            }

            override fun onError(exception: ImageCaptureException) {
                mainHandler.post { request.onError() }
            }
        },
    )
}

private fun decodeAndRotateBounded(image: ImageProxy, maxSidePx: Int): Bitmap? {
    val buffer = image.planes.firstOrNull()?.buffer ?: return null
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSidePx) {
        sample *= 2
    }

    val decoded = BitmapFactory.decodeByteArray(
        bytes,
        0,
        bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample },
    ) ?: return null

    val rotation = image.imageInfo.rotationDegrees
    if (rotation == 0) return decoded

    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    decoded.recycle()
    return rotated
}
