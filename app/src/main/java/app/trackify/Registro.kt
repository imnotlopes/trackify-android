package app.trackify

import android.content.Context
import android.os.Build
import android.webkit.CookieManager
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

// Cadastra este aparelho no Trackify usando a mesma sessão (cookie) do painel aberto no app.
object Registro {
    // Endereço do seu Trackify, definido na hora de compilar (TRACKIFY_URL, veja o README)
    const val BASE = BuildConfig.TRACKIFY_URL

    fun prefs(ctx: Context) = ctx.getSharedPreferences("trackify", Context.MODE_PRIVATE)

    fun guardarToken(ctx: Context, token: String) {
        prefs(ctx).edit().putString("token", token).apply()
    }

    fun enviar(ctx: Context) {
        val token = prefs(ctx).getString("token", null) ?: return
        val cookie = try { CookieManager.getInstance().getCookie(BASE) } catch (_: Exception) { null } ?: return
        if (!cookie.contains("rp_sessao=")) return
        val app = ctx.applicationContext
        thread(name = "registro") {
            try {
                val fab = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
                val nome = if (Build.MODEL.startsWith(fab, true)) Build.MODEL else "$fab ${Build.MODEL}"
                val c = URL("$BASE/api/dispositivos").openConnection() as HttpURLConnection
                c.requestMethod = "POST"
                c.doOutput = true
                c.connectTimeout = 10000
                c.readTimeout = 10000
                c.setRequestProperty("content-type", "application/json")
                c.setRequestProperty("cookie", cookie)
                val corpo = JSONObject().put("token", token).put("nome", nome).toString()
                c.outputStream.use { it.write(corpo.toByteArray()) }
                if (c.responseCode == 200) prefs(app).edit().putString("enviado", token).apply()
                c.disconnect()
            } catch (_: Exception) {
            }
        }
    }
}
