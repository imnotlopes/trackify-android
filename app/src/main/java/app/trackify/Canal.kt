package app.trackify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

// Canal "vendas_v2": mostra o aviso no alto da tela e vibra, mas sem som do sistema.
// O som de venda quem toca é o próprio app (Som.kt), para vários avisos seguidos não se cortarem.
object Canal {
    const val ID = "vendas_v2"

    fun som(ctx: Context): Uri = Uri.parse("android.resource://${ctx.packageName}/raw/venda")

    fun criar(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel("vendas") != null) nm.deleteNotificationChannel("vendas")
        if (nm.getNotificationChannel(ID) != null) return
        val canal = NotificationChannel(ID, "Vendas", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Aviso de venda (o som de venda é tocado pelo app)"
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 180, 90, 180)
            enableLights(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(canal)
    }

    // Mostra o aviso quando o app está aberto (com ele fechado, quem mostra é o próprio Firebase).
    fun mostrar(ctx: Context, titulo: String, texto: String) {
        criar(ctx)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val abrir = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, ID)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(ContextCompat.getColor(ctx, R.color.azul))
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(abrir)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), n)
        } catch (_: SecurityException) {
        }
    }
}
