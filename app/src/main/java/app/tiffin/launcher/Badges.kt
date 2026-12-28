package app.tiffin.launcher

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.os.UserManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Which apps have a notification waiting. Only the names of the apps are kept, and only in memory. */
object Badges {
    const val COLOR = 0xFFFF7A59.toInt()
    @Volatile private var keys: Set<String> = emptySet()
    var onChange: (() -> Unit)? = null

    fun has(pkg: String?, serial: Long) = pkg != null && "$pkg@$serial" in keys
    fun has(e: AppEntry) = has(e.pkg, e.serial)

    fun set(now: Set<String>) { if (now != keys) { keys = now; onChange?.invoke() } }
}

/** Counts nothing and reads no text: it looks at which apps have a notification that can be swiped away. */
class BadgeService : NotificationListenerService() {
    private val main = Handler(Looper.getMainLooper())
    private val look = Runnable {
        val um = getSystemService(UserManager::class.java)
        val list = try { activeNotifications } catch (_: Exception) { null } ?: return@Runnable
        Badges.set(list.filter { it.isClearable && it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
            .mapTo(HashSet()) { "${it.packageName}@${um.getSerialNumberForUser(it.user)}" })
    }

    private fun soon() { main.removeCallbacks(look); main.postDelayed(look, 150) }
    override fun onListenerConnected() = soon()
    override fun onListenerDisconnected() { main.removeCallbacks(look); main.post { Badges.set(emptySet()) } }
    override fun onNotificationPosted(n: StatusBarNotification?) = soon()
    override fun onNotificationRemoved(n: StatusBarNotification?) = soon()
}
