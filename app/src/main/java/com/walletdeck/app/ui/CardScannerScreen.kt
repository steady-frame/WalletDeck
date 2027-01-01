package com.walletdeck.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.walletdeck.app.data.CardScannerProcessor
import com.walletdeck.app.data.CardTemplateEntity
import com.walletdeck.app.data.CardType
import com.walletdeck.app.data.ExtractedCardPalette
import com.walletdeck.app.data.ImageStorage
import com.walletdeck.app.data.PrivacyBrushMode
import com.walletdeck.app.data.PrivacyStroke
import com.walletdeck.app.ui.theme.WalletColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.min

private enum class ScannerStage {
    CAPTURE,
    CORNERS,
    PRIVACY_EDIT
}

data class CardScanResult(
    val cardImageFileName: String,
    val cardType: CardType,
    val backGradientStartArgb: Int,
    val backGradientEndArgb: Int,
    val accentColorArgb: Int,
    val savedTemplateName: String? = null
)

@Composable
fun CardScannerScreen(
    initialCardType: CardType = CardType.TRANSIT,
    onCancel: () -> Unit,
    onSaveTemplate: (CardTemplateEntity) -> Unit,
    onComplete: (CardScanResult) -> Unit,
    onLaunchingExternalPicker: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var stage by remember { mutableStateOf(ScannerStage.CAPTURE) }
    var isProcessing by remember { mutableStateOf(false) }

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var corners by remember { mutableStateOf(defaultCardCorners(1f)) }

    var rectifiedBaseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var privacyPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var privacyStrokes by remember { mutableStateOf<List<PrivacyStroke>>(emptyList()) }
    var extractedPalette by remember { mutableStateOf<ExtractedCardPalette?>(null) }

    var selectedCardType by remember { mutableStateOf(initialCardType) }
    var saveToTemplateLibrary by remember { mutableStateOf(true) }
    var templateName by remember { mutableStateOf("") }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            onToast("未授予相机权限，仍可直接从相册导入卡片照片进行拉平矫正")
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessing = true
                val decoded = ImageStorage.decodeUriForScanning(context, uri)
                isProcessing = false
                if (decoded != null) {
                    sourceBitmap = decoded
                    corners = defaultCardCorners(decoded.width.toFloat() / decoded.height.toFloat())
                    stage = ScannerStage.CORNERS
                } else {
                    onToast("照片读取失败，请换一张图片重试")
                }
            }
        }
    }

    val handleBack: () -> Unit = {
        when (stage) {
            ScannerStage.CAPTURE -> onCancel()
            ScannerStage.CORNERS -> stage = ScannerStage.CAPTURE
            ScannerStage.PRIVACY_EDIT -> stage = ScannerStage.CORNERS
        }
    }

    BackHandler(onBack = handleBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when (stage) {
            ScannerStage.CAPTURE -> {
                CameraCaptureStage(
                    hasCameraPermission = hasCameraPermission,
                    onRequestPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    onPickFromGallery = {
                        onLaunchingExternalPicker()
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onPhotoCaptured = { bitmap ->
                        sourceBitmap = bitmap
                        corners = defaultCardCorners(bitmap.width.toFloat() / bitmap.height.toFloat())
                        stage = ScannerStage.CORNERS
                    },
                    onBack = onCancel,
                    onToast = onToast
                )
            }

            ScannerStage.CORNERS -> {
                val bmp = sourceBitmap
                if (bmp != null) {
                    CornerPerspectiveStage(
                        bitmap = bmp,
                        corners = corners,
                        onUpdateCorners = { corners = it },
                        onResetCorners = {
                            corners = defaultCardCorners(bmp.width.toFloat() / bmp.height.toFloat())
                        },
                        onRetake = { stage = ScannerStage.CAPTURE },
                        onConfirmRectify = {
                            scope.launch {
                                isProcessing = true
                                val warped = CardScannerProcessor.perspectiveWarpAndRoundCorners(
                                    source = bmp,
                                    normalizedCorners = corners
                                )
                                val palette = CardScannerProcessor.extractPalette(warped)
                                rectifiedBaseBitmap = warped
                                privacyPreviewBitmap = warped
                                privacyStrokes = emptyList()
                                extractedPalette = palette
                                isProcessing = false
                                stage = ScannerStage.PRIVACY_EDIT
                            }
                        }
                    )
                }
            }

            ScannerStage.PRIVACY_EDIT -> {
                val baseBmp = rectifiedBaseBitmap
                val previewBmp = privacyPreviewBitmap
                val palette = extractedPalette
                if (baseBmp != null && previewBmp != null && palette != null) {
                    PrivacyAndTemplateStage(
                        baseBitmap = baseBmp,
                        previewBitmap = previewBmp,
                        strokes = privacyStrokes,
                        palette = palette,
                        selectedCardType = selectedCardType,
                        saveToTemplateLibrary = saveToTemplateLibrary,
                        templateName = templateName,
                        onSelectCardType = { selectedCardType = it },
                        onToggleSaveTemplate = { saveToTemplateLibrary = it },
                        onTemplateNameChange = { templateName = it },
                        onAddStroke = { newStroke ->
                            val updated = privacyStrokes + newStroke
                            privacyStrokes = updated
                            scope.launch {
                                privacyPreviewBitmap = CardScannerProcessor.bakePrivacyStrokes(baseBmp, updated)
                            }
                        },
                        onUndoStroke = {
                            if (privacyStrokes.isNotEmpty()) {
                                val updated = privacyStrokes.dropLast(1)
                                privacyStrokes = updated
                                scope.launch {
                                    privacyPreviewBitmap = CardScannerProcessor.bakePrivacyStrokes(baseBmp, updated)
                                }
                            }
                        },
                        onClearStrokes = {
                            if (privacyStrokes.isNotEmpty()) {
                                privacyStrokes = emptyList()
                                privacyPreviewBitmap = baseBmp
                            }
                        },
                        onBackToCorners = { stage = ScannerStage.CORNERS },
                        onApplyResult = {
                            scope.launch {
                                isProcessing = true
                                val finalBitmap = CardScannerProcessor.bakePrivacyStrokes(baseBmp, privacyStrokes)
                                val finalPalette = CardScannerProcessor.extractPalette(finalBitmap)
                                val cardFileName = ImageStorage.saveBitmapAsCardWebP(context, finalBitmap)

                                var savedName: String? = null
                                if (saveToTemplateLibrary) {
                                    val tplFileName = ImageStorage.saveBitmapAsTemplateWebP(context, finalBitmap)
                                    val finalTplName = templateName.trim().ifBlank {
                                        "${selectedCardType.displayName}模板"
                                    }
                                    savedName = finalTplName
                                    onSaveTemplate(
                                        CardTemplateEntity(
                                            name = finalTplName,
                                            cardType = selectedCardType.name,
                                            imageFileName = tplFileName,
                                            backGradientStartArgb = finalPalette.backStartArgb,
                                            backGradientEndArgb = finalPalette.backEndArgb,
                                            accentColorArgb = finalPalette.accentArgb
                                        )
                                    )
                                }

                                isProcessing = false
                                onComplete(
                                    CardScanResult(
                                        cardImageFileName = cardFileName,
                                        cardType = selectedCardType,
                                        backGradientStartArgb = finalPalette.backStartArgb,
                                        backGradientEndArgb = finalPalette.backEndArgb,
                                        accentColorArgb = finalPalette.accentArgb,
                                        savedTemplateName = savedName
                                    )
                                )
                            }
                        }
                    )
                }
            }
        }

        if (isProcessing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = WalletColors.SurfaceElevated,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = WalletColors.Primary, modifier = Modifier.size(30.dp))
                        Text("本地离线处理中…", color = WalletColors.TextPrimary, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/**
 * 步骤 1：CameraX 取景框拍照（中央 1.586:1 实体卡参考框）+ 相册导入
 */
@Composable
private fun CameraCaptureStage(
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    onPickFromGallery: () -> Unit,
    onPhotoCaptured: (Bitmap) -> Unit,
    onBack: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { cameraProviderRef?.unbindAll() }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (hasCameraPermission) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val providerFuture = ProcessCameraProvider.getInstance(ctx)
                    providerFuture.addListener(
                        {
                            runCatching {
                                val provider = providerFuture.get()
                                cameraProviderRef = provider
                                val preview = Preview.Builder().build().also {
                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                }
                                val capture = ImageCapture.Builder()
                                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                    .build()
                                provider.unbindAll()
                                val camera = provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    capture
                                )
                                imageCapture = capture
                                boundCamera = camera
                            }.onFailure {
                                onToast("相机初始化失败，可直接从相册选择实体卡照片")
                            }
                        },
                        ContextCompat.getMainExecutor(ctx)
                    )
                    previewView
                }
            )

            // 1.586:1 标准实体卡透明取景参考框遮罩
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            ) {
                drawRect(color = Color.Black.copy(alpha = 0.60f))

                val frameWidth = size.width * 0.86f
                val frameHeight = frameWidth / ImageStorage.CARD_ASPECT_RATIO
                val left = (size.width - frameWidth) / 2f
                val top = (size.height - frameHeight) / 2f - 28.dp.toPx()
                val corner = 18.dp.toPx()

                // 挖空透明取景窗
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(left, top),
                    size = Size(frameWidth, frameHeight),
                    cornerRadius = CornerRadius(corner, corner),
                    blendMode = BlendMode.Clear
                )

                // 细边框
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.45f),
                    topLeft = Offset(left, top),
                    size = Size(frameWidth, frameHeight),
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = 1.2.dp.toPx())
                )

                // 四角亮青色 L 形对齐角标
                val bracketLen = 24.dp.toPx()
                val bracketStroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                val accent = Color(0xFF38BDF8)

                // 左上
                drawLine(accent, Offset(left, top + bracketLen), Offset(left, top + 6f), bracketStroke.width, StrokeCap.Round)
                drawLine(accent, Offset(left + 6f, top), Offset(left + bracketLen, top), bracketStroke.width, StrokeCap.Round)
                // 右上
                drawLine(accent, Offset(left + frameWidth - bracketLen, top), Offset(left + frameWidth - 6f, top), bracketStroke.width, StrokeCap.Round)
                drawLine(accent, Offset(left + frameWidth, top + 6f), Offset(left + frameWidth, top + bracketLen), bracketStroke.width, StrokeCap.Round)
                // 右下
                drawLine(accent, Offset(left + frameWidth, top + frameHeight - bracketLen), Offset(left + frameWidth, top + frameHeight - 6f), bracketStroke.width, StrokeCap.Round)
                drawLine(accent, Offset(left + frameWidth - 6f, top + frameHeight), Offset(left + frameWidth - bracketLen, top + frameHeight), bracketStroke.width, StrokeCap.Round)
                // 左下
                drawLine(accent, Offset(left + bracketLen, top + frameHeight), Offset(left + 6f, top + frameHeight), bracketStroke.width, StrokeCap.Round)
                drawLine(accent, Offset(left, top + frameHeight - 6f), Offset(left, top + frameHeight - bracketLen), bracketStroke.width, StrokeCap.Round)
            }
        } else {
            // 未授权相机权限时的友好引导页（可直接相册选图）
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(WalletColors.Background)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    tint = WalletColors.Primary,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "需要相机权限以拍摄实体卡",
                    color = WalletColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "所有图像仅在本机离线透视矫正与打码，绝不上传网络。你也可以直接从相册选图。",
                    color = WalletColors.TextSecondary,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = onRequestPermission) {
                        Text("授权相机")
                    }
                    OutlinedButton(onClick = onPickFromGallery) {
                        Text("从相册选图")
                    }
                }
            }
        }

        // 顶部返回与标题
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = Color.White
                )
            }

            Surface(
                color = Color.Black.copy(alpha = 0.50f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = "对齐 1.586:1 取景框 · 支持倾斜后拉平",
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.size(48.dp))
        }

        // 底部操作栏：相册导入 / 快门拍照 / 闪光灯
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 26.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onPickFromGallery,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = "相册选图",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text("相册选图", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
            }

            // 快门按钮
            Surface(
                onClick = {
                    val capture = imageCapture ?: return@Surface
                    if (isCapturing) return@Surface
                    isCapturing = true
                    capture.takePicture(
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                scope.launch {
                                    val bitmap = withContext(Dispatchers.Default) {
                                        try {
                                            CardScannerProcessor.decodeImageProxy(image)
                                        } finally {
                                            image.close()
                                        }
                                    }
                                    isCapturing = false
                                    if (bitmap != null) {
                                        onPhotoCaptured(bitmap)
                                    } else {
                                        onToast("拍照解析失败，请重试")
                                    }
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                isCapturing = false
                                onToast("拍照失败：${exception.message ?: "请重试"}")
                            }
                        }
                    )
                },
                enabled = hasCameraPermission && imageCapture != null && !isCapturing,
                shape = CircleShape,
                color = Color.White,
                border = BorderStroke(4.dp, Color.White.copy(alpha = 0.45f)),
                modifier = Modifier.size(74.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isCapturing) {
                        CircularProgressIndicator(
                            color = WalletColors.Background,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(26.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .border(2.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
                        )
                    }
                }
            }

            // 闪光灯开关
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = {
                        val next = !torchEnabled
                        torchEnabled = next
                        boundCamera?.cameraControl?.enableTorch(next)
                    },
                    enabled = boundCamera?.cameraInfo?.hasFlashUnit() == true,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(
                            if (torchEnabled) WalletColors.GoldAccent.copy(alpha = 0.28f)
                            else Color.Black.copy(alpha = 0.55f)
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                ) {
                    Icon(
                        imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = "补光灯",
                        tint = if (torchEnabled) WalletColors.GoldAccent else Color.White
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (torchEnabled) "补光开" else "补光关",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp
                )
            }
        }
    }
}

