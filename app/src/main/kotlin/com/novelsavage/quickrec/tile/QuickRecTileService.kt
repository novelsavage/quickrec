package com.novelsavage.quickrec.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.novelsavage.quickrec.assist.AssistRecordActivity
import com.novelsavage.quickrec.recording.QuickRecForegroundService
import com.novelsavage.quickrec.recording.RecordingState

class QuickRecTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = if (RecordingState.isRecording.value) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = if (RecordingState.isRecording.value) "録音中 (停止)" else "即録音"
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (RecordingState.isRecording.value) {
            QuickRecForegroundService.stop(this)
            qsTile?.apply {
                state = Tile.STATE_INACTIVE
                label = "即録音"
                updateTile()
            }
            return
        }

        val intent = Intent(this, AssistRecordActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(AssistRecordActivity.EXTRA_AUTO_START, true)
            putExtra(AssistRecordActivity.EXTRA_TRIGGER_SOURCE, "tile")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                301,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
