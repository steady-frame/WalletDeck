package com.walletdeck.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.walletdeck.app.R
import com.walletdeck.app.data.CardNetwork
import com.walletdeck.app.data.CardType

enum class CardTextureStyle {
    /** 细腻横向金属拉丝（招行经典银联储蓄卡） */
    BRUSHED_METAL,
    /** 细腻几何菱形暗纹（招行万事达借记卡） */
    GEOMETRIC_LATTICE,
    /** 现代数字银行斜向折面柔光（香港众安 ZA Bank） */
    ZA_MODERN,
    /** 深炭灰/黑金磨砂微粒质感（招行信用卡黑金） */
    MATTE_FROSTED,
    /** 浅灰白底 + 标志性八达通/交通卡渐变彩带 */
    TRANSIT_RIBBON,
    /** 经典柔和光晕渐变 */
    CLASSIC_GLOW
}

enum class CardFrontLayout {
    /** 右上角银联标，左侧金色芯片与非接波纹并排 */
    CMB_UNIONPAY_DEBIT,
    /** 左侧银色芯片，右下角 Mastercard 标 */
    CMB_MASTERCARD_DEBIT,
    /** 左上角 ZA 标识，右侧纯白 Visa 标，现代极简排布 */
    ZA_BANK_VISA,
    /** 尊贵黑金磨砂 + 金色微光边框，金色芯片 */
    CMB_BLACK_GOLD,
    /** 交通卡/八达通风格：隐藏银行芯片，保留非接波纹，浅色高对比文字 */
    TRANSIT_OCTOPUS,
    /** 标准银行卡通用排布 */
    STANDARD
}

enum class ChipFinish {
    GOLD,
    SILVER,
    NONE
}

data class CardGradientPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val colors: List<Color>,
    val accentColor: Color,
    val glowColor: Color,
    val borderColors: List<Color> = listOf(
        Color.White.copy(alpha = 0.45f),
        Color.White.copy(alpha = 0.10f),
        Color.White.copy(alpha = 0.25f)
    ),
    val borderWidthDp: Float = 1.0f,
    val texture: CardTextureStyle = CardTextureStyle.CLASSIC_GLOW,
    val layout: CardFrontLayout = CardFrontLayout.STANDARD,
    val chipFinish: ChipFinish = ChipFinish.GOLD,
    val isLightSurface: Boolean = false,
    val defaultNetwork: CardNetwork? = null,
    val defaultCardType: CardType? = null
)

object CardAssets {

