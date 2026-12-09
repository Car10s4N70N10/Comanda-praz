package com.comandaprazo.app

import android.app.Activity
import android.graphics.Paint
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView

/**
 * Tela Sobre (v3): marca C.R Software, contato clicável e anúncio do site c.rsoftware News.
 */
class SobreActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sobre)

        findViewById<Button>(R.id.btnVoltarSobre).setOnClickListener { finish() }

        val email = findViewById<TextView>(R.id.txtEmailSobre)
        email.paintFlags = email.paintFlags or Paint.UNDERLINE_TEXT_FLAG
        email.setOnClickListener { Util.abrirEmail(this) }

        val site = findViewById<TextView>(R.id.txtSiteSobre)
        site.paintFlags = site.paintFlags or Paint.UNDERLINE_TEXT_FLAG
        site.setOnClickListener { Util.abrirSite(this) }

        findViewById<View>(R.id.cardSiteSobre).setOnClickListener { Util.abrirSite(this) }
    }
}
