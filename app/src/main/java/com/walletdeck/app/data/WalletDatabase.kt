package com.walletdeck.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CardEntity::class, CardTemplateEntity::class],
    version = 4,
    exportSchema = false
)
abstract class WalletDatabase : RoomDatabase() {

    abstract fun cardDao(): CardDao
    abstract fun cardTemplateDao(): CardTemplateDao

    companion object {
        private const val DATABASE_NAME = "wallet_deck.db"

        /** 无损迁移 v1 -> v2：新增纯卡面图片模式字段 */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE cards ADD COLUMN hideFrontOverlay INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /** 无损迁移 v2 -> v3：新增纯图角标开关、Palette 背面主色字段及个人模板库表 */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE cards ADD COLUMN showPureImageCornerBadge INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE cards ADD COLUMN customBackStartColor INTEGER"
                )
                db.execSQL(
                    "ALTER TABLE cards ADD COLUMN customBackEndColor INTEGER"
                )
                db.execSQL(
                    "ALTER TABLE cards ADD COLUMN customAccentColor INTEGER"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `card_templates` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `cardType` TEXT NOT NULL,
                        `imageFileName` TEXT NOT NULL,
                        `backGradientStartArgb` INTEGER,
                        `backGradientEndArgb` INTEGER,
                        `accentColorArgb` INTEGER,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        /** 无损迁移 v3 -> v4：新增内置官方卡面模板资源名字段 */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE cards ADD COLUMN builtInTemplateDrawable TEXT"
                )
            }
        }

        @Volatile
        private var INSTANCE: WalletDatabase? = null

        fun getInstance(context: Context): WalletDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WalletDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
