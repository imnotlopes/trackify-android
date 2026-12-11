package app.trackify

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

// Toca o som de venda pelo próprio app. Várias vendas seguidas não se cortam:
// cada uma entra na fila e começa ESPACO ms depois da anterior, então os sons se empilham.
object Som {
    private const val ESPACO = 420L   // intervalo entre um cha-ching e o próximo
    private const val MAX_FILA = 6    // mais que isso numa rajada vira só vibração

    private val thread = HandlerThread("som").apply { start() }
    private val handler = Handler(thread.looper)
    private var pool: SoundPool? = null
    private var somId = 0
    private var proximo = 0L

    private fun preparar(ctx: Context) {
        if (pool != null) return
        val p = SoundPool.Builder()
            .setMaxStreams(MAX_FILA)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        val pronto = CountDownLatch(1)
        p.setOnLoadCompleteListener { _, _, _ -> pronto.countDown() }
        somId = p.load(ctx.applicationContext, R.raw.venda, 1)
        pronto.await(3, TimeUnit.SECONDS)
        pool = p
    }

    // Agenda o som e devolve em quantos ms ele começa (-1 se não vai tocar).
    @Synchronized
    fun tocar(ctx: Context): Long {
        val audio = ctx.getSystemService(AudioManager::class.java)
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return -1 // silencioso ou vibrar: respeita
        preparar(ctx)
        val agora = SystemClock.uptimeMillis()
        if (proximo - agora > ESPACO * MAX_FILA) return -1
        val quando = maxOf(agora, proximo)
        proximo = quando + ESPACO
        handler.postAtTime({ pool?.play(somId, 1f, 1f, 1, 0, 1f) }, quando)
        return quando - agora
    }
}
