package com.walletdeck.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.walletdeck.app.R
import com.walletdeck.app.data.CardNetwork

data class CardGradientPreset(
    val id: String,
    val name: String,
    val colors: List<Color>,
    val accentColor: Color,
    val glowColor: Color
)

object CardAssets {

    val gradientPresets: List<CardGradientPreset> = listOf(
        CardGradientPreset(
            id = "cmb_red",
            name = "招行红",
            colors = listOf(Color(0xFFB91C33), Color(0xFF7C0D1F), Color(0xFF3A0610)),
            accentColor = Color(0xFFFDA4AF),
            glowColor = Color(0x55FB7185)
        ),
        CardGradientPreset(
            id = "deep_blue",
            name = "深蓝",
            colors = listOf(Color(0xFF1D4ED8), Color(0xFF102A63), Color(0xFF071330)),
            accentColor = Color(0xFF93C5FD),
            glowColor = Color(0x553B82F6)
        ),
        CardGradientPreset(
            id = "za_green",
            name = "众安绿",
            colors = listOf(Color(0xFF059669), Color(0xFF0F766E), Color(0xFF052E2B)),
            accentColor = Color(0xFF6EE7B7),
            glowColor = Color(0x5534D399)
        ),
        CardGradientPreset(
            id = "black_gold",
            name = "黑金",
            colors = listOf(Color(0xFF27241D), Color(0xFF18181B), Color(0xFF09090B)),
            accentColor = Color(0xFFF3C669),
            glowColor = Color(0x44EAB308)
        ),
        CardGradientPreset(
            id = "nebula_purple",
            name = "星河紫",
            colors = listOf(Color(0xFF6D28D9), Color(0xFF3B1A78), Color(0xFF170B33)),
            accentColor = Color(0xFFC4B5FD),
            glowColor = Color(0x55A78BFA)
        ),
        CardGradientPreset(
            id = "titanium_silver",
            name = "钛银灰",
            colors = listOf(Color(0xFF64748B), Color(0xFF334155), Color(0xFF111827)),
            accentColor = Color(0xFFE2E8F0),
            glowColor = Color(0x44CBD5E1)
        ),
        CardGradientPreset(
            id = "amber_sunset",
            name = "琥珀金",
            colors = listOf(Color(0xFFD97706), Color(0xFF92400E), Color(0xFF3B1506)),
            accentColor = Color(0xFFFDE68A),
            glowColor = Color(0x55F59E0B)
        ),
        CardGradientPreset(
            id = "aurora_teal",
            name = "极光青",
            colors = listOf(Color(0xFF0284C7), Color(0xFF0F5E6D), Color(0xFF082236)),
            accentColor = Color(0xFF7DD3FC),
            glowColor = Color(0x5538BDF8)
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

@Composable
fun CardBrandLogo(
    network: CardNetwork,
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
                    .width(56.dp)
                    .height(20.dp)
            )
        }

        CardNetwork.MASTERCARD -> {
            Image(
                painter = painterResource(id = R.drawable.ic_brand_mastercard),
                contentDescription = "Mastercard",
                contentScale = ContentScale.Fit,
                modifier = modifier
                    .width(44.dp)
                    .height(28.dp)
            )
        }

        CardNetwork.OTHER -> {
            Text(
                text = "CARD",
                color = Color.White.copy(alpha = 0.85f),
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
    tintGold: Boolean = true,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(width = 40.dp, height = 30.dp)) {
        val brush = if (tintGold) {
            Brush.linearGradient(
                colors = listOf(Color(0xFFFDE68A), Color(0xFFD4A346), Color(0xFFA16207))
            )
        } else {
            Brush.linearGradient(
                colors = listOf(Color(0xFFF1F5F9), Color(0xFF94A3B8), Color(0xFF64748B))
            )
        }
        drawRoundRect(
            brush = brush,
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        val lineColor = Color(0xFF3F2E12).copy(alpha = 0.45f)
        val stroke = 1.dp.toPx()
        // 内部芯片电路纹理
        drawLine(lineColor, Offset(size.width * 0.34f, 0f), Offset(size.width * 0.34f, size.height), stroke)
        drawLine(lineColor, Offset(size.width * 0.66f, 0f), Offset(size.width * 0.66f, size.height), stroke)
        drawLine(lineColor, Offset(0f, size.height * 0.34f), Offset(size.width * 0.34f, size.height * 0.34f), stroke)
        drawLine(lineColor, Offset(0f, size.height * 0.66f), Offset(size.width * 0.34f, size.height * 0.66f), stroke)
        drawLine(lineColor, Offset(size.width * 0.66f, size.height * 0.34f), Offset(size.width, size.height * 0.34f), stroke)
        drawLine(lineColor, Offset(size.width * 0.66f, size.height * 0.66f), Offset(size.width, size.height * 0.66f), stroke)
    }
}

@Composable
fun ContactlessIcon(
    tint: Color = Color.White.copy(alpha = 0.78f),
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(20.dp)) {
        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
        val centerY = size.height / 2f
        val radii = listOf(size.width * 0.25f, size.width * 0.45f, size.width * 0.65f)
        radii.forEach { r ->
            drawArc(
                color = tint,
                startAngle = -42f,
                sweepAngle = 84f,
                useCenter = false,
                topLeft = Offset(size.width * 0.1f - r, centerY - r),
                size = Size(r * 2f, r * 2f),
                style = stroke
            )
        }
    }
}
