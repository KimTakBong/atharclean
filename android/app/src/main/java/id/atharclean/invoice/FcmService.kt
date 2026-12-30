package id.atharclean.invoice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

// Push notification dari admin (Firebase Cloud Messaging).
// Token HP didaftarkan ke server sesudah user login; notif masuk ditampilkan
// di channel atharclean_push, klik membuka aplikasi.
class FcmService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        getSharedPreferences("ac", MODE_PRIVATE).edit().putString("fcm_token", token).apply()
        registerToken(this, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"] ?: "AtharClean"
        val body = message.notification?.body ?: message.data["body"] ?: ""
        showNotification(this, title, body)
    }

    companion object {
        fun showNotification(ctx: Context, title: String, body: String) {
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(
                    NotificationChannel("atharclean_push", "AtharClean", NotificationManager.IMPORTANCE_HIGH)
                )
            }
            val open = PendingIntent.getActivity(
                ctx, 0,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = if (Build.VERSION.SDK_INT >= 26)
                Notification.Builder(ctx, "atharclean_push") else Notification.Builder(ctx)
            val notif = builder.setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(Notification.BigTextStyle().bigText(body))
                .setContentIntent(open).setAutoCancel(true).build()
            nm.notify((System.currentTimeMillis() % 100000).toInt(), notif)
        }

        // Daftar token ke server pakai sesi login tersimpan. Belum login: token
        // disimpan dulu, didaftarkan MainActivity sesudah login berhasil.
        fun registerToken(ctx: Context, token: String) {
            val prefs = ctx.getSharedPreferences("ac", MODE_PRIVATE)
            val cookies = prefs.getString("cookies", "") ?: ""
            if (cookies.isEmpty() || token.isEmpty()) return
            thread {
                try {
                    val c = URL("https://app.atharclean.id/api/api.php?action=register_push_token")
                        .openConnection() as HttpURLConnection
                    c.requestMethod = "POST"; c.connectTimeout = 15000; c.readTimeout = 15000
                    c.setRequestProperty("Cookie", cookies)
                    c.setRequestProperty("Content-Type", "application/json")
                    c.setRequestProperty("User-Agent", "AtharCleanInvoice Android")
                    c.doOutput = true
                    val device = "${Build.MANUFACTURER} ${Build.MODEL} Android ${Build.VERSION.RELEASE}"
                    c.outputStream.write(
                        JSONObject().put("token", token).put("device", device).toString().toByteArray()
                    )
                    c.responseCode
                } catch (e: Exception) { /* dicoba lagi login berikutnya */ }
            }
        }
    }
}
