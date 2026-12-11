package com.comandaprazo.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView

/**
 * Tela inicial (v2, seguindo os prints de referência):
 * TOTAL A RECEBER em destaque, botões grandes e a lista de clientes na própria tela.
 */
class MainActivity : Activity() {

    private lateinit var db: DbHelper
    private lateinit var txtTotalReceber: TextView
    private lateinit var txtSubtitulo: TextView
    private lateinit var txtTotalDia: TextView
    private lateinit var txtSemClientes: TextView
    private lateinit var edtBusca: EditText
    private lateinit var lista: ListView
    private var clientes: List<Cliente> = emptyList()
    private var pendentesPorCliente: Map<Long, Double> = emptyMap()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        db = DbHelper(this)

        txtTotalReceber = findViewById(R.id.txtTotalReceber)
        txtSubtitulo = findViewById(R.id.txtSubtitulo)
        txtTotalDia = findViewById(R.id.txtTotalDia)
        txtSemClientes = findViewById(R.id.txtSemClientes)
        edtBusca = findViewById(R.id.edtBuscaMain)
        lista = findViewById(R.id.listaClientesMain)

        findViewById<Button>(R.id.btnNovoAbastecimento).setOnClickListener {
            startActivity(Intent(this, NovoAbastecimentoActivity::class.java))
        }
        findViewById<Button>(R.id.btnCadastrarCliente).setOnClickListener {
            startActivity(Intent(this, ClienteFormActivity::class.java))
        }
        findViewById<TextView>(R.id.btnHistorico).setOnClickListener {
            startActivity(Intent(this, HistoricoActivity::class.java))
        }
        findViewById<TextView>(R.id.btnResumoDia).setOnClickListener {
            Util.compartilhar(this, db.resumoDoDia(), "Abastecimentos de hoje")
        }
        findViewById<View>(R.id.cardSite).setOnClickListener { Util.abrirSite(this) }
        findViewById<TextView>(R.id.btnSobre).setOnClickListener {
            startActivity(Intent(this, SobreActivity::class.java))
        }

        // CR Ads oficial (v4.1): banner no rodapé, faixa própria abaixo do
        // cartão do site; sem internet/sem anúncio ele fica escondido.
        CrAds.iniciar(this)

        edtBusca.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { atualizarLista() }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })

        lista.setOnItemClickListener { _, _, pos, _ ->
            val intent = Intent(this, ClienteDetalheActivity::class.java)
            intent.putExtra("cliente_id", clientes[pos].id)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        atualizarCabecalho()
        atualizarLista()
    }

    private fun atualizarCabecalho() {
        val total = db.totalPendente()
        txtTotalReceber.text = Util.moeda(total)
        val devendo = db.qtdClientesDevendo()
        txtSubtitulo.text = when {
            devendo == 0 -> "Ninguém devendo agora."
            devendo == 1 -> "1 cliente devendo agora."
            else -> "$devendo clientes devendo agora."
        }
        txtTotalDia.text = "Total de hoje: ${Util.moeda(db.totalDoDia())}"
    }

    private fun atualizarLista() {
        pendentesPorCliente = db.pendentesPorCliente().associate { it.first.id to it.second }
        clientes = db.listarClientes(edtBusca.text.toString().trim())
        txtSemClientes.visibility = if (clientes.isEmpty()) View.VISIBLE else View.GONE
        val verde = Color.parseColor("#1E9E57")
        val laranja = Color.parseColor("#E67E00")
        lista.adapter = object : ArrayAdapter<Cliente>(
            this, R.layout.item_cliente_main, R.id.txtItemNome, clientes
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent)
                val c = getItem(position)!!
                v.findViewById<TextView>(R.id.txtItemNome).text = c.nome
                v.findViewById<TextView>(R.id.txtItemPlaca).text = c.placa
                v.findViewById<TextView>(R.id.txtItemModelo).text = c.modelo
                val status = v.findViewById<TextView>(R.id.txtItemStatus)
                val pendente = pendentesPorCliente[c.id] ?: 0.0
                if (pendente > 0) {
                    status.text = Util.moeda(pendente)
                    status.setTextColor(laranja)
                } else {
                    status.text = "✓ Em dia"
                    status.setTextColor(verde)
                }
                return v
            }
        }
    }
}
