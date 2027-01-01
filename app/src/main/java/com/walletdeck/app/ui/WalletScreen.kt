package com.walletdeck.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.walletdeck.app.data.CardEntity
import com.walletdeck.app.data.CardNetwork
import com.walletdeck.app.data.CardType
import com.walletdeck.app.data.ImageStorage
import com.walletdeck.app.ui.theme.WalletColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
    uiState: WalletUiState,
    toastMessage: String?,
    onClearToast: () -> Unit,
    onSelectNetwork: (CardNetwork?) -> Unit,
    onSelectCardType: (CardType?) -> Unit,
    onExpandCard: (Long) -> Unit,
    onCollapseCard: () -> Unit,
    onToggleFlip: (Long) -> Unit,
    onToggleSensitive: (Long) -> Unit,
    onScanCard: () -> Unit,
    onAddCard: () -> Unit,
    onEditCard: (CardEntity) -> Unit,
    onDeleteCard: (CardEntity) -> Unit,
    onMoveCard: (Long, Int) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onToggleScreenshotProtection: (Boolean) -> Unit,
    onExportBackup: (Uri, String) -> Unit,
    onImportBackup: (Uri, String, Boolean) -> Unit,
    onCopyMessage: (String) -> Unit,
    onLaunchingExternalPicker: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var pendingDeleteCard by remember { mutableStateOf<CardEntity?>(null) }
    var showReorderControls by remember { mutableStateOf(false) }

    // SAF 备份导出与导入状态
    var showExportPasswordDialog by remember { mutableStateOf(false) }
    var pendingExportPassphrase by remember { mutableStateOf("") }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }

    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null && pendingExportPassphrase.isNotBlank()) {
            onExportBackup(uri, pendingExportPassphrase)
        }
        pendingExportPassphrase = ""
    }

    val importDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
        }
    }

    LaunchedEffect(toastMessage) {
        if (!toastMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(toastMessage)
            onClearToast()
        }
    }

    LaunchedEffect(uiState.expandedCardId) {
        if (uiState.expandedCardId == null) {
            showReorderControls = false
        }
    }

    // 展开状态按返回键平滑收起卡叠
    BackHandler(enabled = uiState.expandedCardId != null) {
        onCollapseCard()
    }

    Scaffold(
        containerColor = WalletColors.Background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0E131D),
                            WalletColors.Background,
                            Color(0xFF07090D)
                        )
                    )
                )
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // 1. 顶部栏：WalletDeck + 纯离线标识 + 扫描实体卡 + 添加按钮 + 设置按钮
            WalletTopBar(
                cardCount = uiState.allCards.size,
                onScanClick = onScanCard,
                onAddClick = onAddCard,
                onSettingsClick = { showSettingsSheet = true },
                onOfflineBadgeClick = {
                    onCopyMessage("100% 纯离线运行：无 INTERNET 权限，所有数据仅保存在本地加密空间")
                }
            )

            // 2. 水平滚动 Filter Chips（卡组织 + 卡类型）
            WalletFilterBar(
                selectedNetwork = uiState.selectedNetwork,
                selectedCardType = uiState.selectedCardType,
                onSelectNetwork = onSelectNetwork,
                onSelectCardType = onSelectCardType
            )

            // 3. Apple Wallet 卡叠核心视图
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (uiState.filteredCards.isEmpty()) {
                    EmptyWalletPlaceholder(
                        hasAnyCards = uiState.allCards.isNotEmpty(),
                        onScanCard = onScanCard,
                        onAddCard = onAddCard,
                        onResetFilters = {
                            onSelectNetwork(null)
                            onSelectCardType(null)
                        }
                    )
                } else {
                    AppleWalletCardStack(
                        cards = uiState.filteredCards,
                        allCards = uiState.allCards,
                        expandedCardId = uiState.expandedCardId,
                        flippedCardIds = uiState.flippedCardIds,
                        revealedCardIds = uiState.revealedCardIds,
                        showReorderControls = showReorderControls,
                        onExpandCard = onExpandCard,
                        onCollapseCard = onCollapseCard,
                        onToggleFlip = onToggleFlip,
                        onToggleSensitive = onToggleSensitive,
                        onEditCard = onEditCard,
                        onToggleReorder = { showReorderControls = !showReorderControls },
                        onMoveCard = onMoveCard,
                        onRequestDelete = { pendingDeleteCard = it },
                        onCopyMessage = onCopyMessage
                    )
                }

                if (uiState.isBusy) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = WalletColors.Primary)
                    }
                }
            }
        }
    }

    // 删除确认弹窗
    pendingDeleteCard?.let { cardToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCard = null },
            containerColor = WalletColors.SurfaceElevated,
            title = { Text("删除卡片", color = WalletColors.TextPrimary) },
            text = {
                Text(
                    "确定要删除「${cardToDelete.bankName} · ${cardToDelete.alias}」吗？其自定义卡面图片也会一并从私有目录彻底清除。",
                    color = WalletColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCard(cardToDelete)
                        pendingDeleteCard = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WalletColors.Danger)
                ) {
                    Text("确认删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCard = null }) {
                    Text("取消")
                }
            }
        )
    }

    // 设置弹窗（生物识别、防截屏、SAF 加密导出/导入）
    if (showSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = sheetState,
            containerColor = WalletColors.Surface,
            contentColor = WalletColors.TextPrimary
        ) {
            SettingsSheetContent(
                biometricLockEnabled = uiState.biometricLockEnabled,
                screenshotProtectionEnabled = uiState.screenshotProtectionEnabled,
                cardCount = uiState.allCards.size,
                onToggleBiometric = onToggleBiometricLock,
                onToggleScreenshot = onToggleScreenshotProtection,
                onStartExport = {
                    showSettingsSheet = false
                    showExportPasswordDialog = true
                },
                onStartImport = {
                    showSettingsSheet = false
                    onLaunchingExternalPicker()
                    importDocumentLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                }
            )
        }
    }

    // 导出加密备份密码弹窗
    if (showExportPasswordDialog) {
        ExportPasswordDialog(
            onDismiss = { showExportPasswordDialog = false },
            onConfirm = { password ->
                showExportPasswordDialog = false
                pendingExportPassphrase = password
                val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                onLaunchingExternalPicker()
                exportDocumentLauncher.launch("WalletDeck_Backup_$dateStamp.wdbackup.json")
            }
        )
    }

    // 导入加密备份密码与模式弹窗
    pendingImportUri?.let { uri ->
        ImportPasswordDialog(
            onDismiss = { pendingImportUri = null },
            onConfirm = { password, replaceExisting ->
                pendingImportUri = null
                onImportBackup(uri, password, replaceExisting)
            }
        )
    }
}

