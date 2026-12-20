package com.zhixing.app.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 处理干预通知上的「延后 / 去学习 / 放下」动作 */
@AndroidEntryPoint
class InterventionReceiver : BroadcastReceiver() {

    @Inject lateinit var engine: InterventionEngine

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val eventId = intent.getLongExtra(InterventionEngine.EXTRA_EVENT_ID, 0L)
        val pkg = intent.getStringExtra(InterventionEngine.EXTRA_PACKAGE) ?: ""
        if (eventId == 0L) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    InterventionEngine.ACTION_POSTPONE -> engine.handlePostpone(eventId, pkg)
                    InterventionEngine.ACTION_SWITCH_LEARN -> engine.handleSwitchToLearning(eventId)
                    InterventionEngine.ACTION_GIVE_UP -> engine.handleGiveUp(eventId)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
