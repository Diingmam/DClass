package com.diing.helper.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.diing.helper.data.db.AppDatabase
import com.diing.helper.data.repo.LoginMemoryRepo
import com.diing.helper.data.repo.PasswordBookRepo
import com.diing.helper.data.repo.PasswordSaveResult
import com.diing.helper.data.security.CredentialCrypto
import com.diing.helper.domain.CredentialScene
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PasswordBookInstrumentedTest {
    private lateinit var db: AppDatabase
    private lateinit var memoryRepo: LoginMemoryRepo
    private lateinit var passwordRepo: PasswordBookRepo

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        memoryRepo = LoginMemoryRepo(db.passwordDao())
        passwordRepo = PasswordBookRepo(db.passwordDao(), memoryRepo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun keystoreEncryptsAndDecryptsWithoutPlaintextInDatabase() = runBlocking {
        val cipher = CredentialCrypto.encrypt("TestPassword-123!")
        assertNotEquals("TestPassword-123!", cipher)
        assertEquals("TestPassword-123!", CredentialCrypto.decrypt(cipher))
        assertTrue(cipher.startsWith("v1:"))

        val saved = passwordRepo.save(
            id = null,
            siteName = "测试站点",
            url = "https://example.edu.cn/login",
            domain = "example.edu.cn",
            account = "20230001",
            password = "TestPassword-123!",
            note = "测试备注",
            source = "manual"
        )
        assertTrue(saved is PasswordSaveResult.Saved)
        val meta = (saved as PasswordSaveResult.Saved).meta
        val raw = db.passwordDao().getById(meta.id)
        assertNotNull(raw)
        assertFalse(raw!!.passwordCipher.contains("TestPassword-123!"))
        assertEquals("TestPassword-123!", passwordRepo.get(meta.id)?.password)
    }

    @Test
    fun duplicateDomainAndAccountIsReportedAndCanBeUpdated() = runBlocking {
        val first = passwordRepo.save(
            id = null,
            siteName = "广西中医药大学统一身份认证",
            url = "https://authserver.gxtcmu.edu.cn/authserver/login?service=a",
            domain = "authserver.gxtcmu.edu.cn",
            account = "20230001",
            password = "old-password",
            note = "",
            source = "import"
        ) as PasswordSaveResult.Saved

        val duplicate = passwordRepo.save(
            id = null,
            siteName = "广西中医药大学统一身份认证",
            url = "https://authserver.gxtcmu.edu.cn/authserver/login?service=b",
            domain = "authserver.gxtcmu.edu.cn",
            account = "20230001",
            password = "new-password",
            note = "",
            source = "empty_classroom"
        )
        assertTrue(duplicate is PasswordSaveResult.Duplicate)
        assertEquals(first.meta.id, (duplicate as PasswordSaveResult.Duplicate).meta.id)

        val updated = passwordRepo.save(
            id = first.meta.id,
            siteName = first.meta.siteName,
            url = first.meta.url,
            domain = first.meta.domain,
            account = first.meta.account,
            password = "new-password",
            note = "已更新",
            source = "empty_classroom",
            createdAt = first.meta.createdAt
        )
        assertTrue(updated is PasswordSaveResult.Saved)
        assertEquals("new-password", passwordRepo.get(first.meta.id)?.password)
        assertEquals("已更新", passwordRepo.get(first.meta.id)?.note)
    }

    @Test
    fun loginMemoriesAreIndependentAndCanBeClearedPerEntry() = runBlocking {
        val saved = passwordRepo.save(
            id = null,
            siteName = "广西中医药大学统一身份认证",
            url = "https://authserver.gxtcmu.edu.cn/authserver/login?service=a",
            domain = "authserver.gxtcmu.edu.cn",
            account = "20230001",
            password = "password",
            note = "",
            source = "manual"
        ) as PasswordSaveResult.Saved

        memoryRepo.set(
            CredentialScene.IMPORT.key, true, saved.meta.siteName, saved.meta.url,
            saved.meta.domain, saved.meta.account, saved.meta.id
        )
        memoryRepo.set(
            CredentialScene.EMPTY_CLASSROOM.key, true, saved.meta.siteName, saved.meta.url,
            saved.meta.domain, saved.meta.account, saved.meta.id
        )
        assertEquals(true, memoryRepo.get(CredentialScene.IMPORT.key)?.enabled)
        assertEquals(true, memoryRepo.get(CredentialScene.EMPTY_CLASSROOM.key)?.enabled)

        memoryRepo.clear(CredentialScene.IMPORT.key)
        assertEquals(null, memoryRepo.get(CredentialScene.IMPORT.key))
        assertEquals(true, memoryRepo.get(CredentialScene.EMPTY_CLASSROOM.key)?.enabled)

        memoryRepo.clearForEntry(saved.meta.id)
        assertEquals(null, memoryRepo.get(CredentialScene.EMPTY_CLASSROOM.key))
    }
}
