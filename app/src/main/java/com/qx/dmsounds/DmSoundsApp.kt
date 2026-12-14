package com.qx.dmsounds

import android.app.Application
import android.content.Context
import com.qx.dmsounds.audio.SoundPlayer
import com.qx.dmsounds.conversations.ConversationRepository
import com.qx.dmsounds.notifications.CustomNotificationManager
import com.qx.dmsounds.storage.SoundDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

class DmSoundsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
    }
}

/** Tiny manual dependency container shared by the UI and the notification listener (same process). */
object AppGraph {
    lateinit var repository: ConversationRepository
        private set
    lateinit var soundPlayer: SoundPlayer
        private set
    lateinit var notifications: CustomNotificationManager
        private set
    lateinit var media: com.qx.dmsounds.storage.MediaVault
        private set

    @Synchronized
    fun init(context: Context) {
        if (::repository.isInitialized) return
        val app = context.applicationContext
        media = com.qx.dmsounds.storage.MediaVault(app)
        repository = ConversationRepository(SoundDatabase(app), CoroutineScope(SupervisorJob()), media)
        soundPlayer = SoundPlayer(app)
        notifications = CustomNotificationManager(app).also { it.ensureChannel() }
    }
}