    val gradientPresets: List<CardGradientPreset> = listOf(
        // 1. 招行经典银联储蓄卡
        CardGradientPreset(
            id = "cmb_red",
            name = "招行银联",
            subtitle = "深红金属拉丝",
            colors = listOf(Color(0xFFC1172C), Color(0xFF8C0B1C), Color(0xFF47040E)),
            accentColor = Color(0xFFFDA4AF),
            glowColor = Color(0x44FB7185),
            borderColors = listOf(
                Color(0xFFFFCDD2).copy(alpha = 0.55f),
                Color.White.copy(alpha = 0.12f),
                Color(0xFFF59E0B).copy(alpha = 0.35f)
            ),
            texture = CardTextureStyle.BRUSHED_METAL,
            layout = CardFrontLayout.CMB_UNIONPAY_DEBIT,
            chipFinish = ChipFinish.GOLD,
            defaultNetwork = CardNetwork.UNIONPAY,
            defaultCardType = CardType.DEBIT
        ),
        // 2. 招行万事达借记卡
        CardGradientPreset(
            id = "cmb_mc_debit",
            name = "招行万事达",
            subtitle = "藏蓝黑金几何",
            colors = listOf(Color(0xFF0E234E), Color(0xFF0A1734), Color(0xFF090C16)),
            accentColor = Color(0xFFE5C07B),
            glowColor = Color(0x403B82F6),
            borderColors = listOf(
                Color(0xFFE5C07B).copy(alpha = 0.55f),
                Color(0xFF60A5FA).copy(alpha = 0.18f),
                Color(0xFFD4AF37).copy(alpha = 0.40f)
            ),
            texture = CardTextureStyle.GEOMETRIC_LATTICE,
            layout = CardFrontLayout.CMB_MASTERCARD_DEBIT,
            chipFinish = ChipFinish.SILVER,
            defaultNetwork = CardNetwork.MASTERCARD,
            defaultCardType = CardType.DEBIT
        ),
        // 3. 香港众安 ZA Bank Visa 卡
        CardGradientPreset(
            id = "za_green",
            name = "众安 ZA",
            subtitle = "薄荷青绿现代",
            colors = listOf(Color(0xFF14D890), Color(0xFF05AD7A), Color(0xFF047157)),
            accentColor = Color(0xFFA7F3D0),
            glowColor = Color(0x555EEAD4),
            borderColors = listOf(
                Color.White.copy(alpha = 0.60f),
                Color(0xFFA7F3D0).copy(alpha = 0.18f),
                Color.White.copy(alpha = 0.35f)
            ),
            texture = CardTextureStyle.ZA_MODERN,
            layout = CardFrontLayout.ZA_BANK_VISA,
            chipFinish = ChipFinish.SILVER,
            defaultNetwork = CardNetwork.VISA,
            defaultCardType = CardType.DEBIT
        ),
        // 4. 招行信用卡（尊贵黑金/深炭灰磨砂 + 金色微光边框）
        CardGradientPreset(
            id = "black_gold",
            name = "招行黑金",
            subtitle = "炭灰磨砂金边",
            colors = listOf(Color(0xFF28272B), Color(0xFF18181B), Color(0xFF0B0B0D)),
            accentColor = Color(0xFFF3C669),
            glowColor = Color(0x38EAB308),
            borderColors = listOf(
                Color(0xFFFDE68A).copy(alpha = 0.82f),
                Color(0xFFB4832E).copy(alpha = 0.38f),
                Color(0xFFF5D07A).copy(alpha = 0.72f)
            ),
            borderWidthDp = 1.4f,
            texture = CardTextureStyle.MATTE_FROSTED,
            layout = CardFrontLayout.CMB_BLACK_GOLD,
            chipFinish = ChipFinish.GOLD,
            defaultCardType = CardType.CREDIT
        ),
        // 5. 交通卡 / 八达通风格（浅灰白 + 彩带，隐藏芯片）
        CardGradientPreset(
            id = "transit_octopus",
            name = "交通/八达通",
            subtitle = "清爽彩带无芯片",
            colors = listOf(Color(0xFFF6F8FA), Color(0xFFE8EEF4), Color(0xFFDCE4EE)),
            accentColor = Color(0xFFF97316),
            glowColor = Color(0x3338BDF8),
            borderColors = listOf(
                Color.White.copy(alpha = 0.92f),
                Color(0xFF94A3B8).copy(alpha = 0.25f),
                Color(0xFFF97316).copy(alpha = 0.32f)
            ),
            borderWidthDp = 1.1f,
            texture = CardTextureStyle.TRANSIT_RIBBON,
            layout = CardFrontLayout.TRANSIT_OCTOPUS,
            chipFinish = ChipFinish.NONE,
            isLightSurface = true,
            defaultNetwork = CardNetwork.OTHER,
            defaultCardType = CardType.TRANSIT
        ),
        // 其他经典配色（保留向下兼容）
        CardGradientPreset(
            id = "deep_blue",
            name = "皇家深蓝",
            subtitle = "经典蓝金",
            colors = listOf(Color(0xFF1D4ED8), Color(0xFF102A63), Color(0xFF071330)),
            accentColor = Color(0xFF93C5FD),
            glowColor = Color(0x553B82F6),
            chipFinish = ChipFinish.SILVER
        ),
        CardGradientPreset(
            id = "nebula_purple",
            name = "星河紫",
            subtitle = "霓虹深紫",
            colors = listOf(Color(0xFF6D28D9), Color(0xFF3B1A78), Color(0xFF170B33)),
            accentColor = Color(0xFFC4B5FD),
            glowColor = Color(0x55A78BFA),
            chipFinish = ChipFinish.SILVER
        ),
        CardGradientPreset(
            id = "titanium_silver",
            name = "钛银灰",
            subtitle = "拉丝钛金",
            colors = listOf(Color(0xFF64748B), Color(0xFF334155), Color(0xFF111827)),
            accentColor = Color(0xFFE2E8F0),
            glowColor = Color(0x44CBD5E1),
            texture = CardTextureStyle.BRUSHED_METAL,
            chipFinish = ChipFinish.SILVER
        ),
        CardGradientPreset(
            id = "amber_sunset",
            name = "琥珀金",
            subtitle = "鎏金质感",
            colors = listOf(Color(0xFFD97706), Color(0xFF92400E), Color(0xFF3B1506)),
            accentColor = Color(0xFFFDE68A),
            glowColor = Color(0x55F59E0B),
            chipFinish = ChipFinish.GOLD
        )
    )

