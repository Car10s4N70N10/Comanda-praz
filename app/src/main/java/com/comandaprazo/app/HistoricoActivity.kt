package com.comandaprazo.app

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView

/** Histórico geral de abastecimentos (todos os clientes). */
class HistoricoActivity : Activity() {

    private lateinit var db: DbHelper
    private lateinit var lista: ListView
    private lateinit var txtVazio: TextView
    private var itens: List<Abastecimento> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_historico)
        db = DbHelper(this)
        lista = findViewById(R.id.listaHistorico)
        txtVazio = findViewById(R.id.txtSemHistorico)

        findViewById<Button>(R.id.btnVoltarHist).setOnClickListener { finish() }
        lista.setOnItemClickListener { _, _, pos, _ ->
            Opcoes.mostrar(this, db, itens[pos]) { recarregar() }
        }
    }

    override fun onResume() {
        super.onResume()
        recarregar()
    }

    private fun recarregar() {
        itens = db.listarAbastecimentos()
        txtVazio.visibility = if (itens.isEmpty()) View.VISIBLE else View.GONE
        lista.adapter = object : ArrayAdapter<Abastecimento>(
            this, R.layout.item_abastecimento, R.id.txtAbastLinha1, itens
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent)
                val a = getItem(position)!!
                v.findViewById<TextView>(R.id.txtAbastLinha1).text =
                    "${Util.dataHora(a.dataHora)} — ${a.clienteNome} (${a.placa})"
                v.findViewById<TextView>(R.id.txtAbastLinha2).text =
                    "${a.combustivel} • ${Util.numero(a.litros)} L • ${Util.moeda(a.valor)} • km ${Util.numero(a.km)} • " +
                        if (a.status == "pago") "✅ PAGO" else "⏳ PENDENTE (a prazo)"
                return v
            }
        }
    }
}
