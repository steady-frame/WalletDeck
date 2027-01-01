package com.walletdeck.app.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.walletdeck.app.data.BuiltInCardTemplate
import com.walletdeck.app.data.BuiltInTemplateRepository
import com.walletdeck.app.data.CardEntity
import com.walletdeck.app.data.CardNetwork
import com.walletdeck.app.data.CardScannerProcessor
import com.walletdeck.app.data.CardTemplateEntity
import com.walletdeck.app.data.CardType
import com.walletdeck.app.data.ImageStorage
import com.walletdeck.app.ui.theme.WalletColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardEditScreen(
    initialCard: CardEntity?,
    templates: List<CardTemplateEntity>,
    pendingScanResult: CardScanResult?,
    onConsumeScanResult: () -> Unit,
    onOpenScanner: (CardType) -> Unit,
    onDeleteTemplate: (CardTemplateEntity) -> Unit,
    onBack: () -> Unit,
    onSave: (CardEntity) -> Unit,
    onLaunchingExternalPicker: () -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEditing = initialCard != null

    var bankName by remember { mutableStateOf(initialCard?.bankName ?: "") }
    var alias by remember { mutableStateOf(initialCard?.alias ?: "") }
    var lastFourDigits by remember { mutableStateOf(initialCard?.lastFourDigits ?: "") }
    var selectedNetwork by remember { mutableStateOf(initialCard?.networkEnum() ?: CardNetwork.UNIONPAY) }
    var selectedCardType by remember { mutableStateOf(initialCard?.cardTypeEnum() ?: CardType.CREDIT) }
    var expiryDate by remember { mutableStateOf(initialCard?.expiryDate ?: "") }
    var billingDayText by remember { mutableStateOf(initialCard?.billingDay?.toString() ?: "") }
    var repaymentDayText by remember { mutableStateOf(initialCard?.repaymentDay?.toString() ?: "") }
    var annualFeeRule by remember { mutableStateOf(initialCard?.annualFeeRule ?: "") }
    var perksMemo by remember { mutableStateOf(initialCard?.perksMemo ?: "") }
    var customerServicePhone by remember { mutableStateOf(initialCard?.customerServicePhone ?: "") }
    var gradientId by remember { mutableStateOf(initialCard?.gradientId ?: CardAssets.gradientPresets.first().id) }
    var builtInTemplateDrawable by remember { mutableStateOf(initialCard?.builtInTemplateDrawable) }
    var selectedBuiltInTemplateId by remember { mutableStateOf<String?>(null) }
    var selectedBuiltInCategory by remember { mutableStateOf("ALL") }
    var customImageFileName by remember { mutableStateOf(initialCard?.customImageFileName) }
    var hideFrontOverlay by remember { mutableStateOf(initialCard?.hideFrontOverlay ?: false) }
    var showPureImageCornerBadge by remember { mutableStateOf(initialCard?.showPureImageCornerBadge ?: true) }
    var customBackStartColor by remember { mutableStateOf(initialCard?.customBackStartColor) }
    var customBackEndColor by remember { mutableStateOf(initialCard?.customBackEndColor) }
    var customAccentColor by remember { mutableStateOf(initialCard?.customAccentColor) }

    val builtInTemplates = remember(context) { BuiltInTemplateRepository.getTemplates(context) }

    // 追踪本次会话新生成的临时图片，取消保存时自动清理孤儿文件
    var newlyCreatedImageFiles by remember { mutableStateOf<List<String>>(emptyList()) }

    var selectedPlatforms by remember {
        mutableStateOf(initialCard?.boundPlatformList()?.toSet() ?: emptySet())
    }
    var customPlatformInput by remember { mutableStateOf("") }

    var previewFlipped by remember { mutableStateOf(false) }
    var previewSensitiveVisible by remember { mutableStateOf(true) }

    // 接收「扫描实体卡」返回结果：自动启用纯图模式、应用提取主色与分类
    LaunchedEffect(pendingScanResult) {
        if (pendingScanResult != null) {
            builtInTemplateDrawable = null
            selectedBuiltInTemplateId = null
            customImageFileName = pendingScanResult.cardImageFileName
            newlyCreatedImageFiles = newlyCreatedImageFiles + pendingScanResult.cardImageFileName
            selectedCardType = pendingScanResult.cardType
            if (!pendingScanResult.cardType.isBankCard) {
                selectedNetwork = CardNetwork.OTHER
            }
            customBackStartColor = pendingScanResult.backGradientStartArgb
            customBackEndColor = pendingScanResult.backGradientEndArgb
            customAccentColor = pendingScanResult.accentColorArgb
            hideFrontOverlay = true
            if (bankName.isBlank() && !pendingScanResult.savedTemplateName.isNullOrBlank()) {
                bankName = pendingScanResult.savedTemplateName
            }
            val tip = if (pendingScanResult.savedTemplateName != null) {
                "已应用扫描卡面（纯图模式 + 自动主色配色）并存入模板「${pendingScanResult.savedTemplateName}」"
            } else {
                "已应用扫描卡面（纯图模式 + 自动主色配色）"
            }
            onToast(tip)
            onConsumeScanResult()
        }
    }

    val handleCancel: () -> Unit = {
        scope.launch {
            newlyCreatedImageFiles.forEach { file ->
                ImageStorage.deleteImage(context, file)
            }
        }
        onBack()
    }

    BackHandler(onBack = handleCancel)

    // Android Photo Picker（自动裁剪 1.586:1 WebP 并同步用 Palette 提取背面主色）
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedFileName = ImageStorage.importAndCropCardImage(context, uri)
                if (savedFileName != null) {
                    builtInTemplateDrawable = null
                    selectedBuiltInTemplateId = null
                    customImageFileName = savedFileName
                    newlyCreatedImageFiles = newlyCreatedImageFiles + savedFileName
                    ImageStorage.loadBitmap(context, savedFileName)?.let { bmp ->
                        val extracted = CardScannerProcessor.extractPalette(bmp)
                        customBackStartColor = extracted.backStartArgb
                        customBackEndColor = extracted.backEndArgb
                        customAccentColor = extracted.accentArgb
                    }
                    onToast("已裁剪为 1.586:1 卡面并自动提取背面配色")
                } else {
                    onToast("图片解析失败，请换一张本地照片重试")
                }
            }
        }
    }

    val previewCard = CardEntity(
        id = initialCard?.id ?: 0L,
        bankName = bankName.ifBlank {
            if (selectedCardType.isBankCard) "发卡银行名称" else "品牌 / 发卡机构"
        },
        alias = alias.ifBlank { "卡片别名（如 ${selectedCardType.displayName}）" },
        lastFourDigits = lastFourDigits.ifBlank { "8888" },
        network = selectedNetwork.name,
        cardType = selectedCardType.name,
        expiryDate = expiryDate,
        billingDay = if (selectedCardType.supportsBillingCycle) {
            billingDayText.toIntOrNull()?.takeIf { it in 1..31 }
        } else null,
        repaymentDay = if (selectedCardType.supportsBillingCycle) {
            repaymentDayText.toIntOrNull()?.takeIf { it in 1..31 }
        } else null,
        annualFeeRule = annualFeeRule,
        perksMemo = perksMemo,
        boundPlatforms = selectedPlatforms.joinToString(","),
        customerServicePhone = customerServicePhone,
        gradientId = gradientId,
        builtInTemplateDrawable = if (customImageFileName == null) builtInTemplateDrawable else null,
        customImageFileName = customImageFileName,
        hideFrontOverlay = (hideFrontOverlay && customImageFileName != null) || (customImageFileName == null && builtInTemplateDrawable != null),
        showPureImageCornerBadge = showPureImageCornerBadge && (
            (customImageFileName == null && builtInTemplateDrawable != null) ||
                (hideFrontOverlay && customImageFileName != null)
            ),
        customBackStartColor = customBackStartColor,
        customBackEndColor = customBackEndColor,
        customAccentColor = customAccentColor,
        sortOrder = initialCard?.sortOrder ?: 0,
        createdAt = initialCard?.createdAt ?: System.currentTimeMillis()
    )

    val canSave = bankName.isNotBlank() && alias.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WalletColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // 顶部操作栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = handleCancel) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = WalletColors.TextPrimary
                )
            }

            Text(
                text = if (isEditing) "编辑卡片" else "添加新卡片",
                style = MaterialTheme.typography.titleLarge,
                color = WalletColors.TextPrimary
            )

            Button(
                onClick = {
                    if (!canSave) return@Button
                    val unusedTempFiles = newlyCreatedImageFiles.filter { it != customImageFileName }
                    scope.launch {
                        unusedTempFiles.forEach { ImageStorage.deleteImage(context, it) }
                    }
                    onSave(
                        previewCard.copy(
                            bankName = bankName.trim(),
                            alias = alias.trim(),
                            lastFourDigits = lastFourDigits.filter { it.isDigit() }.take(4),
                            expiryDate = expiryDate.trim(),
                            annualFeeRule = annualFeeRule.trim(),
                            perksMemo = perksMemo.trim(),
                            customerServicePhone = customerServicePhone.trim()
                        )
                    )
                },
                enabled = canSave,
                shape = RoundedCornerShape(999.dp)
            ) {
                Text("保存", fontWeight = FontWeight.SemiBold)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 实时 3D 卡面预览区（点击可正反翻转查看 Palette 背面配色效果）
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CardView(
                    card = previewCard,
                    isFlipped = previewFlipped,
                    isSensitiveVisible = previewSensitiveVisible,
                    onToggleSensitiveVisible = { previewSensitiveVisible = !previewSensitiveVisible },
                    onCopyMessage = onToast,
                    onClick = { previewFlipped = !previewFlipped }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FlipCameraAndroid,
                        contentDescription = null,
                        tint = WalletColors.TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (previewFlipped) "当前预览：背面（点击卡片切回正面）" else "当前预览：正面（点击卡片预览背面 3D 翻转与主色渐变）",
                        color = WalletColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            // 1. 官方高清实体卡面模板库（assets/card_templates.json + drawable-nodpi WebP）
            if (builtInTemplates.isNotEmpty()) {
                SectionCard(title = "官方实体卡面模板库（${builtInTemplates.size} 款）") {
                    val categoryTabs = listOf(
                        "ALL" to "全部",
                        "PRIORITY" to "常用优先",
                        "HK_BANK" to "香港银行",
                        "MAINLAND_BANK" to "国内银行",
                        "TRANSIT" to "交通卡"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categoryTabs.forEach { (catKey, catLabel) ->
                            FilterChip(
                                selected = selectedBuiltInCategory == catKey,
                                onClick = { selectedBuiltInCategory = catKey },
                                label = { Text(catLabel, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WalletColors.Primary.copy(alpha = 0.22f),
                                    selectedLabelColor = WalletColors.Primary
                                ),
                                modifier = Modifier.height(30.dp)
                            )
                        }
                    }

                    val visibleBuiltIn = remember(builtInTemplates, selectedBuiltInCategory) {
                        when (selectedBuiltInCategory) {
                            "ALL" -> builtInTemplates
                            "PRIORITY" -> builtInTemplates.filter {
                                it.category == "PRIORITY" || it.id in setOf("za_bank_visa", "lingnan_pass", "octopus_adult", "hefei_tong")
                            }
                            else -> builtInTemplates.filter { it.category == selectedBuiltInCategory }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        visibleBuiltIn.forEach { tpl ->
                            val isSelected = customImageFileName == null && (
                                (tpl.drawableName != null && builtInTemplateDrawable == tpl.drawableName) ||
                                    (tpl.drawableName == null && selectedBuiltInTemplateId == tpl.id)
                                )
                            BuiltInTemplateTile(
                                template = tpl,
                                isSelected = isSelected,
                                onClick = {
                                    customImageFileName = null
                                    builtInTemplateDrawable = tpl.drawableName
                                    selectedBuiltInTemplateId = tpl.id
                                    gradientId = tpl.fallbackGradientId
                                    selectedCardType = tpl.cardTypeEnum()
                                    selectedNetwork = tpl.networkEnum()
                                    customBackStartColor = tpl.backStartArgb()
                                    customBackEndColor = tpl.backEndArgb()
                                    customAccentColor = tpl.accentArgb()
                                    hideFrontOverlay = tpl.drawableName != null
                                    if (!isEditing || bankName.isBlank()) {
                                        bankName = tpl.bankName
                                    }
                                    if (!isEditing && alias.isBlank()) {
                                        alias = tpl.name
                                    }
                                    if (customerServicePhone.isBlank() && tpl.customerServicePhone.isNotBlank()) {
                                        customerServicePhone = tpl.customerServicePhone
                                    }
                                }
                            )
                        }
                    }

                    // 选中官方高清卡面时，展示「保留后4位角标」轻巧开关
                    AnimatedVisibility(visible = customImageFileName == null && builtInTemplateDrawable != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(WalletColors.SurfaceElevated.copy(alpha = 0.55f))
                                .border(1.dp, WalletColors.SurfaceBorder.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "右下角保留后 4 位小角标",
                                    color = WalletColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "官方高清卡面已自动隐藏默认银行名与芯片，仅可选保留轻巧尾号角标",
                                    color = WalletColors.TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = showPureImageCornerBadge,
                                onCheckedChange = { showPureImageCornerBadge = it }
                            )
                        }
                    }
                }
            }

            // 2. 自定义扫描、我的模板库与内置渐变底色
            SectionCard(title = "自定义扫描与我的模板库") {
                // 扫描实体卡 / 相册选图快捷入口
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onOpenScanner(selectedCardType) },
                        modifier = Modifier.weight(1.15f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.CropFree, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("扫描实体卡", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            onLaunchingExternalPicker()
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("相册选图", fontSize = 12.sp)
                    }
                }

                // 个人模板库复用区（当用户保存过自定义模板时展示）
                if (templates.isNotEmpty()) {
                    Text(
                        text = "我的模板库（点击一键复用）",
                        color = WalletColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        templates.forEach { template ->
                            TemplateThumbnailItem(
                                template = template,
                                onSelect = {
                                    scope.launch {
                                        val cloned = ImageStorage.cloneTemplateImageToCard(context, template.imageFileName)
                                        if (cloned != null) {
                                            builtInTemplateDrawable = null
                                            selectedBuiltInTemplateId = null
                                            customImageFileName = cloned
                                            newlyCreatedImageFiles = newlyCreatedImageFiles + cloned
                                            selectedCardType = template.cardTypeEnum()
                                            if (!template.cardTypeEnum().isBankCard) {
                                                selectedNetwork = CardNetwork.OTHER
                                            }
                                            customBackStartColor = template.backGradientStartArgb
                                            customBackEndColor = template.backGradientEndArgb
                                            customAccentColor = template.accentColorArgb
                                            hideFrontOverlay = true
                                            onToast("已套用模板「${template.name}」")
                                        }
                                    }
                                },
                                onDelete = { onDeleteTemplate(template) }
                            )
                        }
                    }
                    HorizontalDivider(color = WalletColors.SurfaceBorder.copy(alpha = 0.6f))
                }

                // 内置精修实体卡预设
                Text(
                    text = "内置精修卡面预设",
                    color = WalletColors.TextSecondary,
                    fontSize = 12.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CardAssets.gradientPresets.forEach { preset ->
                        val isSelected = customImageFileName == null && builtInTemplateDrawable == null && gradientId == preset.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .width(78.dp)
                                .clickable {
                                    gradientId = preset.id
                                    builtInTemplateDrawable = null
                                    selectedBuiltInTemplateId = null
                                    customImageFileName = null
                                    hideFrontOverlay = false
                                    showPureImageCornerBadge = false
                                    customBackStartColor = null
                                    customBackEndColor = null
                                    customAccentColor = null
                                    preset.defaultNetwork?.let { selectedNetwork = it }
                                    preset.defaultCardType?.let { selectedCardType = it }
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(76.dp)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Brush.linearGradient(preset.colors))
                                    .border(
                                        width = if (isSelected) 2.2.dp else preset.borderWidthDp.dp,
                                        brush = if (isSelected) {
                                            Brush.linearGradient(listOf(WalletColors.Primary, WalletColors.Primary))
                                        } else {
                                            Brush.linearGradient(preset.borderColors)
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCardTexture(preset)
                                }
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.55f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "已选",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = preset.name,
                                color = if (isSelected) WalletColors.TextPrimary else WalletColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }

                // 上传或扫描自定义卡面图片后：提供「纯卡面图片模式」与「可选角标」及「恢复预设」
                AnimatedVisibility(visible = customImageFileName != null) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(WalletColors.SurfaceElevated.copy(alpha = 0.72f))
                                .border(1.dp, WalletColors.SurfaceBorder, RoundedCornerShape(12.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "隐藏正面默认文字与 Logo（纯图模式）",
                                    color = WalletColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "正面完整展示扫描/上传的实体卡图，避免与图片自带 Logo 重叠",
                                    color = WalletColors.TextSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Switch(
                                checked = hideFrontOverlay,
                                onCheckedChange = { hideFrontOverlay = it }
                            )
                        }

                        AnimatedVisibility(visible = hideFrontOverlay) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(WalletColors.SurfaceElevated.copy(alpha = 0.45f))
                                    .border(1.dp, WalletColors.SurfaceBorder.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "右下角保留尾号 / 角标备注",
                                        color = WalletColors.TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "在纯图正面右下角叠放轻巧半透明尾号胶囊，便于区分多张同款卡",
                                        color = WalletColors.TextSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Switch(
                                    checked = showPureImageCornerBadge,
                                    onCheckedChange = { showPureImageCornerBadge = it }
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                customImageFileName = null
                                hideFrontOverlay = false
                                showPureImageCornerBadge = false
                                customBackStartColor = null
                                customBackEndColor = null
                                customAccentColor = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("移除自定义图片并恢复内置预设", fontSize = 12.sp)
                        }
                    }
                }
            }

            // 基本卡片信息（全卡种智能适配字段）
            SectionCard(title = "基本信息") {
                Text("卡片类型", color = WalletColors.TextSecondary, fontSize = 12.sp)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CardType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedCardType == type,
                            onClick = {
                                selectedCardType = type
                                if (!type.isBankCard) {
                                    selectedNetwork = CardNetwork.OTHER
                                }
                            },
                            label = { Text(type.displayName, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WalletColors.OfflineGreen.copy(alpha = 0.22f),
                                selectedLabelColor = WalletColors.OfflineGreen
                            )
                        )
                    }
                }

                WalletTextField(
                    value = bankName,
                    onValueChange = { bankName = it },
                    label = if (selectedCardType.isBankCard) "发卡银行 *" else "品牌 / 发卡机构 *",
                    placeholder = when (selectedCardType) {
                        CardType.TRANSIT -> "例如：岭南通、合肥通、八达通"
                        CardType.FUEL -> "例如：中国石化、中国石油、壳牌"
                        CardType.MEMBERSHIP -> "例如：山姆会员、星巴克、麦德龙"
                        CardType.OTHER -> "例如：小区门禁、健身房、图书馆"
                        else -> "例如：招商银行、众安银行、汇丰银行"
                    }
                )
                WalletTextField(
                    value = alias,
                    onValueChange = { alias = it },
                    label = "卡片别名 *",
                    placeholder = when (selectedCardType) {
                        CardType.TRANSIT -> "例如：日常通勤交通卡"
                        CardType.FUEL -> "例如：95号汽油充值卡"
                        CardType.MEMBERSHIP -> "例如：卓越会员储值卡"
                        else -> "例如：招行经典白、境外返现主力卡"
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WalletTextField(
                        value = lastFourDigits,
                        onValueChange = { input ->
                            lastFourDigits = input.filter { it.isDigit() }.take(4)
                        },
                        label = "卡号后 4 位",
                        placeholder = "8866",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                    WalletTextField(
                        value = expiryDate,
                        onValueChange = { input ->
                            val clean = input.filter { it.isDigit() || it == '/' }.take(5)
                            expiryDate = if (clean.length == 2 && !clean.contains("/") && expiryDate.length == 1) {
                                "$clean/"
                            } else {
                                clean
                            }
                        },
                        label = "有效期 (MM/YY)",
                        placeholder = "09/29",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                }

                // 银行卡显示卡组织选择；非银行卡默认归入「其他」可按需隐藏以减少干扰
                AnimatedVisibility(visible = selectedCardType.isBankCard) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("卡组织", color = WalletColors.TextSecondary, fontSize = 12.sp)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CardNetwork.entries.forEach { net ->
                                FilterChip(
                                    selected = selectedNetwork == net,
                                    onClick = { selectedNetwork = net },
                                    label = { Text(net.displayName, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = WalletColors.Primary.copy(alpha = 0.22f),
                                        selectedLabelColor = WalletColors.Primary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 背面详情：信用卡才显示账单日/还款日，交通卡/加油卡/会员卡自动隐藏
            SectionCard(title = "背面权益与详情备忘") {
                AnimatedVisibility(visible = selectedCardType.supportsBillingCycle) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WalletTextField(
                            value = billingDayText,
                            onValueChange = { input ->
                                val digits = input.filter { it.isDigit() }.take(2)
                                if (digits.isEmpty() || (digits.toIntOrNull() in 1..31)) {
                                    billingDayText = digits
                                }
                            },
                            label = "账单日 (1-31)",
                            placeholder = "5",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f)
                        )
                        WalletTextField(
                            value = repaymentDayText,
                            onValueChange = { input ->
                                val digits = input.filter { it.isDigit() }.take(2)
                                if (digits.isEmpty() || (digits.toIntOrNull() in 1..31)) {
                                    repaymentDayText = digits
                                }
                            },
                            label = "还款日 (1-31)",
                            placeholder = "23",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                WalletTextField(
                    value = annualFeeRule,
                    onValueChange = { annualFeeRule = it },
                    label = if (selectedCardType.isBankCard) "年费规则" else "押金 / 年费 / 有效期规则",
                    placeholder = if (selectedCardType.isBankCard) {
                        "例如：首年免年费，刷满 6 笔免次年年费"
                    } else {
                        "例如：押金 20 元 / 每年 6 月续费 260 元"
                    }
                )

                WalletTextField(
                    value = perksMemo,
                    onValueChange = { perksMemo = it },
                    label = if (selectedCardType.isBankCard) "返现与权益备忘" else "折扣、充值与使用备忘",
                    placeholder = if (selectedCardType.isBankCard) {
                        "例如：最红星期五、笔笔返现达标时间、机场贵宾厅次数"
                    } else {
                        "例如：每月满 15 次乘车享 6 折 / 周五加油立减"
                    },
                    singleLine = false,
                    minLines = 3
                )

                WalletTextField(
                    value = customerServicePhone,
                    onValueChange = { customerServicePhone = it },
                    label = "客服电话",
                    placeholder = "例如：95555 或 95105888",
                    keyboardType = KeyboardType.Phone
                )

                Text("已绑定平台标签", color = WalletColors.TextSecondary, fontSize = 12.sp)
                val allTagOptions = remember(selectedPlatforms) {
                    (CardAssets.commonPlatformTags + selectedPlatforms).distinct()
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allTagOptions.forEach { tag ->
                        val isSelected = tag in selectedPlatforms
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedPlatforms = if (isSelected) {
                                    selectedPlatforms - tag
                                } else {
                                    selectedPlatforms + tag
                                }
                            },
                            label = { Text(tag, fontSize = 12.sp) },
                            trailingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else null
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WalletTextField(
                        value = customPlatformInput,
                        onValueChange = { customPlatformInput = it },
                        label = "添加自定义平台标签",
                        placeholder = "如：云闪付、羊城通小程序",
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            val trimmed = customPlatformInput.trim()
                            if (trimmed.isNotEmpty()) {
                                selectedPlatforms = selectedPlatforms + trimmed
                                customPlatformInput = ""
                            }
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(WalletColors.Primary.copy(alpha = 0.2f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "添加标签",
                            tint = WalletColors.Primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun BuiltInTemplateTile(
    template: BuiltInCardTemplate,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val drawableResId = remember(template.drawableName) {
        BuiltInTemplateRepository.resolveDrawableResId(context, template.drawableName)
    }
    val fallbackPreset = remember(template.fallbackGradientId) {
        CardAssets.presetById(template.fallbackGradientId)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .width(108.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .width(106.dp)
                .height(67.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(fallbackPreset.colors))
                .border(
                    width = if (isSelected) 2.2.dp else 1.dp,
                    color = if (isSelected) WalletColors.Primary else Color.White.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(10.dp)
                )
        ) {
            if (drawableResId != 0) {
                Image(
                    painter = painterResource(id = drawableResId),
                    contentDescription = template.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCardTexture(fallbackPreset)
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                ) {
                    Text(
                        text = "配色",
                        color = Color.White,
                        fontSize = 8.sp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(WalletColors.Primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "已选",
                        tint = WalletColors.OnPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        Text(
            text = template.name,
            color = if (isSelected) WalletColors.TextPrimary else WalletColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TemplateThumbnailItem(
    template: CardTemplateEntity,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var bmp by remember(template.imageFileName) {
        mutableStateOf<Bitmap?>(ImageStorage.getCachedTemplateBitmap(template.imageFileName))
    }
    LaunchedEffect(template.imageFileName) {
        bmp = ImageStorage.loadTemplateBitmap(context, template.imageFileName)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .width(92.dp)
            .clickable(onClick = onSelect)
    ) {
        Box(
            modifier = Modifier
                .width(90.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(WalletColors.SurfaceElevated)
                .border(
                    width = 1.dp,
                    color = template.accentColorArgb?.let { Color(it).copy(alpha = 0.65f) }
                        ?: WalletColors.SurfaceBorder,
                    shape = RoundedCornerShape(10.dp)
                )
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp!!.asImageBitmap(),
                    contentDescription = template.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // 右上角轻量删除模板按钮
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "删除模板",
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
        Text(
            text = template.name,
            color = WalletColors.TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = template.cardTypeEnum().displayName,
            color = WalletColors.TextMuted,
            fontSize = 9.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = WalletColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, WalletColors.SurfaceBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                color = WalletColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            content()
        }
    }
}

@Composable
private fun WalletTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        placeholder = { Text(placeholder, color = WalletColors.TextMuted, fontSize = 13.sp) },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = WalletColors.Primary,
            unfocusedBorderColor = WalletColors.SurfaceBorder,
            focusedContainerColor = WalletColors.SurfaceElevated.copy(alpha = 0.45f),
            unfocusedContainerColor = WalletColors.SurfaceElevated.copy(alpha = 0.25f)
        ),
        modifier = modifier.fillMaxWidth()
    )
}