    val commonPlatformTags: List<String> = listOf(
        "微信",
        "支付宝",
        "App Store",
        "Apple Pay",
        "小米钱包",
        "美团",
        "京东",
        "抖音",
        "拼多多",
        "AlipayHK",
        "Steam",
        "滴滴"
    )

    fun presetById(id: String): CardGradientPreset =
        gradientPresets.firstOrNull { it.id == id } ?: gradientPresets.first()
}

/**
 * 卡面材质纹理绘制层（120Hz 硬件加速 Canvas）：
 * - BRUSHED_METAL：金属拉丝横纹 + 丝绸光泽
 * - GEOMETRIC_LATTICE：几何菱形暗纹（招行万事达借记卡）
 * - ZA_MODERN：现代折面柔光（众安 ZA Bank）
 * - MATTE_FROSTED：炭灰黑金磨砂微粒 + 鎏金微光（招行黑金信用卡）
 * - TRANSIT_RIBBON：八达通/交通卡多色彩带流线
 */
fun DrawScope.drawCardTexture(preset: CardGradientPreset) {
    when (preset.texture) {
        CardTextureStyle.BRUSHED_METAL -> {
            // 细腻横向金属拉丝纹理
            val step = 3.2.dp.toPx()
            var y = 0f
            var index = 0
            while (y < size.height) {
                val alpha = if (index % 3 == 0) 0.045f else 0.022f
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 0.8.dp.toPx()
                )
                y += step
                index++
            }
            // 斜向丝绸高光带
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.14f),
                        Color.Transparent,
                        Color.White.copy(alpha = 0.06f)
                    ),
                    start = Offset(size.width * 0.15f, 0f),
                    end = Offset(size.width * 0.85f, size.height)
                )
            )
        }

        CardTextureStyle.GEOMETRIC_LATTICE -> {
            // 细腻几何斜向网格暗纹 + 菱形微光
            val spacing = 22.dp.toPx()
            val lineColor = Color(0xFFE5C07B).copy(alpha = 0.065f)
            val stroke = 0.7.dp.toPx()
            var x = -size.height
            while (x < size.width + size.height) {
                drawLine(
                    color = lineColor,
                    start = Offset(x, 0f),
                    end = Offset(x + size.height, size.height),
                    strokeWidth = stroke
                )
                drawLine(
                    color = Color(0xFF93C5FD).copy(alpha = 0.05f),
                    start = Offset(x + size.height, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = stroke
                )
                x += spacing
            }
            // 右侧低调暗金斜角几何折影
            val facet = Path().apply {
                moveTo(size.width * 0.56f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width, size.height)
                lineTo(size.width * 0.38f, size.height)
                close()
            }
            drawPath(
                path = facet,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFE5C07B).copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    start = Offset(size.width * 0.5f, 0f),
                    end = Offset(size.width, size.height)
                )
            )
        }

        CardTextureStyle.ZA_MODERN -> {
            // 众安现代斜向薄荷光面与圆润极简弧光
            val diagonalPanel = Path().apply {
                moveTo(size.width * 0.52f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width, size.height * 0.78f)
                lineTo(size.width * 0.32f, size.height)
                close()
            }
            drawPath(
                path = diagonalPanel,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.16f),
                        Color(0xFF6EE7B7).copy(alpha = 0.05f)
                    ),
                    start = Offset(size.width * 0.4f, 0f),
                    end = Offset(size.width, size.height)
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.18f, size.height * 0.16f),
                    radius = size.width * 0.48f
                ),
                radius = size.width * 0.48f,
                center = Offset(size.width * 0.18f, size.height * 0.16f)
            )
        }

        CardTextureStyle.MATTE_FROSTED -> {
            // 深炭灰磨砂微粒感（确定性伪随机点阵，零内存开销）
            val stepX = 11.dp.toPx()
            val stepY = 11.dp.toPx()
            var row = 0
            var y = 4f
            while (y < size.height) {
                var col = 0
                var x = 4f
                while (x < size.width) {
                    val hash = ((row * 37 + col * 73) xor (row * 13)) and 0xF
                    if (hash < 5) {
                        val dotColor = if (hash == 0) {
                            Color(0xFFF3C669).copy(alpha = 0.09f)
                        } else {
                            Color.White.copy(alpha = 0.038f)
                        }
                        drawCircle(
                            color = dotColor,
                            radius = 0.9.dp.toPx(),
                            center = Offset(x + (hash * 1.1f), y + ((hash % 3) * 1.2f))
                        )
                    }
                    x += stepX
                    col++
                }
                y += stepY
                row++
            }
            // 右上角香槟金柔光与极细金色装饰斜线
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFF3C669).copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(size.width * 0.86f, size.height * 0.14f),
                    radius = size.width * 0.52f
                ),
                radius = size.width * 0.52f,
                center = Offset(size.width * 0.86f, size.height * 0.14f)
            )
        }

        CardTextureStyle.TRANSIT_RIBBON -> {
            // 清爽八达通/交通卡流动渐变彩带（橙红 -> 琥珀 -> 翡翠绿 -> 晴空蓝）
            val ribbonWidth = size.height * 0.14f
            val ribbons = listOf(
                Pair(0.56f, listOf(Color(0xFFF97316), Color(0xFFFB923C))),
                Pair(0.68f, listOf(Color(0xFFF59E0B), Color(0xFFFACC15))),
                Pair(0.80f, listOf(Color(0xFF10B981), Color(0xFF34D399))),
                Pair(0.92f, listOf(Color(0xFF0EA5E9), Color(0xFF38BDF8)))
            )
            ribbons.forEachIndexed { idx, (startFactor, colors) ->
                val band = Path().apply {
                    val yStart = size.height * startFactor
                    val yMid = size.height * (startFactor - 0.28f)
                    val yEnd = size.height * (startFactor - 0.55f)
                    moveTo(-20f, yStart)
                    cubicTo(
                        size.width * 0.32f, yStart + 8f,
                        size.width * 0.62f, yMid,
                        size.width + 20f, yEnd
                    )
                    lineTo(size.width + 20f, yEnd + ribbonWidth * 0.85f)
                    cubicTo(
                        size.width * 0.62f, yMid + ribbonWidth * 0.9f,
                        size.width * 0.32f, yStart + ribbonWidth,
                        -20f, yStart + ribbonWidth * 0.9f
                    )
                    close()
                }
                drawPath(
                    path = band,
                    brush = Brush.horizontalGradient(
                        colors = colors.map { it.copy(alpha = if (idx == 0) 0.88f else 0.80f) }
                    )
                )
            }
            // 左上柔和白色磨砂留白保证文字高可读性
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.72f), Color.Transparent),
                    center = Offset(size.width * 0.22f, size.height * 0.22f),
                    radius = size.width * 0.55f
                ),
                radius = size.width * 0.55f,
                center = Offset(size.width * 0.22f, size.height * 0.22f)
            )
        }

        CardTextureStyle.CLASSIC_GLOW -> {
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
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            )
        }
    }
}

