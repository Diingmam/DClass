package com.diing.helper.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PasswordDao {
    @Query("SELECT * FROM password_entry ORDER BY updatedAt DESC, createdAt DESC")
    fun observeAll(): Flow<List<PasswordEntryEntity>>

    @Query("SELECT COUNT(*) FROM password_entry")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM password_entry WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): PasswordEntryEntity?

    @Query("SELECT * FROM password_entry WHERE domain = :domain AND account = :account LIMIT 1")
    suspend fun findByDomainAccount(domain: String, account: String): PasswordEntryEntity?

    @Upsert
    suspend fun upsert(entry: PasswordEntryEntity)

    @Query("DELETE FROM password_entry WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT * FROM login_memory")
    fun observeMemories(): Flow<List<LoginMemoryEntity>>

    @Query("SELECT * FROM login_memory WHERE scene = :scene LIMIT 1")
    suspend fun getMemory(scene: String): LoginMemoryEntity?

    @Upsert
    suspend fun upsertMemory(memory: LoginMemoryEntity)

    @Query("DELETE FROM login_memory WHERE scene = :scene")
    suspend fun clearMemory(scene: String)

    @Query("SELECT * FROM login_memory WHERE passwordEntryId = :entryId")
    suspend fun memoriesForEntry(entryId: String): List<LoginMemoryEntity>

    @Query("DELETE FROM login_memory WHERE passwordEntryId = :entryId")
    suspend fun clearMemoriesForEntry(entryId: String)
}
