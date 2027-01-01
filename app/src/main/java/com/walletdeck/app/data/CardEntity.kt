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
    CREDIT("信用卡");

    companion object {
        fun fromCode(code: String): CardType =
            entries.firstOrNull { it.name.equals(code, ignoreCase = true) } ?: CREDIT
    }
}

@Entity(tableName = "cards")
data class CardEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    /** 发卡银行名称，如：招商银行、众安银行 */
    val bankName: String,
    /** 卡片别名，如：经典白金卡、黑金返现卡 */
    val alias: String,
    /** 卡号后 4 位 */
    val lastFourDigits: String,
    /** 卡组织编码：UNIONPAY / VISA / MASTERCARD / OTHER */
    val network: String = CardNetwork.UNIONPAY.name,
    /** 卡类型编码：DEBIT / CREDIT */
    val cardType: String = CardType.CREDIT.name,
    /** 有效期（MM/YY） */
    val expiryDate: String = "",
    /** 账单日（1-31，储蓄卡可为 null） */
    val billingDay: Int? = null,
    /** 还款日（1-31，储蓄卡可为 null） */
    val repaymentDay: Int? = null,
    /** 年费规则 */
    val annualFeeRule: String = "",
    /** 返现与权益备忘（如最红星期五、笔笔返现达标时间） */
    val perksMemo: String = "",
    /** 已绑定平台标签，逗号分隔（如：微信,支付宝,App Store） */
    val boundPlatforms: String = "",
    /** 客服电话 */
    val customerServicePhone: String = "",
    /** 内置渐变配色方案 ID */
    val gradientId: String = "cmb_red",
    /** 自定义卡面背景文件名（存储于 context.filesDir/card_backgrounds/ 下） */
    val customImageFileName: String? = null,
    /** 纯卡面图片模式：开启后卡片正面隐藏默认文字、芯片与卡组织 Logo，仅展示上传的自定义卡面 */
    val hideFrontOverlay: Boolean = false,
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