/** 香港众安 ZA Bank 现代极简左上角徽标 */
@Composable
fun ZaBrandMark(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(
                color = Color.White.copy(alpha = 0.20f),
                shape = RoundedCornerShape(8.dp)
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.55f),
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "ZA",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.2.sp
        )
    }
}

@Composable
fun CardBrandLogo(
    network: CardNetwork,
    isLightSurface: Boolean = false,
    modifier: Modifier = Modifier
) {
    when (network) {
        CardNetwork.UNIONPAY -> {
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_brand_unionpay),
                    contentDescription = "银联",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .width(46.dp)
                        .height(28.dp)
                )
            }
        }

        CardNetwork.VISA -> {
            Image(
                painter = painterResource(id = R.drawable.ic_brand_visa),
                contentDescription = "Visa",
                contentScale = ContentScale.Fit,
                modifier = modifier
                    .width(58.dp)
                    .height(22.dp)
            )
        }

        CardNetwork.MASTERCARD -> {
            Image(
                painter = painterResource(id = R.drawable.ic_brand_mastercard),
                contentDescription = "Mastercard",
                contentScale = ContentScale.Fit,
                modifier = modifier
                    .width(46.dp)
                    .height(30.dp)
            )
        }

        CardNetwork.OTHER -> {
            Text(
                text = "PASS",
                color = if (isLightSurface) Color(0xFF0F172A).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                modifier = modifier
            )
        }
    }
}

