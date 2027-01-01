package com.walletdeck.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class CardNetwork(val displayName: String) {
    UNIONPAY("银联"),
    VISA("Visa"),
    MASTERCARD("Mastercard"),
    OTHER("其他");

    companion object {
        fun fromCode(code: String): CardNetwork =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: OTHER
    }
}

enum class CardType(val displayName: String) {
    DEBIT("储蓄卡"),
    CREDIT("信用卡"),
    TRANSIT("交通卡"),
    FUEL("加油卡"),
    MEMBERSHIP("会员 / 储值卡"),
    OTHER("其他卡");

    val isBankCard: Boolean
        get() = this == DEBIT || this == CREDIT

    /** 仅信用卡默认展示账单日与还款日字段 */
    val supportsBillingCycle: Boolean
        get() = this == CREDIT

    /** 交通卡、加油卡、会员/储值卡与其他卡默认隐藏银行 EMV 芯片图标 */
    val hidesBankChipByDefault: Boolean
        get() = !isBankCard

    companion object {
        fun fromCode(code: String): CardType =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: CREDIT
    }
}

@Entity(tableName = "cards")
data class CardEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    /** 发卡机构 / 品牌名称，如：招商银行、岭南通、中石化、山姆会员 */
    val bankName: String,
    /** 卡片别名，如：经典白金卡、通勤交通卡 */
    val alias: String,
    /** 卡号后 4 位（或卡面识别尾号） */
    val lastFourDigits: String,
    /** 卡组织编码：UNIONPAY / VISA / MASTERCARD / OTHER */
    val network: String = CardNetwork.UNIONPAY.name,
    /** 卡类型编码：DEBIT / CREDIT / TRANSIT / FUEL / MEMBERSHIP / OTHER */
    val cardType: String = CardType.CREDIT.name,
    /** 有效期（MM/YY） */
    val expiryDate: String = "",
    /** 账单日（1-31，非信用卡可为 null） */
    val billingDay: Int? = null,
    /** 还款日（1-31，非信用卡可为 null） */
    val repaymentDay: Int? = null,
    /** 年费规则 / 有效期规则 */
    val annualFeeRule: String = "",
    /** 返现、折扣、余额或权益备忘 */
    val perksMemo: String = "",
    /** 已绑定平台标签，逗号分隔（如：微信,支付宝,App Store） */
    val boundPlatforms: String = "",
    /** 客服电话 */
    val customerServicePhone: String = "",
    /** 内置实体卡面配色方案 ID */
    val gradientId: String = "cmb_red",
    /** 内置官方高清平铺卡面 drawable 资源名（位于 res/drawable-nodpi/，非空时纯图铺满展示） */
    val builtInTemplateDrawable: String? = null,
    /** 自定义卡面背景文件名（存储于 context.filesDir/card_backgrounds/ 下） */
    val customImageFileName: String? = null,
    /** 纯卡面图片模式：开启后卡片正面隐藏默认文字、芯片与卡组织 Logo，仅展示上传/扫描的卡面 */
    val hideFrontOverlay: Boolean = false,
    /** 纯图模式下是否在右下角保留轻巧尾号/角标备注 */
    val showPureImageCornerBadge: Boolean = false,
    /** 由 Palette 自动提取的背面渐变起始色 (ARGB) */
    val customBackStartColor: Int? = null,
    /** 由 Palette 自动提取的背面渐变结束色 (ARGB) */
    val customBackEndColor: Int? = null,
    /** 由 Palette 自动提取的背面强调对比色 (ARGB) */
    val customAccentColor: Int? = null,
    /** 卡叠自定义排序权重（越小越靠上） */
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun networkEnum(): CardNetwork = CardNetwork.fromCode(network)

    fun cardTypeEnum(): CardType = CardType.fromCode(cardType)

    fun boundPlatformList(): List<String> =
        boundPlatforms
            .split(",", "，", "|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
}
