package com.walletdeck.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.walletdeck.app.data.CardEntity
import com.walletdeck.app.data.CardNetwork
import com.walletdeck.app.data.CardType
import com.walletdeck.app.data.ImageStorage
import com.walletdeck.app.ui.theme.WalletColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardEditScreen(
    initialCard: CardEntity?,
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
    var customImageFileName by remember { mutableStateOf(initialCard?.customImageFileName) }
    var hideFrontOverlay by remember { mutableStateOf(initialCard?.hideFrontOverlay ?: false) }

    // 追踪本次会话新生成的临时图片，取消保存时自动清理孤儿文件
    var newlyCreatedImageFiles by remember { mutableStateOf<List<String>>(emptyList()) }

    var selectedPlatforms by remember {
        mutableStateOf(initialCard?.boundPlatformList()?.toSet() ?: emptySet())
    }
    var customPlatformInput by remember { mutableStateOf("") }

    var previewFlipped by remember { mutableStateOf(false) }
    var previewSensitiveVisible by remember { mutableStateOf(true) }

    val handleCancel: () -> Unit = {
        scope.launch {
            newlyCreatedImageFiles.forEach { file ->
                ImageStorage.deleteImage(context, file)
            }
        }
        onBack()
    }

    BackHandler(onBack = handleCancel)

    // Android 14 Photo Picker（无需 READ_EXTERNAL_STORAGE 权限），自动 1.586:1 居中裁剪至 filesDir
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedFileName = ImageStorage.importAndCropCardImage(context, uri)
                if (savedFileName != null) {
                    customImageFileName = savedFileName
                    newlyCreatedImageFiles = newlyCreatedImageFiles + savedFileName
                    onToast("已自动按银行卡 1.586:1 比例裁剪并存入私有目录")
                } else {
                    onToast("图片解析失败，请换一张本地照片重试")
                }
            }
        }
    }

    val previewCard = CardEntity(
        id = initialCard?.id ?: 0L,
        bankName = bankName.ifBlank { "发卡银行名称" },
        alias = alias.ifBlank { "卡片别名（如 经典白金卡）" },
        lastFourDigits = lastFourDigits.ifBlank { "8888" },
        network = selectedNetwork.name,
        cardType = selectedCardType.name,
        expiryDate = expiryDate,
        billingDay = billingDayText.toIntOrNull()?.takeIf { it in 1..31 },
        repaymentDay = repaymentDayText.toIntOrNull()?.takeIf { it in 1..31 },
        annualFeeRule = annualFeeRule,
        perksMemo = perksMemo,
        boundPlatforms = selectedPlatforms.joinToString(","),
        customerServicePhone = customerServicePhone,
        gradientId = gradientId,
        customImageFileName = customImageFileName,
        hideFrontOverlay = hideFrontOverlay && customImageFileName != null,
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
                    // 清理本次编辑过程中被再次替换掉的临时图片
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
            // 实时 3D 卡面预览区（点击可正反翻转）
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
                        text = if (previewFlipped) "当前预览：背面（点击卡片切回正面）" else "当前预览：正面（点击卡片预览背面 3D 翻转）",
                        color = WalletColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            // 卡面外观定制（精修实体卡预设 + 相册自定义裁剪 + 纯卡面图片模式）
            SectionCard(title = "实体卡面预设与自定义") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CardAssets.gradientPresets.forEach { preset ->
                        val isSelected = customImageFileName == null && gradientId == preset.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .width(78.dp)
                                .clickable {
                                    gradientId = preset.id
                                    customImageFileName = null
                                    hideFrontOverlay = false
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

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("从相册自定义卡面（1.586:1）", fontSize = 12.sp)
                    }

                    if (customImageFileName != null) {
                        OutlinedButton(
                            onClick = {
                                customImageFileName = null
                                hideFrontOverlay = false
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("恢复预设", fontSize = 12.sp)
                        }
                    }
                }

                // 上传自定义卡面图片后展示「纯卡面图片模式」开关
                AnimatedVisibility(visible = customImageFileName != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(WalletColors.SurfaceElevated.copy(alpha = 0.72f))
                            .border(1.dp, WalletColors.SurfaceBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "隐藏正面默认文字与 Logo",
                                color = WalletColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "纯卡面图片模式：仅完整展示上传的实体卡图，避免与图片自带 Logo 重叠（翻转背面仍可查看全部详情）",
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
                }
            }

            // 基本卡片信息
            SectionCard(title = "基本信息") {
                WalletTextField(
                    value = bankName,
                    onValueChange = { bankName = it },
                    label = "发卡银行 *",
                    placeholder = "例如：招商银行、众安银行、汇丰银行"
                )
                WalletTextField(
                    value = alias,
                    onValueChange = { alias = it },
                    label = "卡片别名 *",
                    placeholder = "例如：招行经典白、境外返现主力卡"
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

                Text("卡片类型", color = WalletColors.TextSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CardType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedCardType == type,
                            onClick = { selectedCardType = type },
                            label = { Text(type.displayName, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WalletColors.OfflineGreen.copy(alpha = 0.22f),
                                selectedLabelColor = WalletColors.OfflineGreen
                            )
                        )
                    }
                }
            }

            // 背面详情：账单日、年费、权益、绑定平台、客服电话
            SectionCard(title = "背面权益与账单信息") {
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

                WalletTextField(
                    value = annualFeeRule,
                    onValueChange = { annualFeeRule = it },
                    label = "年费规则",
                    placeholder = "例如：首年免年费，刷满 6 笔免次年年费"
                )

                WalletTextField(
                    value = perksMemo,
                    onValueChange = { perksMemo = it },
                    label = "返现与权益备忘",
                    placeholder = "例如：最红星期五、笔笔返现达标时间、机场贵宾厅次数",
                    singleLine = false,
                    minLines = 3
                )

                WalletTextField(
                    value = customerServicePhone,
                    onValueChange = { customerServicePhone = it },
                    label = "客服电话",
                    placeholder = "例如：95555 或 400-820-5555",
                    keyboardType = KeyboardType.Phone
                )

                // 已绑定平台标签管理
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
                        placeholder = "如：云闪付、Netflix",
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
