package com.comandaprazo.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Util {
    private val locale = Locale("pt", "BR")
    private val fmtMoeda = NumberFormat.getCurrencyInstance(locale)
    private val fmtNumero = NumberFormat.getNumberInstance(locale).apply {
        maximumFractionDigits = 3
    }
    private val fmtDataHora = SimpleDateFormat("dd/MM/yyyy HH:mm", locale)
    private val fmtData = SimpleDateFormat("dd/MM/yyyy", locale)
    private val fmtHora = SimpleDateFormat("HH:mm", locale)

    fun moeda(v: Double): String = fmtMoeda.format(v)
    fun numero(v: Double): String = fmtNumero.format(v)
    fun dataHora(ts: Long): String = fmtDataHora.format(Date(ts))
    fun data(ts: Long): String = fmtData.format(Date(ts))
    fun hora(ts: Long): String = fmtHora.format(Date(ts))

    /** Converte texto digitado (aceita vírgula) para Double. */
    fun parseNumero(texto: String): Double {
        val t = texto.trim()
        return if (t.contains(",")) {
            // formato brasileiro: 1.234,56
            t.replace(".", "").replace(",", ".").toDoubleOrNull() ?: 0.0
        } else {
            t.toDoubleOrNull() ?: 0.0
        }
    }

    // ---- Marca C.R Software: contato e site (v3) ----
    const val MARCA = "C.R Software"
    const val EMAIL_CONTATO = "unbrellagames@gmail.com"
    const val SITE_URL = "https://crsoftwarenews.pages.dev"
    const val SITE_ROTULO = "crsoftwarenews.pages.dev"

    /** Abre o site c.rsoftware News no navegador. */
    fun abrirSite(activity: Activity) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SITE_URL)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(activity, "Nenhum navegador encontrado para abrir o site.", Toast.LENGTH_SHORT).show()
        }
    }

    /** Abre o app de e-mail já endereçado para o contato da C.R Software. */
    fun abrirEmail(activity: Activity) {
        try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:$EMAIL_CONTATO")
                putExtra(Intent.EXTRA_SUBJECT, "Contato — Comanda Prazo")
            }
            activity.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(activity, "Nenhum app de e-mail encontrado. Escreva para $EMAIL_CONTATO", Toast.LENGTH_LONG).show()
        }
    }

    fun compartilhar(activity: Activity, texto: String, titulo: String = "Resumo") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texto)
            putExtra(Intent.EXTRA_SUBJECT, titulo)
        }
        activity.startActivity(Intent.createChooser(intent, "Compartilhar resumo"))
    }
}
