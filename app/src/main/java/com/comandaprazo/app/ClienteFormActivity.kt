package com.comandaprazo.app

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

/**
 * Cadastro/edição de cliente (v2, seguindo os prints):
 * nome, placa e telefone lado a lado, veículo, combustível usual e observação.
 */
class ClienteFormActivity : Activity() {

    private lateinit var db: DbHelper
    private var clienteId: Long = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cliente_form)
        db = DbHelper(this)
        clienteId = intent.getLongExtra("cliente_id", 0)

        val edtNome = findViewById<EditText>(R.id.edtNome)
        val edtPlaca = findViewById<EditText>(R.id.edtPlaca)
        val edtModelo = findViewById<EditText>(R.id.edtModelo)
        val edtTelefone = findViewById<EditText>(R.id.edtTelefone)
        val edtObservacao = findViewById<EditText>(R.id.edtObservacao)
        val spnCombustivel = findViewById<Spinner>(R.id.spnCombustivel)
        val btnSalvar = findViewById<Button>(R.id.btnSalvarCliente)
        val btnExcluir = findViewById<TextView>(R.id.btnExcluirCliente)
        val txtTitulo = findViewById<TextView>(R.id.txtTituloForm)

        findViewById<Button>(R.id.btnVoltarForm).setOnClickListener { finish() }

        spnCombustivel.adapter = ArrayAdapter(
            this, R.layout.spinner_item, DbHelper.COMBUSTIVEIS
        ).apply { setDropDownViewResource(R.layout.spinner_dropdown_item) }

        if (clienteId != 0L) {
            txtTitulo.text = "Editar cliente"
            btnSalvar.text = "✓  Salvar alterações"
            db.buscarCliente(clienteId)?.let { c ->
                edtNome.setText(c.nome)
                edtPlaca.setText(c.placa)
                edtModelo.setText(c.modelo)
                edtTelefone.setText(c.telefone)
                edtObservacao.setText(c.observacao)
                val idx = DbHelper.COMBUSTIVEIS.indexOf(c.combustivel)
                if (idx >= 0) spnCombustivel.setSelection(idx)
            }
            btnExcluir.visibility = View.VISIBLE
        } else {
            btnExcluir.visibility = View.GONE
        }

        btnSalvar.setOnClickListener {
            val nome = edtNome.text.toString().trim()
            if (nome.isEmpty()) {
                Toast.makeText(this, "Informe o nome do cliente.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val c = Cliente(
                id = clienteId,
                nome = nome,
                placa = edtPlaca.text.toString().trim().uppercase(),
                modelo = edtModelo.text.toString().trim(),
                combustivel = spnCombustivel.selectedItem.toString(),
                telefone = edtTelefone.text.toString().trim(),
                observacao = edtObservacao.text.toString().trim()
            )
            if (clienteId == 0L) db.inserirCliente(c) else db.atualizarCliente(c)
            Toast.makeText(this, "Cliente salvo.", Toast.LENGTH_SHORT).show()
            finish()
        }

        btnExcluir.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Excluir cliente")
                .setMessage("Excluir este cliente e todos os abastecimentos dele?")
                .setPositiveButton("Excluir") { _, _ ->
                    db.excluirCliente(clienteId)
                    finish()
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }
    }
}
