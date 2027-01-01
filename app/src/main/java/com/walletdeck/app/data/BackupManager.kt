package com.walletdeck.app.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class EncryptedBackupEnvelope(
    val format: String = "walletdeck-encrypted-backup",
    val version: Int = 1,
    val kdf: String = "PBKDF2WithHmacSHA256",
    val iterations: Int = 120_000,
    val salt: String,
    val iv: String,
    val ciphertext: String
)

@Serializable
data class BackupPayload(
    val exportedAt: Long,
    val appVersion: String = "1.0.0",
    val cards: List<BackupCardRecord>
)

@Serializable
data class BackupCardRecord(
    val bankName: String,
    val alias: String,
    val lastFourDigits: String,
    val network: String,
    val cardType: String,
    val expiryDate: String = "",
    val billingDay: Int? = null,
    val repaymentDay: Int? = null,
    val annualFeeRule: String = "",
    val perksMemo: String = "",
    val boundPlatforms: String = "",
    val customerServicePhone: String = "",
    val gradientId: String = "cmb_red",
    val builtInTemplateDrawable: String? = null,
    val customImageBase64: String? = null,
    val hideFrontOverlay: Boolean = false,
    val showPureImageCornerBadge: Boolean = false,
    val customBackStartColor: Int? = null,
    val customBackEndColor: Int? = null,
    val customAccentColor: Int? = null,
    val sortOrder: Int = 0
)

/**
 * 纯离线 SAF 加密备份与恢复引擎：
 * - 使用 AES-256-GCM 认证加密 + PBKDF2WithHmacSHA256 密钥派生
 * - 内嵌自定义卡面 Base64 图片，实现完整离线换机迁移
 * - 零存储权限，通过 Storage Access Framework (SAF) 读写用户选择的文件
 */
object BackupManager {

    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 120_000

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportEncryptedBackup(
        context: Context,
        targetUri: Uri,
        cards: List<CardEntity>,
        passphrase: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(passphrase.length >= 4) { "备份密码至少需要 4 位字符" }

            val records = cards.map { card ->
                val encodedImage = ImageStorage.encodeToBase64(context, card.customImageFileName)
                BackupCardRecord(
                    bankName = card.bankName,
                    alias = card.alias,
                    lastFourDigits = card.lastFourDigits,
                    network = card.network,
                    cardType = card.cardType,
                    expiryDate = card.expiryDate,
                    billingDay = card.billingDay,
                    repaymentDay = card.repaymentDay,
                    annualFeeRule = card.annualFeeRule,
                    perksMemo = card.perksMemo,
                    boundPlatforms = card.boundPlatforms,
                    customerServicePhone = card.customerServicePhone,
                    gradientId = card.gradientId,
                    builtInTemplateDrawable = card.builtInTemplateDrawable,
                    customImageBase64 = encodedImage,
                    hideFrontOverlay = card.hideFrontOverlay,
                    showPureImageCornerBadge = card.showPureImageCornerBadge,
                    customBackStartColor = card.customBackStartColor,
                    customBackEndColor = card.customBackEndColor,
                    customAccentColor = card.customAccentColor,
                    sortOrder = card.sortOrder
                )
            }

            val payload = BackupPayload(
                exportedAt = System.currentTimeMillis(),
                cards = records
            )
            val plaintextBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)

            val random = SecureRandom()
            val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
            val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
            val secretKey = deriveAesKey(passphrase, salt, PBKDF2_ITERATIONS)

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            val encryptedBytes = cipher.doFinal(plaintextBytes)

            val envelope = EncryptedBackupEnvelope(
                iterations = PBKDF2_ITERATIONS,
                salt = Base64.encodeToString(salt, Base64.NO_WRAP),
                iv = Base64.encodeToString(iv, Base64.NO_WRAP),
                ciphertext = Base64.encodeToString(encryptedBytes, Base64.NO_WRAP)
            )
            val outputJson = json.encodeToString(envelope)

            context.contentResolver.openOutputStream(targetUri, "wt")?.use { out ->
                out.write(outputJson.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("无法写入目标备份文件")

            cards.size
        }
    }

    suspend fun importEncryptedBackup(
        context: Context,
        sourceUri: Uri,
        passphrase: String
    ): Result<List<CardEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            require(passphrase.isNotEmpty()) { "请输入备份密码" }

            val rawText = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("无法读取备份文件")

            val envelope = json.decodeFromString<EncryptedBackupEnvelope>(rawText)
            require(envelope.format == "walletdeck-encrypted-backup") {
                "文件格式不正确，非 WalletDeck 加密备份"
            }

            val salt = Base64.decode(envelope.salt, Base64.NO_WRAP)
            val iv = Base64.decode(envelope.iv, Base64.NO_WRAP)
            val ciphertext = Base64.decode(envelope.ciphertext, Base64.NO_WRAP)

            val secretKey = deriveAesKey(passphrase, salt, envelope.iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))

            val decryptedBytes = try {
                cipher.doFinal(ciphertext)
            } catch (e: Exception) {
                throw IllegalArgumentException("解密失败：密码错误或备份文件已损坏", e)
            }

            val payload = json.decodeFromString<BackupPayload>(
                decryptedBytes.toString(Charsets.UTF_8)
            )

            val now = System.currentTimeMillis()
            payload.cards.mapIndexed { index, record ->
                val savedImageFile = ImageStorage.saveFromBase64(context, record.customImageBase64)
                CardEntity(
                    id = 0L,
                    bankName = record.bankName,
                    alias = record.alias,
                    lastFourDigits = record.lastFourDigits,
                    network = CardNetwork.fromCode(record.network).name,
                    cardType = CardType.fromCode(record.cardType).name,
                    expiryDate = record.expiryDate,
                    billingDay = record.billingDay,
                    repaymentDay = record.repaymentDay,
                    annualFeeRule = record.annualFeeRule,
                    perksMemo = record.perksMemo,
                    boundPlatforms = record.boundPlatforms,
                    customerServicePhone = record.customerServicePhone,
                    gradientId = record.gradientId,
                    builtInTemplateDrawable = record.builtInTemplateDrawable,
                    customImageFileName = savedImageFile,
                    hideFrontOverlay = record.hideFrontOverlay,
                    showPureImageCornerBadge = record.showPureImageCornerBadge,
                    customBackStartColor = record.customBackStartColor,
                    customBackEndColor = record.customBackEndColor,
                    customAccentColor = record.customAccentColor,
                    sortOrder = record.sortOrder.takeIf { it >= 0 } ?: index,
                    createdAt = now,
                    updatedAt = now
                )
            }
        }
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }
}
