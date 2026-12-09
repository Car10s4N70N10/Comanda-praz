package com.comandaprazo.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent

/** Menu de ações de um abastecimento (usado no histórico geral e na tela do cliente). */
object Opcoes {

    fun mostrar(activity: Activity, db: DbHelper, a: Abastecimento, aoMudar: () -> Unit) {
        val opcoes = arrayOf(
            if (a.status == "pago") "Marcar como pendente" else "Marcar como pago",
            "Editar",
            "Compartilhar resumo do cliente",
            "Excluir"
        )
        AlertDialog.Builder(activity)
            .setTitle("${a.clienteNome} — ${Util.moeda(a.valor)}")
            .setItems(opcoes) { _, which ->
                when (which) {
                    0 -> {
                        db.mudarStatus(a.id, if (a.status == "pago") "pendente" else "pago")
                        aoMudar()
                    }
                    1 -> {
                        val intent = Intent(activity, NovoAbastecimentoActivity::class.java)
                        intent.putExtra("abastecimento_id", a.id)
                        activity.startActivity(intent)
                    }
                    2 -> Util.compartilhar(activity, db.resumoCliente(a.clienteId), "Resumo de ${a.clienteNome}")
                    3 -> {
                        AlertDialog.Builder(activity)
                            .setTitle("Excluir abastecimento")
                            .setMessage("Excluir este registro?")
                            .setPositiveButton("Excluir") { _, _ ->
                                db.excluirAbastecimento(a.id)
                                aoMudar()
                            }
                            .setNegativeButton("Cancelar", null)
                            .show()
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
