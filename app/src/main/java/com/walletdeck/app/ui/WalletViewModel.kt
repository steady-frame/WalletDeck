package com.walletdeck.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.walletdeck.app.data.BackupManager
import com.walletdeck.app.data.CardEntity
import com.walletdeck.app.data.CardNetwork
import com.walletdeck.app.data.CardRepository
import com.walletdeck.app.data.CardTemplateEntity
import com.walletdeck.app.data.CardType
import com.walletdeck.app.data.PreferencesManager
import com.walletdeck.app.data.WalletDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WalletUiState(
    val allCards: List<CardEntity> = emptyList(),
    val filteredCards: List<CardEntity> = emptyList(),
    val templates: List<CardTemplateEntity> = emptyList(),
    val selectedNetwork: CardNetwork? = null,
    val selectedCardType: CardType? = null,
    val expandedCardId: Long? = null,
    val flippedCardIds: Set<Long> = emptySet(),
    val revealedCardIds: Set<Long> = emptySet(),
    val biometricLockEnabled: Boolean = true,
    val screenshotProtectionEnabled: Boolean = true,
    val isBusy: Boolean = false
)

class WalletViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesManager = PreferencesManager(application)
    private val database = WalletDatabase.getInstance(application)
    private val repository = CardRepository(
        context = application,
        cardDao = database.cardDao(),
        cardTemplateDao = database.cardTemplateDao(),
        preferencesManager = preferencesManager
    )

    private val selectedNetwork = MutableStateFlow<CardNetwork?>(null)
    private val selectedCardType = MutableStateFlow<CardType?>(null)
    private val expandedCardId = MutableStateFlow<Long?>(null)
    private val flippedCardIds = MutableStateFlow<Set<Long>>(emptySet())
    private val revealedCardIds = MutableStateFlow<Set<Long>>(emptySet())
    private val biometricLockEnabled = MutableStateFlow(preferencesManager.biometricLockEnabled)
    private val screenshotProtectionEnabled = MutableStateFlow(preferencesManager.screenshotProtectionEnabled)
    private val isBusy = MutableStateFlow(false)

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private data class FilterAndSelection(
        val network: CardNetwork?,
        val cardType: CardType?,
        val expandedId: Long?,
        val flipped: Set<Long>,
        val revealed: Set<Long>
    )

    private data class SettingsAndBusy(
        val bioEnabled: Boolean,
        val secureEnabled: Boolean,
        val busy: Boolean
    )

    private val filterAndSelectionFlow = combine(
        selectedNetwork,
        selectedCardType,
        expandedCardId,
        flippedCardIds,
        revealedCardIds
    ) { network, cardType, expandedId, flipped, revealed ->
        FilterAndSelection(network, cardType, expandedId, flipped, revealed)
    }

    private val settingsAndBusyFlow = combine(
        biometricLockEnabled,
        screenshotProtectionEnabled,
        isBusy
    ) { bioEnabled, secureEnabled, busy ->
        SettingsAndBusy(bioEnabled, secureEnabled, busy)
    }

    val uiState: StateFlow<WalletUiState> = combine(
        repository.allCards,
        repository.allTemplates,
        filterAndSelectionFlow,
        settingsAndBusyFlow
    ) { cards, templates, selection, settings ->
        val filtered = cards.filter { card ->
            val matchNetwork = selection.network == null || card.networkEnum() == selection.network
            val matchType = selection.cardType == null || card.cardTypeEnum() == selection.cardType
            matchNetwork && matchType
        }

        val validExpandedId = selection.expandedId?.takeIf { id -> filtered.any { it.id == id } }

        WalletUiState(
            allCards = cards,
            filteredCards = filtered,
            templates = templates,
            selectedNetwork = selection.network,
            selectedCardType = selection.cardType,
            expandedCardId = validExpandedId,
            flippedCardIds = selection.flipped,
            revealedCardIds = selection.revealed,
            biometricLockEnabled = settings.bioEnabled,
            screenshotProtectionEnabled = settings.secureEnabled,
            isBusy = settings.busy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WalletUiState(
            biometricLockEnabled = preferencesManager.biometricLockEnabled,
            screenshotProtectionEnabled = preferencesManager.screenshotProtectionEnabled
        )
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialDemoCards()
        }
    }

    fun selectNetworkFilter(network: CardNetwork?) {
        selectedNetwork.value = network
        expandedCardId.value = null
    }

    fun selectCardTypeFilter(cardType: CardType?) {
        selectedCardType.value = cardType
        expandedCardId.value = null
    }

    fun expandCard(cardId: Long) {
        expandedCardId.value = cardId
    }

    fun collapseCard() {
        val current = expandedCardId.value
        expandedCardId.value = null
        if (current != null) {
            // 收起卡片时自动恢复正面与隐藏敏感信息
            flippedCardIds.update { it - current }
            revealedCardIds.update { it - current }
        }
    }

    fun toggleFlip(cardId: Long) {
        flippedCardIds.update { set ->
            if (cardId in set) set - cardId else set + cardId
        }
    }

    fun toggleSensitiveInfo(cardId: Long) {
        revealedCardIds.update { set ->
            if (cardId in set) set - cardId else set + cardId
        }
    }

    fun saveCard(card: CardEntity, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveCard(card)
            _toastMessage.value = if (card.id == 0L) "已添加卡片「${card.alias}」" else "已更新卡片「${card.alias}」"
            onComplete()
        }
    }

    fun deleteCard(card: CardEntity) {
        viewModelScope.launch {
            if (expandedCardId.value == card.id) {
                expandedCardId.value = null
            }
            flippedCardIds.update { it - card.id }
            revealedCardIds.update { it - card.id }
            repository.deleteCard(card)
            _toastMessage.value = "已删除卡片「${card.alias}」"
        }
    }

    fun moveCard(cardId: Long, delta: Int) {
        viewModelScope.launch {
            val currentAll = uiState.value.allCards
            repository.moveCard(currentAll, cardId, delta)
        }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        preferencesManager.biometricLockEnabled = enabled
        biometricLockEnabled.value = enabled
    }

    fun setScreenshotProtectionEnabled(enabled: Boolean) {
        preferencesManager.screenshotProtectionEnabled = enabled
        screenshotProtectionEnabled.value = enabled
    }

    fun exportEncryptedBackup(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            isBusy.value = true
            val cards = repository.getAllCardsOnce()
            val result = BackupManager.exportEncryptedBackup(
                context = getApplication(),
                targetUri = uri,
                cards = cards,
                passphrase = passphrase
            )
            isBusy.value = false
            result.onSuccess { count ->
                _toastMessage.value = "已安全导出 $count 张卡片（AES-256-GCM 加密）"
            }.onFailure { err ->
                _toastMessage.value = err.message ?: "导出备份失败"
            }
        }
    }

    fun importEncryptedBackup(uri: Uri, passphrase: String, replaceExisting: Boolean) {
        viewModelScope.launch {
            isBusy.value = true
            val result = BackupManager.importEncryptedBackup(
                context = getApplication(),
                sourceUri = uri,
                passphrase = passphrase
            )
            result.onSuccess { imported ->
                repository.importCards(imported, replaceExisting = replaceExisting)
                expandedCardId.value = null
                _toastMessage.value = if (replaceExisting) {
                    "已覆盖恢复 ${imported.size} 张卡片"
                } else {
                    "已合并导入 ${imported.size} 张卡片"
                }
            }.onFailure { err ->
                _toastMessage.value = err.message ?: "导入备份失败"
            }
            isBusy.value = false
        }
    }

    fun saveTemplate(template: CardTemplateEntity) {
        viewModelScope.launch {
            repository.saveTemplate(template)
        }
    }

    fun deleteTemplate(template: CardTemplateEntity) {
        viewModelScope.launch {
            repository.deleteTemplate(template)
            _toastMessage.value = "已删除模板「${template.name}」"
        }
    }

    fun showMessage(msg: String) {
        _toastMessage.value = msg
    }

    fun clearMessage() {
        _toastMessage.value = null
    }
}
