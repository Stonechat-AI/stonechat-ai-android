package com.example.stonechat_ai

import android.app.Application
import com.example.stonechat_ai.data.repository.ConversationRepository
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class StonechatApplication : Application() {
    @Inject lateinit var conversations: ConversationRepository

    override fun onCreate() {
        super.onCreate()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            conversations.recoverInterruptedStreams()
        }
    }
}
