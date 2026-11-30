package br.unicamp.bandeco.core.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import br.unicamp.bandeco.R

object Notificacoes {

    const val CANAL_CARDAPIO = "cardapio"
    const val CANAL_SALDO = "saldo"

    private const val ID_CARDAPIO = 1001
    private const val ID_SALDO = 1003

    private const val PACOTE_CARTEIRINHA_UNICAMP = "br.unicamp.carteirinha"

    fun criarCanais(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val canais = listOf(
            NotificationChannel(
                CANAL_CARDAPIO,
                "Cardápio do dia",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Resumo do almoço e do jantar antes do horário de abertura."
            },
            NotificationChannel(
                CANAL_SALDO,
                "Saldo do cartão RA",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Avisos quando restam poucas refeições no cartão universitário."
            },
        )
        manager.createNotificationChannels(canais)
    }

    fun notificarCardapio(
        context: Context,
        titulo: String,
        resumoLinha: String,
        textoCompleto: String,
        textoCompartilhar: String,
    ) {
        if (!podeNotificar(context, CANAL_CARDAPIO)) return

        val shareIntent = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, textoCompartilhar)
            },
            "Compartilhar cardápio",
        )
        val sharePendingIntent = PendingIntent.getActivity(
            context,
            ID_CARDAPIO + 10,
            shareIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, CANAL_CARDAPIO)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.brand_vermelho))
            .setContentTitle(titulo)
            .setContentText(resumoLinha)
            .setStyle(NotificationCompat.BigTextStyle().bigText(textoCompleto))
            .setAutoCancel(true)
            .setContentIntent(appLaunchPendingIntent(context, ID_CARDAPIO))
            .addAction(R.drawable.ic_share, "Compartilhar", sharePendingIntent)

        disparar(context, ID_CARDAPIO, builder.build())
    }

    fun notificarSaldoBaixo(
        context: Context,
        saldoFormatado: String,
        refeicoesRestantes: Int,
    ): Boolean {
        if (!podeNotificar(context, CANAL_SALDO)) return false

        val titulo = "Saldo baixo no cartão RA"
        val resumo = "$saldoFormatado · $refeicoesRestantes ref. restantes"
        val corpo = "Seu saldo atual é $saldoFormatado (cerca de $refeicoesRestantes refeições). Recarregue pela Carteirinha Digital antes da próxima fila."

        val carteirinhaIntent = context.packageManager
            .getLaunchIntentForPackage(PACOTE_CARTEIRINHA_UNICAMP)
            ?: context.packageManager.getLaunchIntentForPackage(context.packageName)

        val builder = NotificationCompat.Builder(context, CANAL_SALDO)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.brand_vermelho))
            .setContentTitle(titulo)
            .setContentText(resumo)
            .setStyle(NotificationCompat.BigTextStyle().bigText(corpo))
            .setAutoCancel(true)
            .setContentIntent(appLaunchPendingIntent(context, ID_SALDO))

        if (carteirinhaIntent != null) {
            val carteirinhaPi = PendingIntent.getActivity(
                context,
                ID_SALDO + 10,
                carteirinhaIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "Abrir Carteirinha", carteirinhaPi)
        }

        disparar(context, ID_SALDO, builder.build())
        return true
    }

    @SuppressLint("MissingPermission")
    private fun disparar(context: Context, id: Int, notification: Notification) {
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    private fun appLaunchPendingIntent(context: Context, requestCode: Int): PendingIntent? {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: return null
        return PendingIntent.getActivity(
            context,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun podeNotificar(context: Context, channelId: String): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        criarCanais(context)
        val channel = context.getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(channelId)
        return channel?.importance != NotificationManager.IMPORTANCE_NONE
    }
}