@Composable
private fun WalletTopBar(
    cardCount: Int,
    onScanClick: () -> Unit,
    onAddClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onOfflineBadgeClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "WalletDeck",
                        style = MaterialTheme.typography.headlineMedium,
                        color = WalletColors.TextPrimary
                    )
                    Surface(
                        onClick = onOfflineBadgeClick,
                        color = WalletColors.OfflineGreenBg,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(0.8.dp, WalletColors.OfflineGreen.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = "纯离线",
                                tint = WalletColors.OfflineGreen,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "纯离线",
                                color = WalletColors.OfflineGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Text(
                    text = "共 $cardCount 张卡片 · 本地安全保管",
                    color = WalletColors.TextMuted,
                    fontSize = 12.sp
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onScanClick,
                shape = CircleShape,
                color = WalletColors.SurfaceElevated,
                border = BorderStroke(1.dp, WalletColors.Primary.copy(alpha = 0.45f)),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.CropFree,
                        contentDescription = "扫描实体卡",
                        tint = WalletColors.Primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Surface(
                onClick = onAddClick,
                shape = CircleShape,
                color = WalletColors.Primary,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "添加卡片",
                        tint = WalletColors.OnPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Surface(
                onClick = onSettingsClick,
                shape = CircleShape,
                color = WalletColors.SurfaceElevated,
                border = BorderStroke(1.dp, WalletColors.SurfaceBorder),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "设置",
                        tint = WalletColors.TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WalletFilterBar(
    selectedNetwork: CardNetwork?,
    selectedCardType: CardType?,
    onSelectNetwork: (CardNetwork?) -> Unit,
    onSelectCardType: (CardType?) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 卡组织筛选
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WalletFilterChip(
                label = "全部组织",
                selected = selectedNetwork == null,
                onClick = { onSelectNetwork(null) }
            )
            CardNetwork.entries.forEach { network ->
                WalletFilterChip(
                    label = network.displayName,
                    selected = selectedNetwork == network,
                    onClick = {
                        onSelectNetwork(if (selectedNetwork == network) null else network)
                    }
                )
            }
        }

        // 卡片类型筛选
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WalletFilterChip(
                label = "全部类型",
                selected = selectedCardType == null,
                onClick = { onSelectCardType(null) },
                isSecondaryRow = true
            )
            CardType.entries.forEach { type ->
                WalletFilterChip(
                    label = type.displayName,
                    selected = selectedCardType == type,
                    onClick = {
                        onSelectCardType(if (selectedCardType == type) null else type)
                    },
                    isSecondaryRow = true
                )
            }
        }
    }
}

@Composable
private fun WalletFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    isSecondaryRow: Boolean = false
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        },
        shape = RoundedCornerShape(999.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = WalletColors.Surface,
            labelColor = WalletColors.TextSecondary,
            selectedContainerColor = if (isSecondaryRow) {
                WalletColors.OfflineGreen.copy(alpha = 0.20f)
            } else {
                WalletColors.Primary.copy(alpha = 0.22f)
            },
            selectedLabelColor = if (isSecondaryRow) WalletColors.OfflineGreen else WalletColors.Primary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = WalletColors.SurfaceBorder,
            selectedBorderColor = if (isSecondaryRow) {
                WalletColors.OfflineGreen.copy(alpha = 0.55f)
            } else {
                WalletColors.Primary.copy(alpha = 0.60f)
            }
        ),
        modifier = Modifier.height(32.dp)
    )
}

