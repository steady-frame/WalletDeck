package com.walletdeck.app.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

class CardRepository(
    private val context: Context,
    private val cardDao: CardDao,
    private val preferencesManager: PreferencesManager
) {

    val allCards: Flow<List<CardEntity>> = cardDao.observeAllCards()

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
            alias = "经典白金卡 · 主力消费",
            lastFourDigits = "8866",
            network = CardNetwork.UNIONPAY.name,
            cardType = CardType.CREDIT.name,
            expiryDate = "09/29",
            billingDay = 5,
            repaymentDay = 23,
            annualFeeRule = "3600元/年，可用 10000 永久积分全额抵扣",
            perksMemo = "生日当天 10 倍积分；每年 6 次机场贵宾厅 + 1 次体检；笔笔返现每月 15 日前达标领取。",
            boundPlatforms = "微信,支付宝,小米钱包,美团",
            customerServicePhone = "400-820-5555",
            gradientId = "cmb_red",
            sortOrder = 0
        ),
        CardEntity(
            bankName = "众安银行 ZA Bank",
            alias = "ZA Card · 港币日常卡",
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
            sortOrder = 1
        ),
        CardEntity(
            bankName = "汇丰银行 HSBC",
            alias = "黑金世界之极 · 跨境返现",
            lastFourDigits = "9012",
            network = CardNetwork.MASTERCARD.name,
            cardType = CardType.CREDIT.name,
            expiryDate = "06/30",
            billingDay = 12,
            repaymentDay = 2,
            annualFeeRule = "首年免年费，当年消费满 12 笔免次年年费",
            perksMemo = "境外线上消费享 2.4% 返现；每月 1 日重置返现上限，注意达标通知。",
            boundPlatforms = "支付宝,App Store,京东,Steam",
            customerServicePhone = "95366",
            gradientId = "black_gold",
            sortOrder = 2
        )
    )
}
