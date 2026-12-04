package com.swagat.arise

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.swagat.arise.ui.AriseTheme
import com.swagat.arise.ui.SkipReasonWindow

/** Small System window that opens over any app when you tap Skip on a reminder. */
class SkipActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.init(this)
        val id = intent.getStringExtra("id")
        val q = Repo.state.value.quests.find { it.id == id }
        if (q == null) { finish(); return }
        setContent {
            AriseTheme {
                Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    SkipReasonWindow(
                        questName = q.name,
                        onConfirm = { reason ->
                            Repo.skip(this@SkipActivity, q.id, reason)
                            Notifier.cancel(this@SkipActivity, q.id)
                            finish()
                        },
                        onCancel = { finish() },
                    )
                }
            }
        }
    }
}
