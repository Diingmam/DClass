package com.diing.helper

import android.content.Context
import com.diing.helper.data.db.AppDatabase
import com.diing.helper.data.prefs.SettingsStore
import com.diing.helper.data.repo.BackupRepo
import com.diing.helper.data.repo.CourseRepo
import com.diing.helper.data.repo.MaterialRepo
import com.diing.helper.data.repo.LoginMemoryRepo
import com.diing.helper.data.repo.PasswordBookRepo
import com.diing.helper.data.repo.PlanRepo
import com.diing.helper.notify.ScheduleRefreshCoordinator

object AppGraph {

    @Volatile
    private var initialized = false

    lateinit var db: AppDatabase
        private set
    lateinit var settings: SettingsStore
        private set
    lateinit var courseRepo: CourseRepo
        private set
    lateinit var planRepo: PlanRepo
        private set
    lateinit var materialRepo: MaterialRepo
        private set
    lateinit var backupRepo: BackupRepo
        private set
    lateinit var loginMemoryRepo: LoginMemoryRepo
        private set
    lateinit var passwordBookRepo: PasswordBookRepo
        private set

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val appContext = context.applicationContext
            db = AppDatabase.build(appContext)
            settings = SettingsStore(appContext)
            courseRepo = CourseRepo(db, settings) {
                ScheduleRefreshCoordinator.request(appContext)
            }
            planRepo = PlanRepo(db, settings)
            materialRepo = MaterialRepo(appContext, db)
            backupRepo = BackupRepo(appContext, db, courseRepo, planRepo, materialRepo, settings)
            loginMemoryRepo = LoginMemoryRepo(db.passwordDao())
            passwordBookRepo = PasswordBookRepo(db.passwordDao(), loginMemoryRepo)
            initialized = true
        }
    }
}
