package com.comandaprazo.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView

/** Detalhes de um cliente: dados, pendência, histórico dele e ações. */
class ClienteDetalheActivity : Activity() {

    private lateinit var db: DbHelper
    private var clienteId: Long = 0
    private lateinit var lista: ListView
    private lateinit var txtSemHist: TextView
    private var itens: List<Abastecimento> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cliente_detalhe)
        db = DbHelper(this)
        clienteId = intent.getLongExtra("cliente_id", 0)

        lista = findViewById(R.id.listaDetalheHist)
        txtSemHist = findViewById(R.id.txtDetalheSemHist)

        findViewById<Button>(R.id.btnVoltarDetalhe).setOnClickListener { finish() }

        findViewById<Button>(R.id.btnDetalheNovoAbast).setOnClickListener {
            val intent = Intent(this, NovoAbastecimentoActivity::class.java)
            intent.putExtra("cliente_id", clienteId)
            startActivity(intent)
        }
        findViewById<Button>(R.id.btnDetalheEditar).setOnClickListener {
            val intent = Intent(this, ClienteFormActivity::class.java)
            intent.putExtra("cliente_id", clienteId)
            startActivity(intent)
        }
        findViewById<Button>(R.id.btnDetalheCompartilhar).setOnClickListener {
            val c = db.buscarCliente(clienteId)
            Util.compartilhar(this, db.resumoCliente(clienteId), "Resumo de ${c?.nome ?: "cliente"}")
        }

        lista.setOnItemClickListener { _, _, pos, _ ->
            Opcoes.mostrar(this, db, itens[pos]) { recarregar() }
        }
    }

    override fun onResume() {
        super.onResume()
        recarregar()
    }

    private fun recarregar() {
        val c = db.buscarCliente(clienteId)
        if (c == null) {
            // Cliente foi excluído (pela tela de edição): volta para a tela inicial.
            finish()
            return
        }
        findViewById<TextView>(R.id.txtDetalheNome).text = c.nome
        findViewById<TextView>(R.id.txtDetalhePlaca).text = c.placa
        findViewById<TextView>(R.id.txtDetalheModelo).text = c.modelo

        val infos = mutableListOf<String>()
        infos.add("Combustível usual: ${c.combustivel}")
        if (c.telefone.isNotBlank()) infos.add("Telefone: ${c.telefone}")
        if (c.observacao.isNotBlank()) infos.add("Obs.: ${c.observacao}")
        findViewById<TextView>(R.id.txtDetalheInfo).text = infos.joinToString("\n")

        val pendente = db.totalPendenteCliente(clienteId)
        val txtPendente = findViewById<TextView>(R.id.txtDetalhePendente)
        if (pendente > 0) {
            txtPendente.text = "Pendente: ${Util.moeda(pendente)}"
            txtPendente.setTextColor(Color.parseColor("#E67E00"))
        } else {
            txtPendente.text = "✓ Em dia — nada pendente"
            txtPendente.setTextColor(Color.parseColor("#1E9E57"))
        }

        itens = db.listarAbastecimentos(clienteId)
        txtSemHist.visibility = if (itens.isEmpty()) View.VISIBLE else View.GONE
        lista.adapter = object : ArrayAdapter<Abastecimento>(
            this, R.layout.item_abastecimento, R.id.txtAbastLinha1, itens
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent)
                val a = getItem(position)!!
                v.findViewById<TextView>(R.id.txtAbastLinha1).text =
                    "${Util.dataHora(a.dataHora)} — ${Util.moeda(a.valor)}"
                v.findViewById<TextView>(R.id.txtAbastLinha2).text =
                    "${a.combustivel} • ${Util.numero(a.litros)} L • km ${Util.numero(a.km)} • " +
                        if (a.status == "pago") "✅ PAGO" else "⏳ PENDENTE (a prazo)"
                return v
            }
        }
    }
}