/**
 * 步骤 2：四角拖拽透视拉平（Matrix.setPolyToPoly，免 OpenCV）
 */
@Composable
private fun CornerPerspectiveStage(
    bitmap: Bitmap,
    corners: List<Offset>,
    onUpdateCorners: (List<Offset>) -> Unit,
    onResetCorners: () -> Unit,
    onRetake: () -> Unit,
    onConfirmRectify: () -> Unit
) {
    val density = LocalDensity.current
    var activeCornerIndex by remember { mutableIntStateOf(-1) }
    val latestCornersState = remember { mutableStateOf(corners) }
    latestCornersState.value = corners

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WalletColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 顶部栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onRetake) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "重拍", tint = WalletColors.TextPrimary)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("拖拽四角对齐实体卡边缘", color = WalletColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("原生透视矫正为 1.586:1 标准卡面并自动裁切圆角", color = WalletColors.TextSecondary, fontSize = 11.sp)
            }
            IconButton(onClick = onResetCorners) {
                Icon(Icons.Rounded.Refresh, contentDescription = "重置四角", tint = WalletColors.TextPrimary)
            }
        }

        // 可拖拽四角画布区
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            val containerW = with(density) { maxWidth.toPx() }
            val containerH = with(density) { maxHeight.toPx() }
            val bmpW = bitmap.width.toFloat().coerceAtLeast(1f)
            val bmpH = bitmap.height.toFloat().coerceAtLeast(1f)
            val scale = min(containerW / bmpW, containerH / bmpH)
            val drawW = bmpW * scale
            val drawH = bmpH * scale
            val imgLeft = (containerW - drawW) / 2f
            val imgTop = (containerH - drawH) / 2f

            val hitRadiusPx = with(density) { 48.dp.toPx() }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(drawW, drawH, imgLeft, imgTop) {
                        detectDragGestures(
                            onDragStart = { touch ->
                                val cur = latestCornersState.value
                                var bestIdx = -1
                                var bestDist = Float.MAX_VALUE
                                cur.forEachIndexed { idx, norm ->
                                    val px = imgLeft + norm.x * drawW
                                    val py = imgTop + norm.y * drawH
                                    val dist = hypot((touch.x - px).toDouble(), (touch.y - py).toDouble()).toFloat()
                                    if (dist < hitRadiusPx && dist < bestDist) {
                                        bestDist = dist
                                        bestIdx = idx
                                    }
                                }
                                activeCornerIndex = bestIdx
                            },
                            onDragEnd = { activeCornerIndex = -1 },
                            onDragCancel = { activeCornerIndex = -1 },
                            onDrag = { change, dragAmount ->
                                val idx = activeCornerIndex
                                if (idx in 0..3) {
                                    change.consume()
                                    val cur = latestCornersState.value.toMutableList()
                                    val old = cur[idx]
                                    val nx = (old.x + dragAmount.x / drawW).coerceIn(0.01f, 0.99f)
                                    val ny = (old.y + dragAmount.y / drawH).coerceIn(0.01f, 0.99f)
                                    cur[idx] = Offset(nx, ny)
                                    latestCornersState.value = cur
                                    onUpdateCorners(cur)
                                }
                            }
                        )
                    }
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "待矫正卡面",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                // 四边形选区、透视辅助网格与 4 个手柄
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pts = corners.map { norm ->
                        Offset(imgLeft + norm.x * drawW, imgTop + norm.y * drawH)
                    }
                    val quadPath = Path().apply {
                        moveTo(pts[0].x, pts[0].y)
                        lineTo(pts[1].x, pts[1].y)
                        lineTo(pts[2].x, pts[2].y)
                        lineTo(pts[3].x, pts[3].y)
                        close()
                    }
                    drawPath(path = quadPath, color = Color(0xFF38BDF8).copy(alpha = 0.14f))

                    // 3x3 内部透视参考线
                    val gridColor = Color.White.copy(alpha = 0.35f)
                    for (t in listOf(1f / 3f, 2f / 3f)) {
                        val topPt = lerpOffset(pts[0], pts[1], t)
                        val bottomPt = lerpOffset(pts[3], pts[2], t)
                        drawLine(gridColor, topPt, bottomPt, strokeWidth = 1.dp.toPx())

                        val leftPt = lerpOffset(pts[0], pts[3], t)
                        val rightPt = lerpOffset(pts[1], pts[2], t)
                        drawLine(gridColor, leftPt, rightPt, strokeWidth = 1.dp.toPx())
                    }

                    // 选区亮边
                    drawPath(
                        path = quadPath,
                        color = Color(0xFF38BDF8),
                        style = Stroke(width = 2.4.dp.toPx(), join = StrokeJoin.Round)
                    )

                    // 4 个可拖拽手柄
                    pts.forEachIndexed { idx, pt ->
                        val isActive = idx == activeCornerIndex
                        val outerR = if (isActive) 18.dp.toPx() else 13.dp.toPx()
                        drawCircle(
                            color = if (isActive) Color(0xFF38BDF8) else Color.White,
                            radius = outerR,
                            center = pt
                        )
                        drawCircle(
                            color = Color(0xFF0A0C10),
                            radius = outerR - 3.dp.toPx(),
                            center = pt
                        )
                        drawCircle(
                            color = if (isActive) Color(0xFF38BDF8) else Color.White,
                            radius = 4.dp.toPx(),
                            center = pt
                        )
                    }
                }
            }
        }

        // 底部确认拉平按钮
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onRetake,
                modifier = Modifier.weight(0.9f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("重新拍摄")
            }
            Button(
                onClick = onConfirmRectify,
                modifier = Modifier.weight(1.6f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("拉平矫正 (1.586:1)", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/**
 * 步骤 3：隐私涂抹/马赛克打码画笔 + Palette 自动提取配色预览 + 一键存入个人模板库
 */
@Composable
private fun PrivacyAndTemplateStage(
    baseBitmap: Bitmap,
    previewBitmap: Bitmap,
    strokes: List<PrivacyStroke>,
    palette: ExtractedCardPalette,
    selectedCardType: CardType,
    saveToTemplateLibrary: Boolean,
    templateName: String,
    onSelectCardType: (CardType) -> Unit,
    onToggleSaveTemplate: (Boolean) -> Unit,
    onTemplateNameChange: (String) -> Unit,
    onAddStroke: (PrivacyStroke) -> Unit,
    onUndoStroke: () -> Unit,
    onClearStrokes: () -> Unit,
    onBackToCorners: () -> Unit,
    onApplyResult: () -> Unit
) {
    var brushMode by remember { mutableStateOf(PrivacyBrushMode.MOSAIC) }
    var brushWidthFraction by remember { mutableFloatStateOf(0.085f) }
    var activeStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var activeSmearColor by remember { mutableIntStateOf(0xFF1E293B.toInt()) }

    val latestBrushMode = remember { mutableStateOf(brushMode) }
    latestBrushMode.value = brushMode
    val latestBrushWidth = remember { mutableFloatStateOf(brushWidthFraction) }
    latestBrushWidth.floatValue = brushWidthFraction

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WalletColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 顶部栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackToCorners) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回微调四角", tint = WalletColors.TextPrimary)
            }
            Text("隐私打码与模板保存", color = WalletColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Button(
                onClick = onApplyResult,
                shape = RoundedCornerShape(999.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("使用卡面", fontWeight = FontWeight.SemiBold)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 可直接在卡面涂抹打码的交互区
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(ImageStorage.CARD_ASPECT_RATIO)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                        .pointerInput(baseBitmap) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    val norm = Offset(
                                        (start.x / w).coerceIn(0f, 1f),
                                        (start.y / h).coerceIn(0f, 1f)
                                    )
                                    activeSmearColor = CardScannerProcessor.sampleColorAt(baseBitmap, norm)
                                    activeStrokePoints = listOf(norm)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    val norm = Offset(
                                        (change.position.x / w).coerceIn(0f, 1f),
                                        (change.position.y / h).coerceIn(0f, 1f)
                                    )
                                    activeStrokePoints = activeStrokePoints + norm
                                },
                                onDragEnd = {
                                    if (activeStrokePoints.isNotEmpty()) {
                                        onAddStroke(
                                            PrivacyStroke(
                                                points = activeStrokePoints,
                                                brushWidthFraction = latestBrushWidth.floatValue,
                                                mode = latestBrushMode.value,
                                                smearColorArgb = activeSmearColor
                                            )
                                        )
                                    }
                                    activeStrokePoints = emptyList()
                                },
                                onDragCancel = { activeStrokePoints = emptyList() }
                            )
                        }
                ) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "矫正后卡面",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // 手指拖动时的实时笔迹预览
                    if (activeStrokePoints.isNotEmpty()) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeW = (brushWidthFraction * size.height).coerceAtLeast(14f)
                            val path = Path().apply {
                                val first = activeStrokePoints.first()
                                moveTo(first.x * size.width, first.y * size.height)
                                for (i in 1 until activeStrokePoints.size) {
                                    val pt = activeStrokePoints[i]
                                    lineTo(pt.x * size.width, pt.y * size.height)
                                }
                            }
                            val previewColor = if (brushMode == PrivacyBrushMode.MOSAIC) {
                                Color.White.copy(alpha = 0.55f)
                            } else {
                                Color(activeSmearColor).copy(alpha = 0.90f)
                            }
                            drawPath(
                                path = path,
                                color = previewColor,
                                style = Stroke(
                                    width = strokeW,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }
                Text(
                    text = "可直接在上方卡面滑动涂抹，遮盖完整卡号、姓名或条码（可选）",
                    color = WalletColors.TextMuted,
                    fontSize = 11.sp
                )
            }

            // 打码画笔工具条
            Surface(
                color = WalletColors.Surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, WalletColors.SurfaceBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = brushMode == PrivacyBrushMode.MOSAIC,
                                onClick = { brushMode = PrivacyBrushMode.MOSAIC },
                                leadingIcon = {
                                    Icon(Icons.Rounded.GridOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("马赛克", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WalletColors.Primary.copy(alpha = 0.22f),
                                    selectedLabelColor = WalletColors.Primary
                                )
                            )
                            FilterChip(
                                selected = brushMode == PrivacyBrushMode.SMEAR,
                                onClick = { brushMode = PrivacyBrushMode.SMEAR },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("同色涂抹", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WalletColors.Primary.copy(alpha = 0.22f),
                                    selectedLabelColor = WalletColors.Primary
                                )
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = onUndoStroke,
                                enabled = strokes.isNotEmpty(),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                                    contentDescription = "撤销一笔",
                                    tint = if (strokes.isNotEmpty()) WalletColors.TextPrimary else WalletColors.TextMuted
                                )
                            }
                            IconButton(
                                onClick = onClearStrokes,
                                enabled = strokes.isNotEmpty(),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "清空打码",
                                    tint = if (strokes.isNotEmpty()) WalletColors.Danger else WalletColors.TextMuted
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("画笔粗细", color = WalletColors.TextSecondary, fontSize = 12.sp)
                        Slider(
                            value = brushWidthFraction,
                            onValueChange = { brushWidthFraction = it },
                            valueRange = 0.045f..0.16f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Palette 自动提取卡面主色预览条
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(palette.accentArgb).copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(palette.backStartArgb), Color(palette.backEndArgb))
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "已自动提取卡面主色（Palette）",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "背面渐变背景与文字强调色将自动与此卡面风格统一",
                            color = Color(palette.accentArgb),
                            fontSize = 11.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ColorDot(Color(palette.backStartArgb))
                        ColorDot(Color(palette.backEndArgb))
                        ColorDot(Color(palette.accentArgb))
                    }
                }
            }

            // 卡片分类选择 + 存入我的模板库开关
            Surface(
                color = WalletColors.Surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, WalletColors.SurfaceBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("卡片分类", color = WalletColors.TextSecondary, fontSize = 12.sp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CardType.entries.forEach { type ->
                            FilterChip(
                                selected = selectedCardType == type,
                                onClick = { onSelectCardType(type) },
                                label = { Text(type.displayName, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WalletColors.OfflineGreen.copy(alpha = 0.22f),
                                    selectedLabelColor = WalletColors.OfflineGreen
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("同时存入我的模板库", color = WalletColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("压缩为轻量 WebP 存入本地私有目录，后续新增同类卡可一键复用", color = WalletColors.TextSecondary, fontSize = 11.sp)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = saveToTemplateLibrary,
                            onCheckedChange = onToggleSaveTemplate
                        )
                    }

                    AnimatedVisibility(visible = saveToTemplateLibrary) {
                        OutlinedTextField(
                            value = templateName,
                            onValueChange = onTemplateNameChange,
                            label = { Text("模板名称（可选）", fontSize = 12.sp) },
                            placeholder = { Text("例如：岭南通、中石化加油卡、山姆会员卡", color = WalletColors.TextMuted, fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 底部快捷确认按钮
            Button(
                onClick = onApplyResult,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("保存并启用纯图卡面", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ColorDot(color: Color) {
    Box(
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape)
    )
}

/**
 * 根据原图宽高比初始化居中的 1.586:1 四角坐标（顺时针：左上、右上、右下、左下）。
 */
private fun defaultCardCorners(imageAspectRatio: Float): List<Offset> {
    val safeRatio = imageAspectRatio.coerceIn(0.4f, 2.5f)
    val cardRatio = ImageStorage.CARD_ASPECT_RATIO

    val boxW: Float
    val boxH: Float
    if (safeRatio >= cardRatio) {
        boxH = 0.72f
        boxW = (boxH * cardRatio / safeRatio).coerceIn(0.35f, 0.86f)
    } else {
        boxW = 0.84f
        boxH = (boxW * safeRatio / cardRatio).coerceIn(0.28f, 0.78f)
    }
    val left = (1f - boxW) / 2f
    val top = (1f - boxH) / 2f
    return listOf(
        Offset(left, top),
        Offset(left + boxW, top),
        Offset(left + boxW, top + boxH),
        Offset(left, top + boxH)
    )
}

private fun lerpOffset(a: Offset, b: Offset, t: Float): Offset =
    Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
