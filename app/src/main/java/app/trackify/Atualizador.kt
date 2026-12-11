package app.trackify

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

// Botão "Atualizar app" do painel: confere a versão no servidor, baixa o APK novo e abre o instalador do Android.
// O APK vem de ${Registro.BASE}/app/baixar (o GitHub Actions manda cada build para lá).
// O andamento volta para o painel pela função window.trackifyAtualizacao(estado, valor).
object Atualizador {
    @Volatile private var rodando = false
    private var apkPendente: File? = null

    fun versaoInstalada(a: Activity): Long = try {
        val info = a.packageManager.getPackageInfo(a.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    } catch (_: Exception) { 0L }

    fun atualizar(a: Activity, avisar: (String, String) -> Unit) {
        if (rodando) return
        rodando = true
        Thread {
            try {
                avisar("verificando", "")
                val info = JSONObject(baixarTexto("${Registro.BASE}/app/versao"))
                val nova = info.optLong("versao", 0)
                if (nova <= versaoInstalada(a)) { avisar("atual", info.optString("nome")); return@Thread }

                val destino = File(a.cacheDir, "atualizacao/Trackify.apk").apply { parentFile?.mkdirs(); delete() }
                val c = URL("${Registro.BASE}/app/baixar").openConnection() as HttpURLConnection
                c.connectTimeout = 15000; c.readTimeout = 30000
                if (c.responseCode != 200) throw Exception("servidor respondeu ${c.responseCode}")
                val total = c.contentLengthLong
                c.inputStream.use { ent ->
                    destino.outputStream().use { sai ->
                        val buf = ByteArray(64 * 1024)
                        var lido = 0L; var ultimo = -1
                        while (true) {
                            val n = ent.read(buf); if (n < 0) break
                            sai.write(buf, 0, n); lido += n
                            if (total > 0) {
                                val pct = (lido * 100 / total).toInt()
                                if (pct != ultimo) { ultimo = pct; avisar("baixando", pct.toString()) }
                            }
                        }
                    }
                }
                conferirAssinatura(a, destino)
                apkPendente = destino
                a.runOnUiThread { instalar(a, avisar) }
            } catch (e: Exception) {
                avisar("erro", e.message ?: "falha")
            } finally {
                rodando = false
            }
        }.start()
    }

    // Chamado no onResume: se o usuário acabou de liberar "instalar apps desconhecidos", segue a instalação.
    fun continuar(a: Activity, avisar: (String, String) -> Unit) {
        if (apkPendente != null && a.packageManager.canRequestPackageInstalls()) instalar(a, avisar)
    }

    private fun instalar(a: Activity, avisar: (String, String) -> Unit) {
        val apk = apkPendente ?: return
        if (!a.packageManager.canRequestPackageInstalls()) {
            avisar("permissao", "")
            a.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${a.packageName}")))
            return
        }
        apkPendente = null
        avisar("instalando", "")
        val uri = FileProvider.getUriForFile(a, "${a.packageName}.arquivos", apk)
        a.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    // Só instala se o APK baixado for o mesmo app, assinado com a mesma chave do app instalado.
    @Suppress("DEPRECATION")
    private fun conferirAssinatura(a: Activity, apk: File) {
        val pm = a.packageManager
        val flag = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val novo = pm.getPackageArchiveInfo(apk.path, flag) ?: run { apk.delete(); throw Exception("arquivo baixado não é um APK válido") }
        if (novo.packageName != a.packageName) { apk.delete(); throw Exception("o APK baixado é de outro app") }
        fun assinaturas(i: PackageInfo): Set<String> {
            val lista = if (Build.VERSION.SDK_INT >= 28) i.signingInfo?.apkContentsSigners else i.signatures
            return lista.orEmpty().map { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).joinToString("") { b -> "%02x".format(b) } }.toSet()
        }
        val atual = assinaturas(pm.getPackageInfo(a.packageName, flag))
        val baixado = assinaturas(novo)
        if (atual.isEmpty() || atual != baixado) { apk.delete(); throw Exception("a assinatura do APK não confere") }
    }

    private fun baixarTexto(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 15000
        c.setRequestProperty("Cache-Control", "no-cache")
        return c.inputStream.bufferedReader().use { it.readText() }
    }
}
