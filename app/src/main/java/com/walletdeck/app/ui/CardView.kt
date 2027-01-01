package com.walletdeck.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.walletdeck.app.data.BuiltInTemplateRepository
import com.walletdeck.app.data.CardEntity
import com.walletdeck.app.data.ImageStorage

/**
 * 标准 1.586 : 1 银行卡 UI 组件，内置硬件加速 3D Y 轴翻转动画：
 * - 正面支持「纯卡面图片模式」及 5 款精修真实实体卡面预设（金属拉丝、几何暗纹、ZA 现代风、黑金磨砂、交通/八达通无芯片风格）
 * - 背面展示磁条阴影、敏感信息显隐切换、账单/还款日、年费规则、返现权益备忘、绑定平台标签与客服电话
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
    val context = LocalContext.current
    val builtInDrawableResId = remember(card.builtInTemplateDrawable) {
        BuiltInTemplateRepository.resolveDrawableResId(context, card.builtInTemplateDrawable)
    }
    val useBuiltInRealArt = customBitmap == null && builtInDrawableResId != 0
    val isPureImageMode = useBuiltInRealArt || (customBitmap != null && card.hideFrontOverlay)

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. 背景层：用户自定义图片 > 内置官方高清平铺卡面 > 内置精修渐变材质
        when {
            customBitmap != null -> {
                Image(
                    bitmap = customBitmap.asImageBitmap(),
                    contentDescription = card.alias,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (!isPureImageMode) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.45f),
                                        Color.Black.copy(alpha = 0.10f),
                                        Color.Black.copy(alpha = 0.62f)
                                    )
                                )
                            )
                    )
                }
            }

            useBuiltInRealArt -> {
                Image(
                    painter = painterResource(id = builtInDrawableResId),
                    contentDescription = card.alias,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = preset.colors,
                                start = Offset.Zero,
                                end = Offset(950f, 650f)
                            )
                        )
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCardTexture(preset)
                }
            }
        }

        // 2. 微光边缘高光描边（纯图官方卡面同样保留柔和玻璃质感边线）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = if (isPureImageMode) 1.dp else preset.borderWidthDp.dp,
                    brush = Brush.linearGradient(
                        colors = if (isPureImageMode) {
                            listOf(
                                Color.White.copy(alpha = 0.38f),
                                Color.White.copy(alpha = 0.08f),
                                Color.White.copy(alpha = 0.22f)
                            )
                        } else {
                            preset.borderColors
                        }
                    ),
                    shape = shape
                )
        )

        // 3. 官方高清卡面 / 纯卡面图片模式：隐藏所有默认文字、芯片与重复 Logo，仅保留可选后4位角标
        if (isPureImageMode) {
            if (card.showPureImageCornerBadge) {
                val badgeText = when {
                    card.lastFourDigits.isNotBlank() -> "•••• ${card.lastFourDigits}"
                    card.alias.isNotBlank() -> card.alias
                    else -> card.cardTypeEnum().displayName
                }
                Surface(
                    color = Color.Black.copy(alpha = 0.52f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.30f)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = Color.White.copy(alpha = 0.95f),
                        fontSize = 11.sp,
                        fontFamily = if (card.lastFourDigits.isNotBlank()) FontFamily.Monospace else FontFamily.Default,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            return@Box
        }

        // 4. 根据实体卡预设布局精细排版正面元素（交通卡/加油卡/会员卡自动走无芯片布局）
        val cardType = card.cardTypeEnum()
        val effectiveLayout = when {
            customBitmap != null -> CardFrontLayout.STANDARD
            cardType == com.walletdeck.app.data.CardType.TRANSIT && preset.layout != CardFrontLayout.TRANSIT_OCTOPUS ->
                CardFrontLayout.STANDARD
            else -> preset.layout
        }
        when (effectiveLayout) {
            CardFrontLayout.CMB_UNIONPAY_DEBIT -> CmbUnionPayDebitFront(card = card, preset = preset)
            CardFrontLayout.CMB_MASTERCARD_DEBIT -> CmbMastercardDebitFront(card = card, preset = preset)
            CardFrontLayout.ZA_BANK_VISA -> ZaBankVisaFront(card = card, preset = preset)
            CardFrontLayout.CMB_BLACK_GOLD -> CmbBlackGoldCreditFront(card = card, preset = preset)
            CardFrontLayout.TRANSIT_OCTOPUS -> TransitOctopusFront(card = card, preset = preset)
            CardFrontLayout.STANDARD -> StandardBankCardFront(card = card, preset = preset, hasCustomPhoto = customBitmap != null)
        }
    }
}

/** ① 招行经典银联储蓄卡：深红金属拉丝，右上角银联标，左侧金色芯片与非接波纹并排 */
@Composable
private fun CmbUnionPayDebitFront(
    card: CardEntity,
    preset: CardGradientPreset
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = card.bankName.ifBlank { "招商银行" },
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = card.alias.ifBlank { "一卡通 · 储蓄卡" },
                    color = Color.White.copy(alpha = 0.80f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            // 右上角银联矢量标（若用户改选其他卡组织则同步显示）
            CardBrandLogo(network = card.networkEnum())
        }

        // 左侧金色 EMV 芯片 + 非接闪付波纹并排（高度还原实体招行一卡通）
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EmvChipIcon(finish = ChipFinish.GOLD)
                ContactlessIcon(tint = Color.White.copy(alpha = 0.82f))
            }
            CardTypeBadge(label = card.cardTypeEnum().displayName)
        }

        // 底部卡号与有效期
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
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "VALID THRU  ${card.expiryDate}",
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            Text(
                text = "ALL IN ONE",
                color = preset.accentColor.copy(alpha = 0.72f),
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp
            )
        }
    }
}

