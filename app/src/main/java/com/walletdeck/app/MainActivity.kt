package com.walletdeck.app

import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.walletdeck.app.data.CardEntity
import com.walletdeck.app.data.CardType
import com.walletdeck.app.data.PreferencesManager
import com.walletdeck.app.ui.CardEditScreen
import com.walletdeck.app.ui.CardScanResult
import com.walletdeck.app.ui.CardScannerScreen
import com.walletdeck.app.ui.WalletScreen
import com.walletdeck.app.ui.WalletViewModel
import com.walletdeck.app.ui.theme.WalletColors
import com.walletdeck.app.ui.theme.WalletDeckTheme

private sealed interface AppRoute {
    data object Wallet : AppRoute
    data class EditCard(val card: CardEntity?) : AppRoute
}

/**
 * MainActivity 继承自 FragmentActivity 以完整支持 androidx.biometric.BiometricPrompt：
 * - 适配小米 14（Android 14 / HyperOS）120Hz 高刷新率与沉浸式全面屏
 * - 冷启动及后台切回自动锁定，支持指纹/面容及设备锁屏密码降级解锁
 * - 调用系统 Photo Picker / SAF 文件选择器返回时智能豁免二次锁定
 */
class MainActivity : FragmentActivity() {

    private val viewModel: WalletViewModel by viewModels()
    private lateinit var preferencesManager: PreferencesManager

    private var isUnlocked by mutableStateOf(false)
    private var authErrorMessage by mutableStateOf<String?>(null)
    private var currentRoute by mutableStateOf<AppRoute>(AppRoute.Wallet)

    // 实体卡扫描覆盖层状态：从编辑页进入时保留底层已填写表单不丢失
    private var showScannerOverlay by mutableStateOf(false)
    private var scannerInitialCardType by mutableStateOf(CardType.TRANSIT)
    private var pendingScanResult by mutableStateOf<CardScanResult?>(null)

    // 打开系统相册或 SAF 选择器时，避免切回应用误触发重新上锁
    private var suppressNextBackgroundLock = false
    private var isPromptShowing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        preferencesManager = PreferencesManager(this)
        isUnlocked = !preferencesManager.biometricLockEnabled || !canUseDeviceAuth()

        // 沉浸式深色状态栏与导航栏（适配小米 14 全面屏手势条）
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        // 请求屏幕最高刷新率（小米 14 自动启用 120Hz LTPO 高刷）
        requestHighRefreshRate()
        applyScreenshotProtection(preferencesManager.screenshotProtectionEnabled)

