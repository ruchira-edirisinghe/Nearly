package app.nearly.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.nearly.MainActivity
import app.nearly.NearlyApp
import app.nearly.R
import app.nearly.engine.Fmt
import app.nearly.tracking.ActiveTrip

/** Quick Settings tile: shows the distance left during a trip; tap to open Nearly. */
class TripTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        render()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }

    private fun render() {
        val tile = qsTile ?: return
        val live = ActiveTrip.state.value
        val active = live?.plan ?: NearlyApp.store.data.value.activePlan
        tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_nearly)
        tile.label = active?.destination?.name ?: "Nearly"
        if (Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = when {
                active == null -> "Plan a trip"
                live?.snapshot?.distanceM != null -> Fmt.distance(live.snapshot.distanceM) + " to go"
                else -> "Tracking"
            }
        }
        tile.state = if (active != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    companion object {
        fun refresh(context: Context) {
            runCatching {
                requestListeningState(context, android.content.ComponentName(context, TripTileService::class.java))
            }
        }
    }
}
