package app.trackify

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var web: WebView

    // O painel chama window.TrackifyApp.registrar() logo depois do login
    inner class Ponte {
        @JavascriptInterface
        fun registrar() = Registro.enviar(this@MainActivity)

        @JavascriptInterface
        fun versao(): String = BuildConfigVersao.nome(this@MainActivity)

        @JavascriptInterface
        fun versaoCodigo(): Int = Atualizador.versaoInstalada(this@MainActivity).toInt()

        // Botão "Atualizar app" do painel
        @JavascriptInterface
        fun atualizar() = Atualizador.atualizar(this@MainActivity, this@MainActivity::avisarPainel)
    }

    // Manda o andamento da atualização para o painel: window.trackifyAtualizacao(estado, valor)
    private fun avisarPainel(estado: String, valor: String) {
        val e = JSONObject.quote(estado); val v = JSONObject.quote(valor)
        runOnUiThread {
            web.evaluateJavascript("window.trackifyAtualizacao && window.trackifyAtualizacao($e, $v)", null)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)
        Canal.criar(this)
        window.statusBarColor = Color.parseColor("#101827")
        window.navigationBarColor = Color.parseColor("#101827")

        web = WebView(this)
        web.setBackgroundColor(Color.parseColor("#101827"))
        setContentView(web)

        CookieManager.getInstance().setAcceptCookie(true)
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            userAgentString = "$userAgentString TrackifyApp/1"
        }
        web.addJavascriptInterface(Ponte(), "TrackifyApp")
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                if (r.url.host == Uri.parse(Registro.BASE).host) return false
                try { startActivity(Intent(Intent.ACTION_VIEW, r.url)) } catch (_: Exception) {}
                return true
            }

            override fun onPageFinished(v: WebView, url: String) {
                CookieManager.getInstance().flush()
                Registro.enviar(this@MainActivity)
            }
        }

        if (estado != null) web.restoreState(estado) else web.loadUrl("${Registro.BASE}/painel/")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web.canGoBack()) web.goBack() else moveTaskToBack(true)
            }
        })

        pedirPermissao()
        pedirSegundoPlano()
        FirebaseMessaging.getInstance().token.addOnSuccessListener { t ->
            Registro.guardarToken(this, t)
            Registro.enviar(this)
        }
    }

    override fun onResume() {
        super.onResume()
        Registro.enviar(this)
        Atualizador.continuar(this, ::avisarPainel)
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        web.saveState(out)
    }

    // Pede uma vez para o Android não "dormir" o app (senão o aviso pode atrasar com a tela apagada)
    @SuppressLint("BatteryLife")
    private fun pedirSegundoPlano() {
        val prefs = Registro.prefs(this)
        if (prefs.getBoolean("pediu_bateria", false)) return
        val pm = getSystemService(PowerManager::class.java)
        if (pm.isIgnoringBatteryOptimizations(packageName)) return
        prefs.edit().putBoolean("pediu_bateria", true).apply()
        try {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        } catch (_: Exception) {}
    }

    private fun pedirPermissao() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }
}

object BuildConfigVersao {
    fun nome(ctx: android.content.Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
    } catch (_: Exception) { "" }
}
