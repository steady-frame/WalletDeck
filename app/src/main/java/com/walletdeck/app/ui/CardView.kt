package com.walletdeck.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.walletdeck.app.data.CardEntity
import com.walletdeck.app.data.ImageStorage

/**
 * 标准 1.586 : 1 银行卡 UI 组件，内置硬件加速 3D Y 轴翻转动画：
 * - 正面：高级渐变底色 / 私有目录自定义卡面、微光边缘高光、EMV 芯片、NFC 图标、后4位与卡组织 SVG
 * - 背面：磁条阴影、敏感信息隐藏切换、账单/还款日、年费规则、返现与权益备忘、绑定平台标签、客服电话
 */
@Composable
fun CardView(
    card: CardEntity,
    isFlipped: Boolean,
    isSensitiveVisible: Boolean,
    onToggleSensitiveVisible: () -> Unit,
    onCopyMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    elevation: Dp = 14.dp,
    onClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density

    val animatedAngle by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 260f
        ),
        label = "card_flip_angle"
    )

    var customBitmap by remember(card.customImageFileName) {
        mutableStateOf<Bitmap?>(ImageStorage.getCachedBitmap(card.customImageFileName))
    }

    LaunchedEffect(card.customImageFileName) {
        customBitmap = ImageStorage.loadBitmap(context, card.customImageFileName)
    }

    val shape = RoundedCornerShape(20.dp)
    val preset = remember(card.gradientId) { CardAssets.presetById(card.gradientId) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(ImageStorage.CARD_ASPECT_RATIO)
            .graphicsLayer {
                rotationY = animatedAngle
                cameraDistance = 14f * density
            }
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.65f),
                spotColor = Color.Black.copy(alpha = 0.75f)
            )
            .clip(shape)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
    ) {
        if (animatedAngle <= 90f) {
            CardFrontFace(
                card = card,
                preset = preset,
                customBitmap = customBitmap,
                shape = shape
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationY = 180f }
            ) {
                CardBackFace(
                    card = card,
                    preset = preset,
                    isSensitiveVisible = isSensitiveVisible,
                    onToggleSensitiveVisible = onToggleSensitiveVisible,
                    onCopyMessage = onCopyMessage,
                    shape = shape
                )
            }
        }
    }
}

