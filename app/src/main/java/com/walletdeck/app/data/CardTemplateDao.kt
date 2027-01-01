package com.walletdeck.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CardTemplateDao {

    @Query("SELECT * FROM card_templates ORDER BY createdAt DESC, id DESC")
    fun observeAllTemplates(): Flow<List<CardTemplateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: CardTemplateEntity): Long

    @Delete
    suspend fun deleteTemplate(template: CardTemplateEntity)
}
