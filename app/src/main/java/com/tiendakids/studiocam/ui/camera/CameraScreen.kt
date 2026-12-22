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
import android.view.OrientationEventListener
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
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.StayCurrentLandscape
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tiendakids.studiocam.R
import com.tiendakids.studiocam.domain.camera.CameraCaptureOrientation
import com.tiendakids.studiocam.domain.camera.CameraOrientationMapper
import com.tiendakids.studiocam.domain.camera.OrientationLockMode
import com.tiendakids.studiocam.domain.imaging.ExifOrientationMath
import com.tiendakids.studiocam.imaging.GalleryBitmapLoader
import kotlinx.coroutines.launch
import com.tiendakids.studiocam.ui.theme.LocalStudioColors
import kotlinx.coroutines.delay
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class CameraScreenCallbacks(
    val activePresetName: String,
    val onPhotoReady: (Bitmap) -> Unit,
    val onBackToStyles: () -> Unit,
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

private data class CameraActionButtonModel(
    val icon: ImageVector,
    val label: String,
    val active: Boolean = false,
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

    val scope = rememberCoroutineScope()
    val galleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            GalleryBitmapLoader.loadUpright(context, uri)?.let(callbacks.onPhotoReady)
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
    val haptic = LocalHapticFeedback.current
    val studioColors = LocalStudioColors.current
    val workerExecutor = remember { Executors.newSingleThreadExecutor() }
    val shutterSound = remember { MediaActionSound().apply { load(MediaActionSound.SHUTTER_CLICK) } }

    var sensorOrientation by remember { mutableStateOf(CameraCaptureOrientation.PORTRAIT) }
    var orientationLock by remember { mutableStateOf(OrientationLockMode.AUTO) }
    val activeOrientation = CameraOrientationMapper.effectiveOrientation(sensorOrientation, orientationLock)

    DisposableEffect(context) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                val resolved = CameraOrientationMapper.resolveFromSensor(orientation, sensorOrientation)
                if (resolved != sensorOrientation) {
                    sensorOrientation = resolved
                }
            }
        }
        if (listener.canDetectOrientation()) {
            listener.enable()
        }
        onDispose {
            listener.disable()
        }
    }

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
    var frozenFrame by remember { mutableStateOf<Bitmap?>(null) }
    var flashVisible by remember { mutableStateOf(false) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }

    val flashAlpha by animateFloatAsState(
        targetValue = if (flashVisible) 0.90f else 0f,
        animationSpec = tween(durationMillis = 140),
        label = "shutterFlash",
    )
    val uiIconRotation by animateFloatAsState(
        targetValue = activeOrientation.uiIconDegrees,
        animationSpec = tween(durationMillis = 220),
        label = "cameraIconRotation",
    )

    LaunchedEffect(imageCapture, activeOrientation) {
        imageCapture?.targetRotation = activeOrientation.surfaceRotation
    }

    LaunchedEffect(flashVisible) {
        if (flashVisible) {
            delay(110L)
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
            .background(Color(0xFF0E1016))
            .pointerInput(boundCamera, previewViewRef, capturing) {
                detectTapGestures { offset ->
                    if (capturing) return@detectTapGestures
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
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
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

        // INSTANT FREEZE-FRAME: Screen freezes at <10ms on shutter tap so live preview NEVER keeps moving!
        val frozen = frozenFrame
        if (frozen != null) {
            Image(
                bitmap = frozen.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x550E1016)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = Color(0xE614151D),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(22.dp))
                        Text(
                            text = stringResource(R.string.camera_captured_freeze),
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        } else {
            CornerBracketsViewfinder(focusPoint = focusPoint)
        }

        if (flashAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = flashAlpha)),
            )
        }

        // Modern floating top bar
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = Color(0xCC14151D),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !capturing, onClick = callbacks.onBackToStyles),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.camera_btn_styles),
                            tint = Color.White,
                        )
                    }
                }

                Surface(
                    color = Color(0xE6FFFFFF),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = 8.dp),
                ) {
                    Text(
                        text = callbacks.activePresetName,
                        color = Color(0xFF14151D),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }

                val orientationIcon = when (orientationLock) {
                    OrientationLockMode.AUTO ->
                        if (activeOrientation.isLandscape) Icons.Rounded.StayCurrentLandscape else Icons.Rounded.ScreenRotation
                    OrientationLockMode.LANDSCAPE -> Icons.Rounded.StayCurrentLandscape
                    OrientationLockMode.PORTRAIT -> Icons.Rounded.StayCurrentPortrait
                }
                val orientationDesc = when (orientationLock) {
                    OrientationLockMode.AUTO -> stringResource(R.string.camera_btn_orientation_auto)
                    OrientationLockMode.LANDSCAPE -> stringResource(R.string.camera_btn_orientation_landscape)
                    OrientationLockMode.PORTRAIT -> stringResource(R.string.camera_btn_orientation_portrait)
                }
                val orientationBg = if (orientationLock != OrientationLockMode.AUTO || activeOrientation.isLandscape) {
                    studioColors.accentCoral
                } else {
                    Color(0xCC14151D)
                }
                Surface(
                    color = orientationBg,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !capturing) {
                            orientationLock = orientationLock.next()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = orientationIcon,
                            contentDescription = orientationDesc,
                            tint = Color.White,
                            modifier = Modifier.graphicsLayer { rotationZ = uiIconRotation },
                        )
                    }
                }
            }

            val orientationBadgeText = when {
                orientationLock == OrientationLockMode.LANDSCAPE -> stringResource(R.string.camera_badge_landscape_locked)
                orientationLock == OrientationLockMode.PORTRAIT -> stringResource(R.string.camera_badge_portrait_locked)
                activeOrientation.isLandscape -> stringResource(R.string.camera_badge_landscape)
                else -> null
            }
            if (orientationBadgeText != null && !capturing) {
                Surface(
                    color = Color(0xCC14151D),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Text(
                        text = orientationBadgeText,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }

            if (isLowLight && !capturing) {
                Surface(
                    color = Color(0xE6E06319),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            torchEnabled = true
                            boundCamera?.cameraControl?.enableTorch(true)
                        },
                ) {
                    Text(
                        text = stringResource(R.string.camera_tip_low_light),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }
        }

        // Modern sleek studio shutter deck
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            shadowElevation = 16.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CameraDeckAction(
                    model = CameraActionButtonModel(
                        icon = Icons.Rounded.PhotoLibrary,
                        label = stringResource(R.string.camera_btn_gallery),
                        onClick = onPickFromGallery,
                    ),
                    modifier = Modifier.weight(1f),
                )

                // Modern double-ring camera shutter button
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(4.dp, studioColors.accentCoral),
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !capturing) {
                            val capture = imageCapture ?: return@clickable
                            if (capturing) return@clickable
                            capturing = true
                            capture.targetRotation = activeOrientation.surfaceRotation
                            frozenFrame = previewViewRef?.bitmap
                            flashVisible = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            runCatching { shutterSound.play(MediaActionSound.SHUTTER_CLICK) }

                            takePhotoOffMainThread(
                                request = CapturePhotoRequest(
                                    imageCapture = capture,
                                    workerExecutor = workerExecutor,
                                    onCaptured = { bmp ->
                                        capturing = false
                                        frozenFrame = null
                                        callbacks.onPhotoReady(bmp)
                                    },
                                    onError = {
                                        capturing = false
                                        frozenFrame = null
                                    },
                                ),
                            )
                        },
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(6.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(studioColors.accentCoral, CircleShape),
                        )
                    }
                }

                CameraDeckAction(
                    model = CameraActionButtonModel(
                        icon = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        label = stringResource(
                            if (torchEnabled) R.string.camera_btn_flash_on else R.string.camera_btn_flash_off,
                        ),
                        active = torchEnabled,
                        onClick = {
                            val next = !torchEnabled
                            torchEnabled = next
                            boundCamera?.cameraControl?.enableTorch(next)
                        },
                    ),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CornerBracketsViewfinder(focusPoint: Offset?) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val side = minOf(size.width * 0.78f, size.height * 0.46f)
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f - size.height * 0.05f
        val right = left + side
        val bottom = top + side
        val len = 54f
        val stroke = 7f
        val col = Color(0xD9FFFFFF)

        // Top-left
        drawLine(col, Offset(left, top), Offset(left + len, top), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(col, Offset(left, top), Offset(left, top + len), strokeWidth = stroke, cap = StrokeCap.Round)
        // Top-right
        drawLine(col, Offset(right, top), Offset(right - len, top), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(col, Offset(right, top), Offset(right, top + len), strokeWidth = stroke, cap = StrokeCap.Round)
        // Bottom-left
        drawLine(col, Offset(left, bottom), Offset(left + len, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(col, Offset(left, bottom), Offset(left, bottom - len), strokeWidth = stroke, cap = StrokeCap.Round)
        // Bottom-right
        drawLine(col, Offset(right, bottom), Offset(right - len, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(col, Offset(right, bottom), Offset(right, bottom - len), strokeWidth = stroke, cap = StrokeCap.Round)

        if (focusPoint != null) {
            drawCircle(
                color = Color(0xFFFFD166),
                radius = 46f,
                center = focusPoint,
                style = Stroke(width = 4.5f),
            )
        }
    }
}

@Composable
private fun CameraDeckAction(
    model: CameraActionButtonModel,
    modifier: Modifier = Modifier,
) {
    val studioColors = LocalStudioColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = model.onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        Surface(
            color = if (model.active) studioColors.accentCoral else studioColors.softInputFill,
            shape = CircleShape,
            modifier = Modifier.size(50.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = model.icon,
                    contentDescription = model.label,
                    tint = if (model.active) Color.White else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = model.label,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PermissionPrompt(onRequest: () -> Unit) {
    val studioColors = LocalStudioColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(32.dp),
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
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = studioColors.accentCoral,
                contentColor = Color.White,
            ),
            modifier = Modifier.padding(top = 20.dp).heightIn(min = 54.dp),
        ) {
            Text(stringResource(R.string.camera_permission_button), style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun bindSmoothCamera(context: android.content.Context, request: CameraBindRequest) {
    val mainExecutor = ContextCompat.getMainExecutor(context)
    val providerFuture = ProcessCameraProvider.getInstance(context)
    providerFuture.addListener({
        val provider = providerFuture.get()
        val extensionsFuture = ExtensionsManager.getInstanceAsync(context, provider)
        extensionsFuture.addListener({
            val extensions = runCatching { extensionsFuture.get() }.getOrNull()
            bindCameraWithBestQuality(provider, extensions, request)
        }, mainExecutor)
    }, mainExecutor)
}

private fun bindCameraWithBestQuality(
    provider: ProcessCameraProvider,
    extensions: ExtensionsManager?,
    request: CameraBindRequest,
) {
    val baseSelector = CameraSelector.DEFAULT_BACK_CAMERA
    val chosenExtension = listOf(ExtensionMode.HDR, ExtensionMode.AUTO).firstOrNull { mode ->
        extensions?.isExtensionAvailable(baseSelector, mode) == true
    }
    val selector = if (chosenExtension != null && extensions != null) {
        extensions.getExtensionEnabledCameraSelector(baseSelector, chosenExtension)
    } else {
        baseSelector
    }
    val includeAnalysis = chosenExtension == null ||
        extensions?.isImageAnalysisSupported(baseSelector, chosenExtension) == true

    val preview = Preview.Builder().build().apply {
        surfaceProvider = request.previewView.surfaceProvider
    }
    val highResSelector = ResolutionSelector.Builder()
        .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
        .build()
    val capture = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
        .setResolutionSelector(highResSelector)
        .setJpegQuality(98)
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
    val camera = runCatching {
        if (includeAnalysis) {
            provider.bindToLifecycle(request.lifecycleOwner, selector, preview, capture, analysis)
        } else {
            provider.bindToLifecycle(request.lifecycleOwner, selector, preview, capture)
        }
    }.getOrElse {
        provider.unbindAll()
        provider.bindToLifecycle(request.lifecycleOwner, baseSelector, preview, capture, analysis)
    }
    request.onBound(camera, capture)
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
                val bitmap = decodeAndRotateBounded(image, maxSidePx = GalleryBitmapLoader.DEFAULT_MAX_SIDE_PX)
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
    val sample = ExifOrientationMath.computeSafeSampleSize(bounds.outWidth, bounds.outHeight, maxSidePx)

    val decoded = BitmapFactory.decodeByteArray(
        bytes,
        0,
        bytes.size,
        BitmapFactory.Options().apply { inSampleSize = sample },
    ) ?: return null

    val rotation = image.imageInfo.rotationDegrees
    val oriented = if (rotation == 0) {
        decoded
    } else {
        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        decoded.recycle()
        rotated
    }
    return GalleryBitmapLoader.scaleDownIfNeeded(oriented, maxSidePx)
}