@Composable
private fun CardFrontFace(
    card: CardEntity,
    preset: CardGradientPreset,
    customBitmap: Bitmap?,
    shape: RoundedCornerShape
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // 1. 背景层：自定义卡面图 或 内置高级渐变
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap.asImageBitmap(),
                contentDescription = card.alias,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // 柔和遮罩确保文字高可读性
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.45f),
                                Color.Black.copy(alpha = 0.12f),
                                Color.Black.copy(alpha = 0.62f)
                            )
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = preset.colors,
                            start = Offset.Zero,
                            end = Offset(900f, 650f)
                        )
                    )
            )
            // 氛围高光光晕与斜向金属反光质感
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(preset.glowColor, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.15f),
                        radius = size.width * 0.58f
                    ),
                    radius = size.width * 0.58f,
                    center = Offset(size.width * 0.85f, size.height * 0.15f)
                )
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.15f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.05f)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    )
                )
            }
        }

        // 2. 微光边缘高光描边（Apple Wallet 立体质感）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.48f),
                            Color.White.copy(alpha = 0.10f),
                            preset.accentColor.copy(alpha = 0.35f)
                        )
                    ),
                    shape = shape
                )
        )

        // 3. 正面排版内容（顶部 1/3 在层叠状态下始终完整露出）
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 顶部栏：发卡行 + 别名 + 卡类型徽标
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = card.bankName.ifBlank { "未命名银行" },
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = card.alias.ifBlank { card.cardTypeEnum().displayName },
                        color = Color.White.copy(alpha = 0.80f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(999.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            0.7.dp,
                            Color.White.copy(alpha = 0.24f)
                        )
                    ) {
                        Text(
                            text = card.cardTypeEnum().displayName,
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    ContactlessIcon()
                }
            }

            // 中部：EMV 金属芯片 + 还款日快速提示
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                EmvChipIcon(tintGold = preset.id != "titanium_silver")

                if (card.billingDay != null && card.repaymentDay != null) {
                    Text(
                        text = "账单 ${card.billingDay} 日 · 还款 ${card.repaymentDay} 日",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // 底部：后 4 位卡号、有效期、卡组织矢量 SVG
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "••••  ••••  ••••  ${card.lastFourDigits.ifBlank { "0000" }}",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    )
                    if (card.expiryDate.isNotBlank()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "VALID THRU  ${card.expiryDate}",
                            color = Color.White.copy(alpha = 0.70f),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.8.sp
                        )
                    }
                }

                CardBrandLogo(network = card.networkEnum())
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardBackFace(
    card: CardEntity,
    preset: CardGradientPreset,
    isSensitiveVisible: Boolean,
    onToggleSensitiveVisible: () -> Unit,
    onCopyMessage: (String) -> Unit,
    shape: RoundedCornerShape
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val platforms = remember(card.boundPlatforms) { card.boundPlatformList() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF171B24),
                        Color(0xFF0E1118),
                        Color(0xFF141822)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        preset.accentColor.copy(alpha = 0.50f),
                        Color.White.copy(alpha = 0.10f),
                        Color.White.copy(alpha = 0.25f)
                    )
                ),
                shape = shape
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶部磁条与阴影
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF040507),
                                Color(0xFF161922),
                                Color(0xFF06070A)
                            )
                        )
                    )
            ) {
                // 磁条微反光细线
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .align(Alignment.BottomCenter)
                        .background(Color.White.copy(alpha = 0.10f))
                )
            }

            // 背面核心信息区（可滚动，确保长权益备忘和众多绑定标签完整展示）
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 别名 + 后4位 + 有效期 + 敏感信息显隐开关
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${card.bankName} · ${card.alias}",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val maskedDigits = if (isSensitiveVisible) {
                            "尾号 ${card.lastFourDigits.ifBlank { "----" }}"
                        } else {
                            "尾号 ••••"
                        }
                        val maskedExpiry = if (isSensitiveVisible) {
                            card.expiryDate.ifBlank { "未填写" }
                        } else {
                            "••/••"
                        }
                        Text(
                            text = "$maskedDigits   |   有效期 $maskedExpiry",
                            color = preset.accentColor,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    IconButton(
                        onClick = onToggleSensitiveVisible,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                    ) {
                        Icon(
                            imageVector = if (isSensitiveVisible) {
                                Icons.Rounded.Visibility
                            } else {
                                Icons.Rounded.VisibilityOff
                            },
                            contentDescription = if (isSensitiveVisible) "隐藏敏感信息" else "显示敏感信息",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // 账单日 / 还款日 + 年费规则
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (card.billingDay != null || card.repaymentDay != null) {
                        BackInfoChip(
                            label = "账单 / 还款日",
                            value = "每月 ${card.billingDay ?: "-"} 日 / ${card.repaymentDay ?: "-"} 日",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (card.annualFeeRule.isNotBlank()) {
                        BackInfoChip(
                            label = "年费规则",
                            value = card.annualFeeRule,
                            modifier = Modifier.weight(1.3f)
                        )
                    }
                }

                // 返现与权益备忘
                if (card.perksMemo.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(30.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(preset.accentColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "返现与权益备忘",
                                color = Color.White.copy(alpha = 0.58f),
                                fontSize = 10.sp
                            )
                            Text(
                                text = card.perksMemo,
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }

                // 已绑定平台标签
                if (platforms.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "已绑定平台",
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 10.sp
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            platforms.forEach { platform ->
                                Surface(
                                    color = preset.accentColor.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = androidx.compose.foundation.BorderStroke(
                                        0.6.dp,
                                        preset.accentColor.copy(alpha = 0.35f)
                                    )
                                ) {
                                    Text(
                                        text = platform,
                                        color = Color.White.copy(alpha = 0.92f),
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 客服电话（一键复制 / 调起系统拨号盘，零额外权限）
                if (card.customerServicePhone.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "客服电话",
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 9.sp
                            )
                            Text(
                                text = card.customerServicePhone,
                                color = Color.White.copy(alpha = 0.95f),
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(
                                        ClipData.newPlainText("客服电话", card.customerServicePhone)
                                    )
                                    onCopyMessage("已复制客服电话 ${card.customerServicePhone}")
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "复制客服电话",
                                    tint = Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    val intent = Intent(
                                        Intent.ACTION_DIAL,
                                        Uri.parse("tel:${card.customerServicePhone}")
                                    )
                                    runCatching { context.startActivity(intent) }
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = "拨打客服电话",
                                    tint = preset.accentColor,
                                    modifier = Modifier.size(15.dp)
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
private fun BackInfoChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 9.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 9.sp
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = value,
            color = Color.White.copy(alpha = 0.92f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