/** ② 招行万事达借记卡：藏蓝/黑金几何暗纹，银色芯片，右下角 Mastercard 红黄双圆标 */
@Composable
private fun CmbMastercardDebitFront(
    card: CardEntity,
    preset: CardGradientPreset
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = card.bankName.ifBlank { "招商银行" },
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = card.alias.ifBlank { "万事达借记卡" },
                    color = preset.accentColor.copy(alpha = 0.90f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CardTypeBadge(label = card.cardTypeEnum().displayName, borderColor = preset.accentColor.copy(alpha = 0.45f))
                ContactlessIcon(tint = preset.accentColor.copy(alpha = 0.85f))
            }
        }

        // 银色金属芯片
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            EmvChipIcon(finish = ChipFinish.SILVER)
            Text(
                text = "WORLD DEBIT",
                color = preset.accentColor.copy(alpha = 0.65f),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.6.sp
            )
        }

        // 底部：左侧卡号，右下角 Mastercard 红黄双圆标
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
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "VALID THRU  ${card.expiryDate}",
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            CardBrandLogo(network = card.networkEnum())
        }
    }
}

/** ③ 香港众安 ZA Bank Visa 卡：活力薄荷绿/青绿，左上角 ZA 标识，右侧纯白 Visa 标，简洁现代风 */
@Composable
private fun ZaBankVisaFront(
    card: CardEntity,
    preset: CardGradientPreset
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 顶部：左上角 ZA 现代标识 + 名称；右侧简洁非接波纹与卡类型
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ZaBrandMark()
                Column {
                    Text(
                        text = card.bankName.ifBlank { "ZA Bank" },
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = card.alias.ifBlank { "ZA Card" },
                        color = Color.White.copy(alpha = 0.86f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            ContactlessIcon(tint = Color.White.copy(alpha = 0.90f))
        }

        // 中部：左侧极简银色芯片，右侧白色 Visa 标（现代数字银行风格）
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            EmvChipIcon(finish = ChipFinish.SILVER)
            CardBrandLogo(network = card.networkEnum())
        }

        // 底部：轻盈留白排版，尾号与有效期
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = "••••  ••••  ••••  ${card.lastFourDigits.ifBlank { "0000" }}",
                color = Color.White,
                fontSize = 16.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (card.expiryDate.isNotBlank()) {
                    Text(
                        text = card.expiryDate,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium
                    )
                }
                CardTypeBadge(label = card.cardTypeEnum().displayName, bgAlpha = 0.18f)
            }
        }
    }
}

