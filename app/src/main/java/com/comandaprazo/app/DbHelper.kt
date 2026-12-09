package com.comandaprazo.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.Calendar

data class Cliente(
    var id: Long = 0,
    var nome: String = "",
    var placa: String = "",
    var modelo: String = "",
    var combustivel: String = "",
    var telefone: String = "",
    var observacao: String = ""
) {
    override fun toString(): String = "$nome — $placa ($modelo)"
}

data class Abastecimento(
    var id: Long = 0,
    var clienteId: Long = 0,
    var clienteNome: String = "",
    var placa: String = "",
    var modelo: String = "",
    var combustivel: String = "",
    var km: Double = 0.0,
    var litros: Double = 0.0,
    var valor: Double = 0.0,
    var dataHora: Long = 0L,
    var status: String = "pendente" // pendente | pago
)

class DbHelper(context: Context) : SQLiteOpenHelper(context, "comanda_prazo.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE clientes(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                nome TEXT NOT NULL,
                placa TEXT NOT NULL,
                modelo TEXT NOT NULL,
                combustivel TEXT NOT NULL,
                telefone TEXT DEFAULT '',
                observacao TEXT DEFAULT ''
            )"""
        )
        db.execSQL(
            """CREATE TABLE abastecimentos(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                cliente_id INTEGER NOT NULL,
                combustivel TEXT NOT NULL,
                km REAL DEFAULT 0,
                litros REAL DEFAULT 0,
                valor REAL DEFAULT 0,
                data_hora INTEGER NOT NULL,
                status TEXT NOT NULL DEFAULT 'pendente',
                FOREIGN KEY(cliente_id) REFERENCES clientes(id) ON DELETE CASCADE
            )"""
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // v1 -> v2: adiciona a coluna "observacao" em clientes SEM apagar dados existentes.
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE clientes ADD COLUMN observacao TEXT DEFAULT ''")
        }
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    // ---------- Clientes ----------

    fun inserirCliente(c: Cliente): Long {
        val v = ContentValues().apply {
            put("nome", c.nome); put("placa", c.placa); put("modelo", c.modelo)
            put("combustivel", c.combustivel); put("telefone", c.telefone)
            put("observacao", c.observacao)
        }
        return writableDatabase.insert("clientes", null, v)
    }

    fun atualizarCliente(c: Cliente) {
        val v = ContentValues().apply {
            put("nome", c.nome); put("placa", c.placa); put("modelo", c.modelo)
            put("combustivel", c.combustivel); put("telefone", c.telefone)
            put("observacao", c.observacao)
        }
        writableDatabase.update("clientes", v, "id=?", arrayOf(c.id.toString()))
    }

    fun excluirCliente(id: Long) {
        writableDatabase.delete("abastecimentos", "cliente_id=?", arrayOf(id.toString()))
        writableDatabase.delete("clientes", "id=?", arrayOf(id.toString()))
    }

    fun listarClientes(busca: String = ""): List<Cliente> {
        val lista = mutableListOf<Cliente>()
        val db = readableDatabase
        val cursor = if (busca.isBlank()) {
            db.query("clientes", null, null, null, null, null, "nome COLLATE NOCASE ASC")
        } else {
            val like = "%$busca%"
            db.query(
                "clientes", null, "nome LIKE ? OR placa LIKE ? OR modelo LIKE ?",
                arrayOf(like, like, like),
                null, null, "nome COLLATE NOCASE ASC"
            )
        }
        cursor.use {
            while (it.moveToNext()) {
                lista.add(
                    Cliente(
                        id = it.getLong(it.getColumnIndexOrThrow("id")),
                        nome = it.getString(it.getColumnIndexOrThrow("nome")),
                        placa = it.getString(it.getColumnIndexOrThrow("placa")),
                        modelo = it.getString(it.getColumnIndexOrThrow("modelo")),
                        combustivel = it.getString(it.getColumnIndexOrThrow("combustivel")),
                        telefone = it.getString(it.getColumnIndexOrThrow("telefone")) ?: "",
                        observacao = it.getString(it.getColumnIndexOrThrow("observacao")) ?: ""
                    )
                )
            }
        }
        return lista
    }

    fun buscarCliente(id: Long): Cliente? = listarClientes().firstOrNull { it.id == id }

    // ---------- Abastecimentos ----------

    fun inserirAbastecimento(a: Abastecimento): Long {
        val v = ContentValues().apply {
            put("cliente_id", a.clienteId); put("combustivel", a.combustivel)
            put("km", a.km); put("litros", a.litros); put("valor", a.valor)
            put("data_hora", a.dataHora); put("status", a.status)
        }
        return writableDatabase.insert("abastecimentos", null, v)
    }

    fun atualizarAbastecimento(a: Abastecimento) {
        val v = ContentValues().apply {
            put("cliente_id", a.clienteId); put("combustivel", a.combustivel)
            put("km", a.km); put("litros", a.litros); put("valor", a.valor)
            put("data_hora", a.dataHora)
            put("status", a.status)
        }
        writableDatabase.update("abastecimentos", v, "id=?", arrayOf(a.id.toString()))
    }

    fun excluirAbastecimento(id: Long) {
        writableDatabase.delete("abastecimentos", "id=?", arrayOf(id.toString()))
    }

    fun mudarStatus(id: Long, status: String) {
        val v = ContentValues().apply { put("status", status) }
        writableDatabase.update("abastecimentos", v, "id=?", arrayOf(id.toString()))
    }

    fun listarAbastecimentos(clienteId: Long? = null, somentePendentes: Boolean = false): List<Abastecimento> {
        val lista = mutableListOf<Abastecimento>()
        val sql = StringBuilder(
            """SELECT a.id, a.cliente_id, a.combustivel, a.km, a.litros, a.valor, a.data_hora, a.status,
                      c.nome, c.placa, c.modelo
               FROM abastecimentos a JOIN clientes c ON c.id = a.cliente_id"""
        )
        val conds = mutableListOf<String>()
        if (clienteId != null) conds.add("a.cliente_id = $clienteId")
        if (somentePendentes) conds.add("a.status = 'pendente'")
        if (conds.isNotEmpty()) sql.append(" WHERE ").append(conds.joinToString(" AND "))
        sql.append(" ORDER BY a.data_hora DESC")
        readableDatabase.rawQuery(sql.toString(), null).use {
            while (it.moveToNext()) {
                lista.add(
                    Abastecimento(
                        id = it.getLong(0), clienteId = it.getLong(1), combustivel = it.getString(2),
                        km = it.getDouble(3), litros = it.getDouble(4), valor = it.getDouble(5),
                        dataHora = it.getLong(6), status = it.getString(7),
                        clienteNome = it.getString(8), placa = it.getString(9), modelo = it.getString(10)
                    )
                )
            }
        }
        return lista
    }

    // ---------- Totais e resumos ----------

    private fun soma(sql: String): Double {
        readableDatabase.rawQuery(sql, null).use {
            return if (it.moveToFirst()) it.getDouble(0) else 0.0
        }
    }

    fun totalPendente(): Double =
        soma("SELECT COALESCE(SUM(valor),0) FROM abastecimentos WHERE status='pendente'")

    fun totalPendenteCliente(clienteId: Long): Double =
        soma("SELECT COALESCE(SUM(valor),0) FROM abastecimentos WHERE status='pendente' AND cliente_id=$clienteId")

    fun totalDoDia(): Double {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val inicio = cal.timeInMillis
        val fim = inicio + 24L * 60 * 60 * 1000
        return soma("SELECT COALESCE(SUM(valor),0) FROM abastecimentos WHERE data_hora >= $inicio AND data_hora < $fim")
    }

    fun pendentesPorCliente(): List<Pair<Cliente, Double>> {
        val out = mutableListOf<Pair<Cliente, Double>>()
        val sql = """SELECT c.id, c.nome, c.placa, c.modelo, c.combustivel, c.telefone, c.observacao, COALESCE(SUM(a.valor),0) AS total
                     FROM clientes c JOIN abastecimentos a ON a.cliente_id = c.id AND a.status='pendente'
                     GROUP BY c.id ORDER BY total DESC"""
        readableDatabase.rawQuery(sql, null).use {
            while (it.moveToNext()) {
                out.add(
                    Cliente(it.getLong(0), it.getString(1), it.getString(2), it.getString(3), it.getString(4), it.getString(5) ?: "", it.getString(6) ?: "")
                            to it.getDouble(7)
                )
            }
        }
        return out
    }

    /** Quantos clientes têm pelo menos um abastecimento pendente. */
    fun qtdClientesDevendo(): Int {
        readableDatabase.rawQuery(
            "SELECT COUNT(DISTINCT cliente_id) FROM abastecimentos WHERE status='pendente'", null
        ).use {
            return if (it.moveToFirst()) it.getInt(0) else 0
        }
    }

    fun resumoCliente(clienteId: Long): String {
        val c = buscarCliente(clienteId) ?: return ""
        val pendentes = listarAbastecimentos(clienteId, somentePendentes = true)
        val sb = StringBuilder()
        sb.appendLine("⛽ *Resumo de abastecimentos a prazo*")
        sb.appendLine("Cliente: ${c.nome}")
        sb.appendLine("Veículo: ${c.modelo} — Placa: ${c.placa}")
        sb.appendLine()
        if (pendentes.isEmpty()) {
            sb.appendLine("Nenhuma pendência. Tudo pago. ✅")
        } else {
            for (a in pendentes.sortedBy { it.dataHora }) {
                sb.appendLine("• ${Util.dataHora(a.dataHora)} — ${a.combustivel} — ${Util.numero(a.litros)} L — ${Util.moeda(a.valor)} (km ${Util.numero(a.km)})")
            }
            sb.appendLine()
            sb.appendLine("*Total pendente: ${Util.moeda(totalPendenteCliente(clienteId))}*")
        }
        return sb.toString().trim()
    }

    fun resumoDoDia(): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val inicio = cal.timeInMillis
        val fim = inicio + 24L * 60 * 60 * 1000
        val doDia = listarAbastecimentos().filter { it.dataHora in inicio until fim }
        val sb = StringBuilder()
        sb.appendLine("⛽ *Abastecimentos de hoje (${Util.data(inicio)})*")
        sb.appendLine()
        if (doDia.isEmpty()) {
            sb.appendLine("Nenhum abastecimento registrado hoje.")
        } else {
            for (a in doDia.sortedBy { it.dataHora }) {
                val st = if (a.status == "pago") "pago" else "a prazo"
                sb.appendLine("• ${Util.hora(a.dataHora)} — ${a.clienteNome} (${a.placa}) — ${a.combustivel} — ${Util.numero(a.litros)} L — ${Util.moeda(a.valor)} [$st]")
            }
            sb.appendLine()
            sb.appendLine("*Total do dia: ${Util.moeda(doDia.sumOf { it.valor })}*")
            val pend = doDia.filter { it.status == "pendente" }.sumOf { it.valor }
            sb.appendLine("Pendente de hoje: ${Util.moeda(pend)}")
        }
        return sb.toString().trim()
    }

    companion object {
        val COMBUSTIVEIS = listOf(
            "Diesel S10", "Diesel S500/comum", "Gasolina comum",
            "Gasolina aditivada", "Etanol", "Arla 32"
        )
    }
}
