package com.comandaprazo.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView

class ClientesActivity : Activity() {

    private lateinit var db: DbHelper
    private lateinit var lista: ListView
    private lateinit var txtVazio: TextView
    private var clientes: List<Cliente> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_clientes)
        db = DbHelper(this)
        lista = findViewById(R.id.listaClientes)
        txtVazio = findViewById(R.id.txtSemClientes)

        findViewById<Button>(R.id.btnNovoCliente).setOnClickListener {
            startActivity(Intent(this, ClienteFormActivity::class.java))
        }
        lista.setOnItemClickListener { _, _, pos, _ ->
            val intent = Intent(this, ClienteFormActivity::class.java)
            intent.putExtra("cliente_id", clientes[pos].id)
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        clientes = db.listarClientes()
        txtVazio.visibility = if (clientes.isEmpty()) View.VISIBLE else View.GONE
        lista.adapter = object : ArrayAdapter<Cliente>(this, R.layout.item_cliente, R.id.txtClienteLinha1, clientes) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent)
                val c = getItem(position)!!
                v.findViewById<TextView>(R.id.txtClienteLinha1).text = "${c.nome} — ${c.placa}"
                val pendente = db.totalPendenteCliente(c.id)
                v.findViewById<TextView>(R.id.txtClienteLinha2).text =
                    "${c.modelo} • ${c.combustivel}" +
                        if (pendente > 0) " • Pendente: ${Util.moeda(pendente)}" else ""
                return v
            }
        }
    }
}