        setContent {
            WalletDeckTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

                LaunchedEffect(uiState.screenshotProtectionEnabled) {
                    applyScreenshotProtection(uiState.screenshotProtectionEnabled)
                }

                if (!isUnlocked && uiState.biometricLockEnabled) {
                    BiometricLockScreen(
                        errorMessage = authErrorMessage,
                        onUnlockClick = { triggerBiometricUnlock() }
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = currentRoute,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "wallet_route_transition"
                        ) { route ->
                            when (route) {
                                is AppRoute.Wallet -> {
                                    WalletScreen(
                                        uiState = uiState,
                                        toastMessage = toastMessage,
                                        onClearToast = viewModel::clearMessage,
                                        onSelectNetwork = viewModel::selectNetworkFilter,
                                        onSelectCardType = viewModel::selectCardTypeFilter,
                                        onExpandCard = viewModel::expandCard,
                                        onCollapseCard = viewModel::collapseCard,
                                        onToggleFlip = viewModel::toggleFlip,
                                        onToggleSensitive = viewModel::toggleSensitiveInfo,
                                        onScanCard = {
                                            scannerInitialCardType = uiState.selectedCardType ?: CardType.TRANSIT
                                            showScannerOverlay = true
                                        },
                                        onAddCard = { currentRoute = AppRoute.EditCard(null) },
                                        onEditCard = { card -> currentRoute = AppRoute.EditCard(card) },
                                        onDeleteCard = viewModel::deleteCard,
                                        onMoveCard = viewModel::moveCard,
                                        onToggleBiometricLock = { enabled ->
                                            viewModel.setBiometricLockEnabled(enabled)
                                            if (!enabled) {
                                                isUnlocked = true
                                            }
                                        },
                                        onToggleScreenshotProtection = viewModel::setScreenshotProtectionEnabled,
                                        onExportBackup = viewModel::exportEncryptedBackup,
                                        onImportBackup = viewModel::importEncryptedBackup,
                                        onCopyMessage = viewModel::showMessage,
                                        onLaunchingExternalPicker = { suppressNextBackgroundLock = true }
                                    )
                                }

                                is AppRoute.EditCard -> {
                                    CardEditScreen(
                                        initialCard = route.card,
                                        templates = uiState.templates,
                                        pendingScanResult = pendingScanResult,
                                        onConsumeScanResult = { pendingScanResult = null },
                                        onOpenScanner = { currentType ->
                                            scannerInitialCardType = currentType
                                            showScannerOverlay = true
                                        },
                                        onDeleteTemplate = viewModel::deleteTemplate,
                                        onBack = {
                                            pendingScanResult = null
                                            currentRoute = AppRoute.Wallet
                                        },
                                        onSave = { updatedCard ->
                                            viewModel.saveCard(updatedCard) {
                                                pendingScanResult = null
                                                currentRoute = AppRoute.Wallet
                                            }
                                        },
                                        onLaunchingExternalPicker = { suppressNextBackgroundLock = true },
                                        onToast = viewModel::showMessage
                                    )
                                }
                            }
                        }

                        if (showScannerOverlay) {
                            CardScannerScreen(
                                initialCardType = scannerInitialCardType,
                                onCancel = { showScannerOverlay = false },
                                onSaveTemplate = viewModel::saveTemplate,
                                onComplete = { result ->
                                    showScannerOverlay = false
                                    pendingScanResult = result
                                    if (currentRoute is AppRoute.Wallet) {
                                        currentRoute = AppRoute.EditCard(null)
                                    }
                                },
                                onLaunchingExternalPicker = { suppressNextBackgroundLock = true },
                                onToast = viewModel::showMessage
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        suppressNextBackgroundLock = false
        if (!isUnlocked && preferencesManager.biometricLockEnabled) {
            if (canUseDeviceAuth()) {
                triggerBiometricUnlock()
            } else {
                isUnlocked = true
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (preferencesManager.biometricLockEnabled &&
            !suppressNextBackgroundLock &&
            !isChangingConfigurations &&
            canUseDeviceAuth()
        ) {
            isUnlocked = false
            authErrorMessage = null
        }
    }

    private fun requestHighRefreshRate() {
        runCatching {
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val bestMode = activeDisplay?.supportedModes?.maxByOrNull { it.refreshRate }
            if (bestMode != null) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = bestMode.modeId
                    preferredRefreshRate = bestMode.refreshRate
                }
            }
        }
    }

    private fun applyScreenshotProtection(enabled: Boolean) {
        if (enabled) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun allowedAuthenticators(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
    }

    private fun canUseDeviceAuth(): Boolean {
        val biometricManager = BiometricManager.from(this)
        return biometricManager.canAuthenticate(allowedAuthenticators()) == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun triggerBiometricUnlock() {
        if (isPromptShowing) return
        if (!canUseDeviceAuth()) {
            isUnlocked = true
            return
        }

        isPromptShowing = true
        authErrorMessage = null

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    isPromptShowing = false
                    authErrorMessage = null
                    isUnlocked = true
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    isPromptShowing = false
                    authErrorMessage = errString.toString()
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    authErrorMessage = "验证未通过，请重试指纹或面容"
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("解锁 WalletDeck 卡包")
            .setSubtitle("纯离线本地加密保护 · 请验证指纹或面容")
            .setAllowedAuthenticators(allowedAuthenticators())
            .build()

        prompt.authenticate(promptInfo)
    }
}

@Composable
private fun BiometricLockScreen(
    errorMessage: String?,
    onUnlockClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0E1420), WalletColors.Background, Color(0xFF06080C))
                )
            )
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = WalletColors.Primary.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, WalletColors.Primary.copy(alpha = 0.45f)),
                modifier = Modifier.size(88.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = "生物识别解锁",
                        tint = WalletColors.Primary,
                        modifier = Modifier.size(46.dp)
                    )
                }
            }

            Text(
                text = "WalletDeck",
                style = MaterialTheme.typography.headlineMedium,
                color = WalletColors.TextPrimary
            )

            Surface(
                color = WalletColors.OfflineGreenBg,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(0.8.dp, WalletColors.OfflineGreen.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = WalletColors.OfflineGreen,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "100% 纯离线 · 已锁定",
                        color = WalletColors.OfflineGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    color = WalletColors.Danger,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onUnlockClick,
                shape = RoundedCornerShape(999.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("验证指纹 / 面容解锁", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
