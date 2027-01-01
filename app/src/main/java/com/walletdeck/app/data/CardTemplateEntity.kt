package com.walletdeck.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 个人扫描/自定义的实体卡面模板，存储于本地 Room 数据库。
 * 模板图片压缩为 WebP 存储于 context.filesDir/card_templates/。
 */
@Entity(tableName = "card_templates")
data class CardTemplateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val cardType: String = CardType.OTHER.name,
    val imageFileName: String,
    val backGradientStartArgb: Int? = null,
    val backGradientEndArgb: Int? = null,
    val accentColorArgb: Int? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun cardTypeEnum(): CardType = CardType.fromCode(cardType)
}
