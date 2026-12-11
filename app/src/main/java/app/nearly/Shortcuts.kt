package app.nearly

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import app.nearly.data.Favorite
import java.util.Locale

/**
 * Long-press the app icon to jump straight to planning a trip to a saved place.
 * Each shortcut is a geo: link, which [MainActivity] already knows how to open.
 */
object Shortcuts {
    fun publish(context: Context, favorites: List<Favorite>) {
        runCatching {
            val max = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context).coerceIn(1, 4)
            val list = favorites.take(max).mapIndexed { i, f ->
                val p = f.place.point
                val geo = String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)", p.lat, p.lng, p.lat, p.lng, Uri.encode(f.place.name))
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(geo), context, MainActivity::class.java)
                val emoji = f.emoji.takeIf { it != "📍" }?.let { "$it " } ?: ""
                ShortcutInfoCompat.Builder(context, "place-${f.id}")
                    .setShortLabel((emoji + f.place.name).take(24))
                    .setLongLabel("Trip to ${f.place.name}".take(40))
                    .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                    .setIntent(intent)
                    .setRank(i)
                    .build()
            }
            ShortcutManagerCompat.setDynamicShortcuts(context, list)
        }
    }
}
