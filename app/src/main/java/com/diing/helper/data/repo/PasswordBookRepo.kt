package com.diing.helper.data.repo

import com.diing.helper.data.db.LoginMemoryEntity
import com.diing.helper.data.db.PasswordDao
import com.diing.helper.data.db.PasswordEntryEntity
import com.diing.helper.data.security.CredentialCrypto
import com.diing.helper.domain.CredentialSites
import com.diing.helper.domain.LoginMemory
import com.diing.helper.domain.PasswordMeta
import com.diing.helper.domain.PasswordRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

sealed interface PasswordSaveResult {
    data class Saved(val meta: PasswordMeta) : PasswordSaveResult
    data class Duplicate(val meta: PasswordMeta) : PasswordSaveResult
}

class PasswordBookRepo(
    private val dao: PasswordDao,
    private val memoryRepo: LoginMemoryRepo
) {
    val entries: Flow<List<PasswordMeta>> =
        dao.observeAll().map { list -> list.map(::metaOf) }

    val count: Flow<Int> = dao.observeCount()

    suspend fun get(id: String): PasswordRecord? {
        val entity = dao.getById(id) ?: return null
        val plain = CredentialCrypto.decrypt(entity.passwordCipher)
        return PasswordRecord(
            id = entity.id,
            siteName = entity.siteName,
            url = entity.url,
            domain = entity.domain,
            account = entity.account,
            password = plain.orEmpty(),
            note = entity.note,
            source = entity.source,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt,
            decryptFailed = plain == null
        )
    }

    suspend fun find(domain: String, account: String): PasswordMeta? =
        dao.findByDomainAccount(domain.trim().lowercase(), account.trim())?.let(::metaOf)

    /**
     * 按登录站点找一条已有记录。
     * 导入课表和空闲教室用的是同一个学校登录域名，密码本里存一次，两边都能用。
     */
    suspend fun findRecordByDomain(domain: String): PasswordRecord? {
        val clean = domain.trim().lowercase().removeSuffix(".")
        if (clean.isBlank()) return null
        val hit = entries.first()
            .firstOrNull { it.domain.isNotBlank() && CredentialSites.sameLoginSite(it.domain, clean) }
            ?: return null
        return get(hit.id)
    }

    suspend fun save(
        id: String?,
        siteName: String,
        url: String,
        domain: String,
        account: String,
        password: String,
        note: String,
        source: String,
        createdAt: Long? = null
    ): PasswordSaveResult {
        val cleanAccount = account.trim()
        require(cleanAccount.isNotEmpty()) { "账号不能为空" }
        require(password.isNotEmpty()) { "密码不能为空" }
        val cleanDomain = domain.trim().lowercase()
            .ifBlank { CredentialSites.hostOf(url).ifBlank { "app:" + siteName.trim().lowercase() } }
        val existing = dao.findByDomainAccount(cleanDomain, cleanAccount)
        if (existing != null && existing.id != id) {
            return PasswordSaveResult.Duplicate(metaOf(existing))
        }
        val now = System.currentTimeMillis()
        val targetId = id ?: UUID.randomUUID().toString()
        val old = if (id != null) dao.getById(id) else null
        val entity = PasswordEntryEntity(
            id = targetId,
            siteName = siteName.trim().ifBlank { cleanDomain },
            url = CredentialSites.normalizeUrl(url),
            domain = cleanDomain,
            account = cleanAccount,
            passwordCipher = CredentialCrypto.encrypt(password),
            note = note.trim(),
            source = source.ifBlank { "manual" },
            createdAt = old?.createdAt ?: createdAt ?: now,
            updatedAt = now
        )
        dao.upsert(entity)
        val meta = metaOf(entity)
        if (old != null) memoryRepo.syncEntry(meta)
        return PasswordSaveResult.Saved(meta)
    }

    suspend fun delete(id: String) {
        dao.deleteById(id)
    }

    private fun metaOf(entity: PasswordEntryEntity) = PasswordMeta(
        id = entity.id,
        siteName = entity.siteName,
        url = entity.url,
        domain = entity.domain,
        account = entity.account,
        note = entity.note,
        source = entity.source,
        createdAt = entity.createdAt,
        updatedAt = entity.updatedAt
    )
}

class LoginMemoryRepo(private val dao: PasswordDao) {
    val memories: Flow<List<LoginMemory>> =
        dao.observeMemories().map { list -> list.map(::toModel) }

    suspend fun get(scene: String): LoginMemory? =
        dao.getMemory(scene)?.let(::toModel)

    suspend fun set(
        scene: String,
        enabled: Boolean,
        siteName: String,
        url: String,
        domain: String,
        account: String,
        passwordEntryId: String?
    ) {
        dao.upsertMemory(
            LoginMemoryEntity(
                scene = scene,
                enabled = enabled,
                siteName = siteName,
                url = url,
                domain = domain.trim().lowercase(),
                account = account.trim(),
                passwordEntryId = passwordEntryId,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun clear(scene: String) {
        dao.clearMemory(scene)
    }

    suspend fun clearForEntry(entryId: String) {
        dao.clearMemoriesForEntry(entryId)
    }

    suspend fun memoriesForEntry(entryId: String): List<LoginMemory> =
        dao.memoriesForEntry(entryId).map(::toModel)

    suspend fun syncEntry(meta: PasswordMeta) {
        dao.memoriesForEntry(meta.id).forEach { memory ->
            dao.upsertMemory(
                memory.copy(
                    siteName = meta.siteName,
                    url = meta.url,
                    domain = meta.domain,
                    account = meta.account,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    private fun toModel(entity: LoginMemoryEntity) = LoginMemory(
        scene = entity.scene,
        enabled = entity.enabled,
        siteName = entity.siteName,
        url = entity.url,
        domain = entity.domain,
        account = entity.account,
        passwordEntryId = entity.passwordEntryId,
        updatedAt = entity.updatedAt
    )
}
