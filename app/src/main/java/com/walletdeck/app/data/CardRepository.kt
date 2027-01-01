package com.walletdeck.app.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

class CardRepository(
    private val context: Context,
    private val cardDao: CardDao,
    private val cardTemplateDao: CardTemplateDao,
    private val preferencesManager: PreferencesManager
) {

    val allCards: Flow<List<CardEntity>> = cardDao.observeAllCards()
    val allTemplates: Flow<List<CardTemplateEntity>> = cardTemplateDao.observeAllTemplates()

    suspend fun saveTemplate(template: CardTemplateEntity): Long =
        cardTemplateDao.insertTemplate(template)

    suspend fun deleteTemplate(template: CardTemplateEntity) {
        cardTemplateDao.deleteTemplate(template)
        ImageStorage.deleteTemplateImage(context, template.imageFileName)
    }

    suspend fun ensureInitialDemoCards() {
        if (!preferencesManager.hasSeededDemoCards && cardDao.getCardCount() == 0) {
            cardDao.insertCards(defaultDemoCards())
            preferencesManager.hasSeededDemoCards = true
        }
    }

    suspend fun getAllCardsOnce(): List<CardEntity> = cardDao.getAllCardsOnce()

    suspend fun saveCard(card: CardEntity) {
        val now = System.currentTimeMillis()
        if (card.id == 0L) {
            val nextOrder = (cardDao.getMaxSortOrder() ?: -1) + 1
            cardDao.insertCard(
                card.copy(
                    sortOrder = nextOrder,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            val existing = cardDao.getCardById(card.id)
            if (existing != null &&
                existing.customImageFileName != null &&
                existing.customImageFileName != card.customImageFileName
            ) {
                ImageStorage.deleteImage(context, existing.customImageFileName)
            }
            cardDao.updateCard(card.copy(updatedAt = now))
        }
    }

    suspend fun deleteCard(card: CardEntity) {
        cardDao.deleteCard(card)
        ImageStorage.deleteImage(context, card.customImageFileName)
    }

    suspend fun moveCard(cards: List<CardEntity>, cardId: Long, delta: Int) {
        val index = cards.indexOfFirst { it.id == cardId }
        val targetIndex = index + delta
        if (index == -1 || targetIndex !in cards.indices) return

        val reordered = cards.toMutableList()
        val moved = reordered.removeAt(index)
        reordered.add(targetIndex, moved)

        val now = System.currentTimeMillis()
        val updated = reordered.mapIndexed { idx, item ->
            item.copy(sortOrder = idx, updatedAt = now)
        }
        cardDao.updateCards(updated)
    }

    suspend fun importCards(importedCards: List<CardEntity>, replaceExisting: Boolean) {
        if (replaceExisting) {
            val oldCards = cardDao.getAllCardsOnce()
            val keptFiles = importedCards.mapNotNull { it.customImageFileName }.toSet()
            oldCards.forEach { old ->
                if (old.customImageFileName != null && old.customImageFileName !in keptFiles) {
                    ImageStorage.deleteImage(context, old.customImageFileName)
                }
            }
            cardDao.replaceAllCards(
                importedCards.mapIndexed { idx, card -> card.copy(sortOrder = idx) }
            )
        } else {
            val startOrder = (cardDao.getMaxSortOrder() ?: -1) + 1
            cardDao.insertCards(
                importedCards.mapIndexed { idx, card ->
                    card.copy(id = 0L, sortOrder = startOrder + idx)
                }
            )
        }
    }

    private fun defaultDemoCards(): List<CardEntity> = listOf(
        CardEntity(
            bankName = "招商银行",
            alias = "一卡通 · 经典银联储蓄卡",
            lastFourDigits = "8866",
            network = CardNetwork.UNIONPAY.name,
            cardType = CardType.DEBIT.name,
            expiryDate = "09/29",
            billingDay = null,
            repaymentDay = null,
            annualFeeRule = "免账户管理费与年费",
            perksMemo = "日常工资与跨行免费转账主力卡；金葵花体系达标享网点 VIP。",
            boundPlatforms = "微信,支付宝,小米钱包,美团",
            customerServicePhone = "95555",
            gradientId = "cmb_red",
            builtInTemplateDrawable = "tpl_cmb_unionpay_debit",
            showPureImageCornerBadge = true,
            customBackStartColor = 0xFF510C18.toInt(),
            customBackEndColor = 0xFF16070B.toInt(),
            customAccentColor = 0xFFFDA4AF.toInt(),
            sortOrder = 0
        ),
        CardEntity(
            bankName = "众安银行 ZA Bank",
            alias = "ZA Card · 港币 Visa 卡",
            lastFourDigits = "5201",
            network = CardNetwork.VISA.name,
            cardType = CardType.DEBIT.name,
            expiryDate = "11/28",
            billingDay = null,
            repaymentDay = null,
            annualFeeRule = "终身免年费，境外无货币转换费",
            perksMemo = "最劲抽最高 200% 回赠；App Store / 港区订阅扣款专用，周五额外返现。",
            boundPlatforms = "App Store,Apple Pay,AlipayHK",
            customerServicePhone = "+852 3665 3665",
            gradientId = "za_green",
            builtInTemplateDrawable = "tpl_za_bank_visa",
            showPureImageCornerBadge = true,
            customBackStartColor = 0xFF064E3B.toInt(),
            customBackEndColor = 0xFF051E19.toInt(),
            customAccentColor = 0xFF6EE7B7.toInt(),
            sortOrder = 1
        ),
        CardEntity(
            bankName = "招商银行",
            alias = "全币种黑金 Visa Signature",
            lastFourDigits = "9012",
            network = CardNetwork.VISA.name,
            cardType = CardType.CREDIT.name,
            expiryDate = "06/30",
            billingDay = 5,
            repaymentDay = 23,
            annualFeeRule = "有效期内免年费，境外免货币转换费",
            perksMemo = "生日当天 10 倍积分；境外线上消费享返现，每月 15 日前查看笔笔返现达标。",
            boundPlatforms = "支付宝,App Store,京东,Steam",
            customerServicePhone = "400-820-5555",
            gradientId = "black_gold",
            builtInTemplateDrawable = "tpl_cmb_credit_visa",
            showPureImageCornerBadge = true,
            customBackStartColor = 0xFF221D15.toInt(),
            customBackEndColor = 0xFF0B0B0D.toInt(),
            customAccentColor = 0xFFF3C669.toInt(),
            sortOrder = 2
        )
    )
}