/**
 * Apple Wallet 风格垂直层叠卡叠视图：
 * - 默认每张卡露出顶部约 1/3（34% 高度）
 * - 支持 120Hz 丝滑拖拽惯性滑动与顶部/底部弹性橡皮筋回弹（spring()）
 * - 点击任意卡片平滑上浮置顶展开，其余卡片沉底收起；下方滑出快捷操作栏（翻转、编辑、排序、删除）
 */
@Composable
private fun AppleWalletCardStack(
    cards: List<CardEntity>,
    allCards: List<CardEntity>,
    expandedCardId: Long?,
    flippedCardIds: Set<Long>,
    revealedCardIds: Set<Long>,
    showReorderControls: Boolean,
    onExpandCard: (Long) -> Unit,
    onCollapseCard: () -> Unit,
    onToggleFlip: (Long) -> Unit,
    onToggleSensitive: (Long) -> Unit,
    onEditCard: (CardEntity) -> Unit,
    onToggleReorder: () -> Unit,
    onMoveCard: (Long, Int) -> Unit,
    onRequestDelete: (CardEntity) -> Unit,
    onCopyMessage: (String) -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val flingDecay = rememberSplineBasedDecay<Float>()
    val scrollOffsetPx = remember { Animatable(0f) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        val viewportHeightPx = with(density) { maxHeight.toPx() }
        val cardWidthDp = maxWidth
        val cardHeightDp = cardWidthDp / ImageStorage.CARD_ASPECT_RATIO
        val cardHeightPx = with(density) { cardHeightDp.toPx() }
        // 每张卡默认露头约 1/3
        val peekHeightPx = cardHeightPx * 0.34f
        val topPaddingPx = with(density) { 10.dp.toPx() }
        val bottomPaddingPx = with(density) { 48.dp.toPx() }

        val totalStackHeightPx = if (cards.isEmpty()) {
            0f
        } else {
            topPaddingPx + cardHeightPx + (cards.size - 1) * peekHeightPx + bottomPaddingPx
        }
        val maxScrollPx = (totalStackHeightPx - viewportHeightPx).coerceAtLeast(0f)

        LaunchedEffect(maxScrollPx) {
            if (scrollOffsetPx.value > maxScrollPx) {
                scrollOffsetPx.animateTo(
                    targetValue = maxScrollPx,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        }

        val draggableState = rememberDraggableState { delta ->
            if (expandedCardId == null) {
                scope.launch {
                    val current = scrollOffsetPx.value
                    // 超出边界时施加阻尼，模拟真实橡皮筋弹性手感
                    val dampedDelta = if (current < 0f || current > maxScrollPx) {
                        delta * 0.32f
                    } else {
                        delta
                    }
                    scrollOffsetPx.snapTo(current - dampedDelta)
                }
            }
        }

        val expandedCard = cards.firstOrNull { it.id == expandedCardId }
        // 记忆最近一次展开的卡片 ID，确保收起动画期间也能顺滑滑回原位
        var lastFocusedCardId by remember { mutableStateOf<Long?>(null) }
        LaunchedEffect(expandedCardId) {
            if (expandedCardId != null) {
                lastFocusedCardId = expandedCardId
            }
        }
        val activeFocusId = expandedCardId ?: lastFocusedCardId

        val expandProgress by animateFloatAsState(
            targetValue = if (expandedCardId != null) 1f else 0f,
            animationSpec = spring(
                dampingRatio = 0.80f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "stack_expand_progress"
        )

        val collapsedNonExpanded = remember(cards, activeFocusId) {
            if (activeFocusId == null) emptyList() else cards.filter { it.id != activeFocusId }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Vertical,
                    enabled = expandedCardId == null,
                    onDragStopped = { velocity ->
                        scope.launch {
                            // 惯性滑动 + 越界弹簧回弹
                            scrollOffsetPx.animateDecay(
                                initialVelocity = -velocity,
                                animationSpec = flingDecay
                            )
                            val clamped = scrollOffsetPx.value.coerceIn(0f, maxScrollPx)
                            if (scrollOffsetPx.value != clamped) {
                                scrollOffsetPx.animateTo(
                                    targetValue = clamped,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    }
                )
        ) {
            // 展开状态下点击空白区域收起卡片
            if (expandedCard != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onCollapseCard
                        )
                )
            }

            // 渲染每一张层叠卡片：日常滑动零延迟 120Hz，展开/收起使用 spring() 插值平滑过渡
            cards.forEachIndexed { index, card ->
                key(card.id) {
                    val isFocused = activeFocusId == card.id
                    val isExpanded = expandedCardId == card.id
                    val isOtherCollapsed = activeFocusId != null && !isFocused
                    val dockIndex = if (isOtherCollapsed) {
                        collapsedNonExpanded.indexOfFirst { it.id == card.id }.coerceAtLeast(0)
                    } else {
                        0
                    }

                    // 越界弹性拉伸系数：顶部下拉时卡片微微扇形展开
                    val overscrollStretchPx = if (expandedCardId == null && scrollOffsetPx.value < 0f) {
                        (-scrollOffsetPx.value * 0.12f * index).coerceAtMost(with(density) { 42.dp.toPx() })
                    } else {
                        0f
                    }

                    val stackedYPx = topPaddingPx + index * peekHeightPx - scrollOffsetPx.value + overscrollStretchPx
                    val expandedModeYPx = if (isFocused) {
                        topPaddingPx
                    } else {
                        val dockStart = (viewportHeightPx - with(density) { 82.dp.toPx() })
                            .coerceAtLeast(cardHeightPx + with(density) { 170.dp.toPx() })
                        val dockStep = with(density) { 14.dp.toPx() }
                        dockStart + dockIndex.coerceAtMost(4) * dockStep
                    }

                    val currentYPx = stackedYPx + (expandedModeYPx - stackedYPx) * expandProgress

                    val targetScale = if (isFocused) {
                        1f
                    } else {
                        0.93f - (dockIndex.coerceAtMost(3) * 0.015f)
                    }
                    val currentScale = 1f + (targetScale - 1f) * expandProgress
                    val currentAlpha = if (isFocused) 1f else 1f - 0.28f * expandProgress

                    val elevation by animateDpAsState(
                        targetValue = when {
                            isExpanded -> 22.dp
                            expandedCardId != null -> 6.dp
                            else -> (8 + index.coerceAtMost(6)).dp
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "card_elevation_${card.id}"
                    )

                    val cardZIndex = when {
                        isFocused && expandProgress > 0.02f -> 100f
                        expandProgress > 0.02f -> 10f + dockIndex
                        else -> index.toFloat()
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(cardZIndex)
                            .offset { IntOffset(0, currentYPx.roundToInt()) }
                            .graphicsLayer {
                                scaleX = currentScale
                                scaleY = currentScale
                                alpha = currentAlpha
                            }
                    ) {
                        CardView(
                            card = card,
                            isFlipped = card.id in flippedCardIds,
                            isSensitiveVisible = card.id in revealedCardIds,
                            onToggleSensitiveVisible = { onToggleSensitive(card.id) },
                            onCopyMessage = onCopyMessage,
                            elevation = elevation,
                            onClick = {
                                when {
                                    expandedCardId == null -> onExpandCard(card.id)
                                    isExpanded -> onToggleFlip(card.id)
                                    else -> onCollapseCard()
                                }
                            }
                        )
                    }
                }
            }

            // 展开卡片下方滑出的快捷操作栏（翻转背面、编辑、排序、删除）
            AnimatedVisibility(
                visible = expandedCard != null,
                enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                    slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = spring(
                            dampingRatio = 0.80f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 3 }),
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(90f)
                    .padding(top = cardHeightDp + 24.dp)
            ) {
                expandedCard?.let { card ->
                    val isFlipped = card.id in flippedCardIds
                    val globalIndex = allCards.indexOfFirst { it.id == card.id }
                    val canMoveUp = globalIndex > 0
                    val canMoveDown = globalIndex in 0 until (allCards.size - 1)

                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = WalletColors.SurfaceElevated.copy(alpha = 0.96f),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, WalletColors.SurfaceBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    QuickActionItem(
                                        icon = Icons.Rounded.FlipCameraAndroid,
                                        label = if (isFlipped) "查看正面" else "翻转背面",
                                        highlighted = isFlipped,
                                        onClick = { onToggleFlip(card.id) }
                                    )
                                    QuickActionItem(
                                        icon = Icons.Rounded.Edit,
                                        label = "编辑卡片",
                                        onClick = { onEditCard(card) }
                                    )
                                    QuickActionItem(
                                        icon = Icons.Rounded.SwapVert,
                                        label = "排序",
                                        highlighted = showReorderControls,
                                        onClick = onToggleReorder
                                    )
                                    QuickActionItem(
                                        icon = Icons.Rounded.DeleteOutline,
                                        label = "删除",
                                        tint = WalletColors.Danger,
                                        onClick = { onRequestDelete(card) }
                                    )
                                }

                                // 排序快捷微调条
                                AnimatedVisibility(visible = showReorderControls) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(WalletColors.Surface)
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "当前位序：第 ${globalIndex + 1} / ${allCards.size} 张",
                                            color = WalletColors.TextSecondary,
                                            fontSize = 12.sp
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { onMoveCard(card.id, -1) },
                                                enabled = canMoveUp,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ArrowUpward,
                                                    contentDescription = "上移",
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text("上移", fontSize = 12.sp)
                                            }
                                            OutlinedButton(
                                                onClick = { onMoveCard(card.id, 1) },
                                                enabled = canMoveDown,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ArrowDownward,
                                                    contentDescription = "下移",
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text("下移", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 收起提示按钮
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            TextButton(onClick = onCollapseCard) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "收起卡片",
                                    tint = WalletColors.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "收起并返回卡叠（点击卡片可直接 3D 翻转）",
                                    color = WalletColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionItem(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    tint: Color = WalletColors.TextPrimary,
    onClick: () -> Unit
) {
    val activeTint = if (highlighted) WalletColors.Primary else tint
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (highlighted) WalletColors.Primary.copy(alpha = 0.20f)
                    else WalletColors.Surface
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = activeTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = label,
            color = activeTint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun EmptyWalletPlaceholder(
    hasAnyCards: Boolean,
    onScanCard: () -> Unit,
    onAddCard: () -> Unit,
    onResetFilters: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.CreditCard,
            contentDescription = null,
            tint = WalletColors.TextMuted,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = if (hasAnyCards) "当前筛选条件下暂无卡片" else "你的纯离线卡包还是空的",
            color = WalletColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (hasAnyCards) {
                "可以切换卡组织或卡类型筛选，或者重置全部条件"
            } else {
                "点击下方按钮添加银行卡，所有信息仅存于本机私有空间"
            },
            color = WalletColors.TextSecondary,
            fontSize = 13.sp
        )
        Spacer(modifier = Modifier.height(20.dp))
        if (hasAnyCards) {
            OutlinedButton(onClick = onResetFilters) {
                Text("重置筛选条件")
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onScanCard) {
                    Icon(Icons.Rounded.CropFree, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("扫描实体卡")
                }
                OutlinedButton(onClick = onAddCard) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("手动添加")
                }
            }
        }
    }
}

@Composable
private fun SettingsSheetContent(
    biometricLockEnabled: Boolean,
    screenshotProtectionEnabled: Boolean,
    cardCount: Int,
    onToggleBiometric: (Boolean) -> Unit,
    onToggleScreenshot: (Boolean) -> Unit,
    onStartExport: () -> Unit,
    onStartImport: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "安全与离线备份",
            style = MaterialTheme.typography.titleLarge,
            color = WalletColors.TextPrimary
        )

        // 纯离线安全声明卡片
        Surface(
            color = WalletColors.OfflineGreenBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, WalletColors.OfflineGreen.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.WifiOff,
                    contentDescription = null,
                    tint = WalletColors.OfflineGreen
                )
                Column {
                    Text(
                        text = "零网络权限认证",
                        color = WalletColors.OfflineGreen,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "本应用已彻底移除 INTERNET 权限，Room 数据库与自定义卡面均仅保存于应用私有目录。",
                        color = WalletColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // 生物识别锁开关
        SettingsToggleRow(
            icon = Icons.Rounded.Fingerprint,
            title = "指纹 / 面容解锁",
            subtitle = "冷启动或从后台切回时要求生物识别验证",
            checked = biometricLockEnabled,
            onCheckedChange = onToggleBiometric
        )

        // 防截屏开关
        SettingsToggleRow(
            icon = Icons.Rounded.Security,
            title = "防截屏与多任务保护",
            subtitle = "启用 FLAG_SECURE，隐藏 HyperOS 多任务卡片预览",
            checked = screenshotProtectionEnabled,
            onCheckedChange = onToggleScreenshot
        )

        HorizontalDivider(color = WalletColors.SurfaceBorder)

        Text(
            text = "离线换机迁移（SAF 加密 JSON）",
            color = WalletColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onStartExport,
                enabled = cardCount > 0,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("导出加密备份")
            }

            OutlinedButton(
                onClick = onStartImport,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("导入加密备份")
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WalletColors.SurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = WalletColors.Primary)
            Column {
                Text(text = title, color = WalletColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(text = subtitle, color = WalletColors.TextSecondary, fontSize = 11.sp)
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ExportPasswordDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    val errorText = when {
        password.isNotEmpty() && password.length < 4 -> "密码至少需要 4 位"
        confirmPassword.isNotEmpty() && password != confirmPassword -> "两次输入的密码不一致"
        else -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletColors.SurfaceElevated,
        icon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = WalletColors.Primary) },
        title = { Text("设置备份加密密码", color = WalletColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "备份文件将使用 AES-256-GCM 加密（含自定义卡面图片），换机导入时需输入同一密码。",
                    color = WalletColors.TextSecondary,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("加密密码（至少 4 位）") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("再次确认密码") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    Text(text = errorText, color = WalletColors.Danger, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(password) },
                enabled = password.length >= 4 && password == confirmPassword
            ) {
                Text("选择保存位置")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun ImportPasswordDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Boolean) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var replaceExisting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletColors.SurfaceElevated,
        icon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = WalletColors.OfflineGreen) },
        title = { Text("解密并导入备份", color = WalletColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("输入导出时设置的密码") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { replaceExisting = false },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = !replaceExisting, onClick = { replaceExisting = false })
                    Text("合并导入（保留当前卡片）", color = WalletColors.TextPrimary, fontSize = 13.sp)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { replaceExisting = true },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = replaceExisting, onClick = { replaceExisting = true })
                    Text("覆盖恢复（清空并替换全部卡片）", color = WalletColors.TextPrimary, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(password, replaceExisting) },
                enabled = password.isNotBlank()
            ) {
                Text("开始解密导入")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