@Composable
fun EmvChipIcon(
    finish: ChipFinish = ChipFinish.GOLD,
    modifier: Modifier = Modifier
) {
    if (finish == ChipFinish.NONE) return
    val isGold = finish == ChipFinish.GOLD
    Canvas(modifier = modifier.size(width = 42.dp, height = 31.dp)) {
        val brush = if (isGold) {
            Brush.linearGradient(
                colors = listOf(Color(0xFFFEF08A), Color(0xFFD6A445), Color(0xFF9A6B19))
            )
        } else {
            Brush.linearGradient(
                colors = listOf(Color(0xFFF8FAFC), Color(0xFFCBD5E1), Color(0xFF7B8798))
            )
        }
        drawRoundRect(
            brush = brush,
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        val lineColor = if (isGold) {
            Color(0xFF422C0C).copy(alpha = 0.45f)
        } else {
            Color(0xFF1E293B).copy(alpha = 0.38f)
        }
        val stroke = 1.dp.toPx()
        // 内部精细金属触点电路纹理
        drawLine(lineColor, Offset(size.width * 0.34f, 0f), Offset(size.width * 0.34f, size.height), stroke)
        drawLine(lineColor, Offset(size.width * 0.66f, 0f), Offset(size.width * 0.66f, size.height), stroke)
        drawLine(lineColor, Offset(0f, size.height * 0.34f), Offset(size.width * 0.34f, size.height * 0.34f), stroke)
        drawLine(lineColor, Offset(0f, size.height * 0.66f), Offset(size.width * 0.34f, size.height * 0.66f), stroke)
        drawLine(lineColor, Offset(size.width * 0.66f, size.height * 0.34f), Offset(size.width, size.height * 0.34f), stroke)
        drawLine(lineColor, Offset(size.width * 0.66f, size.height * 0.66f), Offset(size.width, size.height * 0.66f), stroke)
        drawRoundRect(
            color = lineColor,
            topLeft = Offset(size.width * 0.34f, size.height * 0.25f),
            size = Size(size.width * 0.32f, size.height * 0.50f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            style = Stroke(width = stroke)
        )
    }
}

@Composable
fun ContactlessIcon(
    tint: Color = Color.White.copy(alpha = 0.80f),
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(20.dp)) {
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
        val centerY = size.height / 2f
        val radii = listOf(size.width * 0.24f, size.width * 0.44f, size.width * 0.64f)
        radii.forEach { r ->
            drawArc(
                color = tint,
                startAngle = -42f,
                sweepAngle = 84f,
                useCenter = false,
                topLeft = Offset(size.width * 0.10f - r, centerY - r),
                size = Size(r * 2f, r * 2f),
                style = stroke
            )
        }
    }
}
