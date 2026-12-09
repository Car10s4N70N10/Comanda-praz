package com.comandaprazo.app

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.util.Calendar

/**
 * Tela de novo abastecimento (v2, seguindo os prints) — também usada para editar,
 * quando recebe "abastecimento_id". Aceita "cliente_id" para vir com o cliente
 * já selecionado (a partir da tela do cliente).
 */
class NovoAbastecimentoActivity : Activity() {

    private lateinit var db: DbHelper
    private var clienteSelecionado: Cliente? = null
    private var abastecimentoId: Long = 0
    private var filtrados: List<Cliente> = emptyList()
    private var dataHoraSelecionada: Long = System.currentTimeMillis()

    private lateinit var edtBusca: EditText
    private lateinit var listaClientes: ListView
    private lateinit var cardSelecionado: View
    private lateinit var txtSelNome: TextView
    private lateinit var txtSelDetalhe: TextView
    private lateinit var spnCombustivel: Spinner
    private lateinit var edtKm: EditText
    private lateinit var edtLitros: EditText
    private lateinit var edtValor: EditText
    private lateinit var txtDataHora: TextView
    private lateinit var btnSalvar: Button
    private lateinit var btnEscanear: Button

    // Scanner de comanda (v4)
    private var fotoUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_novo_abastecimento)
        db = DbHelper(this)
        abastecimentoId = intent.getLongExtra("abastecimento_id", 0)

        edtBusca = findViewById(R.id.edtBuscaCliente)
        listaClientes = findViewById(R.id.listaBuscaClientes)
        cardSelecionado = findViewById(R.id.cardClienteSelecionado)
        txtSelNome = findViewById(R.id.txtSelNome)
        txtSelDetalhe = findViewById(R.id.txtSelDetalhe)
        spnCombustivel = findViewById(R.id.spnCombustivelAbast)
        edtKm = findViewById(R.id.edtKm)
        edtLitros = findViewById(R.id.edtLitros)
        edtValor = findViewById(R.id.edtValor)
        txtDataHora = findViewById(R.id.txtDataHora)
        btnSalvar = findViewById(R.id.btnSalvarAbastecimento)
        btnEscanear = findViewById(R.id.btnEscanearComanda)

        findViewById<Button>(R.id.btnVoltarAbast).setOnClickListener { finish() }

        // Scanner de comanda (v4): só no lançamento novo (na edição fica escondido).
        if (abastecimentoId != 0L) btnEscanear.visibility = View.GONE
        btnEscanear.setOnClickListener { mostrarOpcoesScanner() }

        spnCombustivel.adapter = ArrayAdapter(
            this, R.layout.spinner_item, DbHelper.COMBUSTIVEIS
        ).apply { setDropDownViewResource(R.layout.spinner_dropdown_item) }

        findViewById<TextView>(R.id.btnNovoClienteRapido).setOnClickListener {
            startActivity(Intent(this, ClienteFormActivity::class.java))
        }

        edtBusca.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { atualizarLista() }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })

        listaClientes.setOnItemClickListener { _, _, pos, _ ->
            selecionar(filtrados[pos])
        }

        txtDataHora.setOnClickListener { escolherDataHora() }
        atualizarTextoDataHora()

        btnSalvar.setOnClickListener { salvar() }

        if (abastecimentoId != 0L) {
            findViewById<TextView>(R.id.txtTituloAbast).text = "Editar abastecimento"
            btnSalvar.text = "✓  Salvar alterações"
            val a = db.listarAbastecimentos().firstOrNull { it.id == abastecimentoId }
            if (a != null) {
                db.buscarCliente(a.clienteId)?.let { selecionar(it) }
                val idx = DbHelper.COMBUSTIVEIS.indexOf(a.combustivel)
                if (idx >= 0) spnCombustivel.setSelection(idx)
                edtKm.setText(if (a.km > 0) Util.numero(a.km) else "")
                edtLitros.setText(if (a.litros > 0) Util.numero(a.litros) else "")
                edtValor.setText(if (a.valor > 0) Util.numero(a.valor) else "")
                dataHoraSelecionada = a.dataHora
                atualizarTextoDataHora()
            }
        } else {
            val preId = intent.getLongExtra("cliente_id", 0)
            if (preId != 0L) db.buscarCliente(preId)?.let { selecionar(it) }
        }
    }

    override fun onResume() {
        super.onResume()
        atualizarLista()
        clienteSelecionado?.let { sel ->
            db.buscarCliente(sel.id)?.let { selecionar(it) }
        }
    }

    private fun atualizarLista() {
        // Com um cliente já selecionado e a busca vazia, a lista some (igual ao print).
        if (clienteSelecionado != null && edtBusca.text.toString().isBlank()) {
            filtrados = emptyList()
            listaClientes.visibility = View.GONE
            return
        }
        filtrados = db.listarClientes(edtBusca.text.toString().trim())
            .filter { it.id != clienteSelecionado?.id }
        listaClientes.adapter = object : ArrayAdapter<Cliente>(
            this, R.layout.item_busca_cliente, R.id.txtBuscaNome, filtrados
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent)
                val c = getItem(position)!!
                v.findViewById<TextView>(R.id.txtBuscaNome).text = c.nome
                v.findViewById<TextView>(R.id.txtBuscaDetalhe).text =
                    "${c.placa} · ${c.modelo} · ${c.combustivel}"
                return v
            }
        }
        listaClientes.visibility = if (filtrados.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun selecionar(c: Cliente) {
        clienteSelecionado = c
        cardSelecionado.visibility = View.VISIBLE
        txtSelNome.text = c.nome
        txtSelDetalhe.text = "${c.placa} · ${c.modelo} · ${c.combustivel}"
        val idx = DbHelper.COMBUSTIVEIS.indexOf(c.combustivel)
        if (idx >= 0) spnCombustivel.setSelection(idx)
        atualizarLista()
    }

    private fun atualizarTextoDataHora() {
        txtDataHora.text = Util.dataHora(dataHoraSelecionada)
    }

    private fun escolherDataHora() {
        val cal = Calendar.getInstance().apply { timeInMillis = dataHoraSelecionada }
        DatePickerDialog(
            this,
            { _, ano, mes, dia ->
                TimePickerDialog(
                    this,
                    { _, hora, minuto ->
                        cal.set(Calendar.YEAR, ano)
                        cal.set(Calendar.MONTH, mes)
                        cal.set(Calendar.DAY_OF_MONTH, dia)
                        cal.set(Calendar.HOUR_OF_DAY, hora)
                        cal.set(Calendar.MINUTE, minuto)
                        cal.set(Calendar.SECOND, 0)
                        dataHoraSelecionada = cal.timeInMillis
                        atualizarTextoDataHora()
                    },
                    cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true
                ).show()
            },
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun salvar() {
        val cliente = clienteSelecionado
        if (cliente == null) {
            Toast.makeText(this, "Selecione o cliente na busca acima.", Toast.LENGTH_LONG).show()
            return
        }
        val valor = Util.parseNumero(edtValor.text.toString())
        if (valor <= 0) {
            Toast.makeText(this, "Informe o valor do abastecimento.", Toast.LENGTH_LONG).show()
            return
        }
        val litros = Util.parseNumero(edtLitros.text.toString())
        if (abastecimentoId == 0L) {
            db.inserirAbastecimento(
                Abastecimento(
                    clienteId = cliente.id,
                    combustivel = spnCombustivel.selectedItem.toString(),
                    km = Util.parseNumero(edtKm.text.toString()),
                    litros = litros,
                    valor = valor,
                    dataHora = dataHoraSelecionada,
                    status = "pendente"
                )
            )
            Toast.makeText(this, "Lançado no fiado para ${cliente.nome}.", Toast.LENGTH_SHORT).show()
        } else {
            val atual = db.listarAbastecimentos().firstOrNull { it.id == abastecimentoId }
            db.atualizarAbastecimento(
                Abastecimento(
                    id = abastecimentoId,
                    clienteId = cliente.id,
                    combustivel = spnCombustivel.selectedItem.toString(),
                    km = Util.parseNumero(edtKm.text.toString()),
                    litros = litros,
                    valor = valor,
                    dataHora = dataHoraSelecionada,
                    status = atual?.status ?: "pendente"
                )
            )
            Toast.makeText(this, "Abastecimento atualizado.", Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    // ---------- Scanner de comanda (v4, OCR offline com ML Kit) ----------

    private fun mostrarOpcoesScanner() {
        AlertDialog.Builder(this)
            .setTitle("Escanear comanda")
            .setItems(arrayOf("📷  Tirar foto", "🖼️  Escolher da galeria")) { _, which ->
                if (which == 0) abrirCamera() else abrirGaleria()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun abrirCamera() {
        try {
            val dir = File(cacheDir, "camera").apply { mkdirs() }
            val arquivo = File.createTempFile("comanda_", ".jpg", dir)
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", arquivo)
            fotoUri = uri
            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, uri)
                addFlags(
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQ_CAMERA)
        } catch (e: Exception) {
            Toast.makeText(this, "Não consegui abrir a câmera.", Toast.LENGTH_LONG).show()
        }
    }

    private fun abrirGaleria() {
        try {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
            @Suppress("DEPRECATION")
            startActivityForResult(
                Intent.createChooser(intent, "Escolher foto da comanda"), REQ_GALERIA
            )
        } catch (e: Exception) {
            Toast.makeText(this, "Não consegui abrir a galeria.", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Fluxo simples de câmera/galeria")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = when (requestCode) {
            REQ_CAMERA -> fotoUri
            REQ_GALERIA -> data?.data
            else -> null
        } ?: return
        processarFoto(uri)
    }

    private fun processarFoto(uri: Uri) {
        val progresso = AlertDialog.Builder(this)
            .setTitle("Escanear comanda")
            .setView(ProgressBar(this).apply {
                setPadding(48, 32, 48, 8)
            })
            .setMessage("Lendo a comanda...")
            .setCancelable(false)
            .show()
        try {
            val image = InputImage.fromFilePath(this, uri)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val texto = visionText.text
                    if (texto.isBlank()) {
                        mostrarErroLeitura()
                    } else {
                        aplicarLeitura(ComandaParser.extrair(texto))
                    }
                }
                .addOnFailureListener { mostrarErroLeitura() }
                .addOnCompleteListener {
                    progresso.dismiss()
                    try {
                        recognizer.close()
                    } catch (e: Exception) {
                        // ignora: fechamento do reconhecedor
                    }
                }
        } catch (e: Exception) {
            progresso.dismiss()
            mostrarErroLeitura()
        }
    }

    /** Preenche o formulário com o que o OCR detectou. Nada é salvo automaticamente. */
    private fun aplicarLeitura(r: ComandaExtraida) {
        if (!r.algumCampo()) {
            mostrarErroLeitura()
            return
        }
        val partes = mutableListOf<String>()

        if (r.placa != null) {
            val cliente = db.listarClientes().firstOrNull {
                ComandaParser.normalizarPlaca(it.placa) == r.placa
            }
            if (cliente != null) {
                selecionar(cliente)
                partes.add("placa ${r.placa} (cliente ${cliente.nome})")
            } else {
                // Mostra a placa na busca para o usuário achar/cadastrar o cliente.
                edtBusca.setText(r.placa)
                partes.add("placa ${r.placa} (cliente não cadastrado)")
            }
        }
        if (r.combustivel != null) {
            val idx = DbHelper.COMBUSTIVEIS.indexOf(r.combustivel)
            if (idx >= 0) spnCombustivel.setSelection(idx)
            partes.add(r.combustivel)
        }
        if (r.valor != null) {
            edtValor.setText(Util.numero(r.valor))
            partes.add(Util.moeda(r.valor))
        }
        if (r.litros != null) {
            edtLitros.setText(Util.numero(r.litros))
            partes.add("${Util.numero(r.litros)} L")
        }
        if (r.km != null) {
            edtKm.setText(r.km.toLong().toString())
            partes.add("km ${r.km.toLong()}")
        }
        if (r.dataHoraMillis != null) {
            dataHoraSelecionada = r.dataHoraMillis
            atualizarTextoDataHora()
            partes.add(Util.dataHora(r.dataHoraMillis))
        }

        AlertDialog.Builder(this)
            .setTitle("Comanda lida 📷")
            .setMessage(
                "Detectei: ${partes.joinToString(", ")}.\n\n" +
                    "Confira os campos antes de lançar no fiado."
            )
            .setPositiveButton("OK", null)
            .show()
    }

    private fun mostrarErroLeitura() {
        AlertDialog.Builder(this)
            .setTitle("Escanear comanda")
            .setMessage(
                "Não consegui ler a comanda. " +
                    "Tente de novo, mais de perto e com boa luz."
            )
            .setPositiveButton("OK", null)
            .show()
    }

    companion object {
        private const val REQ_CAMERA = 4101
        private const val REQ_GALERIA = 4102
    }
}
