package app.trackify

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class VendaService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        Registro.guardarToken(this, token)
        Registro.enviar(this)
    }

    // O Trackify manda só dados (sem "notification"), então isto roda sempre, com o app aberto ou fechado.
    override fun onMessageReceived(msg: RemoteMessage) {
        val titulo = msg.data["titulo"] ?: msg.notification?.title ?: return
        val texto = msg.data["texto"] ?: msg.notification?.body ?: ""
        Canal.mostrar(this, titulo, texto)
        // Espera só até este som começar: o próximo aviso da fila entra logo depois e os sons se empilham
        val comeca = Som.tocar(this)
        if (comeca >= 0) try { Thread.sleep(minOf(comeca, 5000L) + 150L) } catch (_: InterruptedException) {}
    }
}