/** ④ 招行信用卡：尊贵黑金/深炭灰磨砂质感，配金色微光边框与暖金点缀 */
@Composable
private fun CmbBlackGoldCreditFront(
    card: CardEntity,
    preset: CardGradientPreset
) {
    val goldText = preset.accentColor
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = card.bankName.ifBlank { "招商银行" },
                    color = goldText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = card.alias.ifBlank { "尊贵黑金信用卡" },
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CardTypeBadge(
                    label = card.cardTypeEnum().displayName,
                    textColor = goldText,
                    borderColor = goldText.copy(alpha = 0.55f)
                )
                ContactlessIcon(tint = goldText.copy(alpha = 0.85f))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            EmvChipIcon(finish = ChipFinish.GOLD)
            if (card.billingDay != null && card.repaymentDay != null) {
                Text(
                    text = "账单 ${card.billingDay} 日 · 还款 ${card.repaymentDay} 日",
                    color = goldText.copy(alpha = 0.80f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text(
                    text = "••••  ••••  ••••  ${card.lastFourDigits.ifBlank { "0000" }}",
                    color = Color(0xFFFDF6E3),
                    fontSize = 17.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
                if (card.expiryDate.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "VALID THRU  ${card.expiryDate}",
                        color = goldText.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            CardBrandLogo(network = card.networkEnum())
        }
    }
}

/** ⑤ 交通卡 / 八达通风格：清爽浅灰白 + 渐变彩带，隐藏银行芯片图标，保留非接波纹 */
@Composable
private fun TransitOctopusFront(
    card: CardEntity,
    preset: CardGradientPreset
) {
    val darkText = Color(0xFF0F172A)
    val subText = Color(0xFF334155)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 顶部：卡名 + 别名 + 右上角醒目非接感应波纹（无银行芯片）
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = card.bankName.ifBlank { "八达通 / 交通联合" },
                    color = darkText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = card.alias.ifBlank { "NFC 交通出行卡" },
                    color = subText,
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
                    color = Color.White.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(0.8.dp, Color(0xFF0F172A).copy(alpha = 0.16f))
                ) {
                    Text(
                        text = "TRANSIT",
                        color = darkText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                ContactlessIcon(tint = darkText.copy(alpha = 0.85f))
            }
        }

        // 中部留白充分展示彩带流线（刻意隐藏银行 EMV 芯片）
        Spacer(modifier = Modifier.height(10.dp))

        // 底部：简洁卡号角标（半透明磨砂胶囊托底确保彩带上方依旧清晰）
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Surface(
                color = Color.White.copy(alpha = 0.82f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.6.dp, Color.White)
            ) {
                Text(
                    text = "NO. •••• ${card.lastFourDigits.ifBlank { "0000" }}",
                    color = darkText,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            if (card.expiryDate.isNotBlank()) {
                Surface(
                    color = Color.White.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = card.expiryDate,
                        color = subText,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

/** 通用标准银行卡正面（用于自定义卡面非纯图模式及其他配色预设） */
@Composable
private fun StandardBankCardFront(
    card: CardEntity,
    preset: CardGradientPreset,
    hasCustomPhoto: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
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
                CardTypeBadge(label = card.cardTypeEnum().displayName)
                ContactlessIcon()
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val effectiveChip = if (card.cardTypeEnum().hidesBankChipByDefault) {
                ChipFinish.NONE
            } else if (hasCustomPhoto) {
                ChipFinish.GOLD
            } else {
                preset.chipFinish
            }
            if (effectiveChip != ChipFinish.NONE) {
                EmvChipIcon(finish = effectiveChip)
            } else {
                Spacer(modifier = Modifier.height(24.dp))
            }
            if (card.cardTypeEnum().supportsBillingCycle &&
                card.billingDay != null &&
                card.repaymentDay != null
            ) {
                Text(
                    text = "账单 ${card.billingDay} 日 · 还款 ${card.repaymentDay} 日",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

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

@Composable
private fun CardTypeBadge(
    label: String,
    textColor: Color = Color.White.copy(alpha = 0.92f),
    borderColor: Color = Color.White.copy(alpha = 0.24f),
    bgAlpha: Float = 0.28f
) {
    Surface(
        color = Color.Black.copy(alpha = bgAlpha),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(0.7.dp, borderColor)
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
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

    // 若已由 Palette 提取卡面主色，则自动采用提取出的背面渐变配色与高亮强调色
    val backStartColor = card.customBackStartColor?.let { Color(it) } ?: Color(0xFF171B24)
    val backEndColor = card.customBackEndColor?.let { Color(it) } ?: Color(0xFF0E1118)
    val effectiveAccent = card.customAccentColor?.let { Color(it) } ?: preset.accentColor

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        backStartColor,
                        backEndColor,
                        backStartColor.copy(alpha = 0.85f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        effectiveAccent.copy(alpha = 0.55f),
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .align(Alignment.BottomCenter)
                        .background(Color.White.copy(alpha = 0.10f))
                )
            }

            // 背面核心信息区（可滚动）
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                            color = effectiveAccent,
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (card.cardTypeEnum().supportsBillingCycle &&
                        (card.billingDay != null || card.repaymentDay != null)
                    ) {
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
                                .background(effectiveAccent)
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
                                    color = effectiveAccent.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(
                                        0.6.dp,
                                        effectiveAccent.copy(alpha = 0.42f)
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
                                    tint = effectiveAccent,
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
