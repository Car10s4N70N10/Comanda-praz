package com.comandaprazo.app

import java.util.Calendar

/** Campos detectados em uma comanda a partir do texto bruto lido pelo OCR. */
data class ComandaExtraida(
    val placa: String? = null,
    val combustivel: String? = null,
    val valor: Double? = null,
    val litros: Double? = null,
    val km: Double? = null,
    val dataHoraMillis: Long? = null
) {
    fun algumCampo(): Boolean =
        placa != null || combustivel != null || valor != null ||
            litros != null || km != null || dataHoraMillis != null
}

/**
 * Extrai os campos da comanda (placa, combustível, valor, litros, km e data)
 * do texto bruto do OCR. Classe pura Kotlin (sem Android), testável em JVM.
 *
 * É conservador de propósito: campo ambíguo ou não encontrado fica null
 * (o usuário confere e completa na tela antes de lançar).
 */
object ComandaParser {

    // ---------- números ----------

    /** Token numérico em formato brasileiro: 1.250,00 / 452.300 / 58,2 / 350 */
    private val NUMERO = Regex("""(?:\d{1,3}(?:\.\d{3})+|\d+)(?:,\d+)?""")

    /** "1.250,00" -> 1250.0 · "452.300" -> 452300.0 · "58,2" -> 58.2 · "350" -> 350.0 */
    fun parseNumeroBR(bruto: String): Double? {
        var t = bruto.trim().trim('.', ',').replace(" ", "")
        if (t.isEmpty()) return null
        t = when {
            t.contains(",") -> t.replace(".", "").replace(",", ".")
            Regex("""^\d{1,3}(\.\d{3})+$""").matches(t) -> t.replace(".", "")
            else -> t
        }
        return t.toDoubleOrNull()
    }

    private fun numeros(texto: String): List<Double> =
        NUMERO.findAll(texto).mapNotNull { parseNumeroBR(it.value) }.toList()

    // ---------- placa ----------

    // Mercosul: ABC1D23 · Antiga: ABC-1234 · Variante (mockup/OCR): ABC123D
    private val PLACA_MERCOSUL = Regex("""(?<![A-Z0-9])([A-Z]{3})[- ]?([0-9])([A-Z])([0-9]{2})(?![A-Z0-9])""")
    private val PLACA_ANTIGA = Regex("""(?<![A-Z0-9])([A-Z]{3})[- ]?([0-9]{4})(?![A-Z0-9])""")
    private val PLACA_VARIANTE = Regex("""(?<![A-Z0-9])([A-Z]{3})[- ]?([0-9]{3})([A-Z])(?![A-Z0-9])""")
    private val PLACAS = listOf(PLACA_MERCOSUL, PLACA_ANTIGA, PLACA_VARIANTE)

    // Versões sem lookaround, para o texto "compactado" (sem separadores).
    private val PLACAS_COMPACTO = listOf(
        Regex("""[A-Z]{3}[0-9][A-Z][0-9]{2}"""),
        Regex("""[A-Z]{3}[0-9]{4}"""),
        Regex("""[A-Z]{3}[0-9]{3}[A-Z]""")
    )

    /** Normaliza uma placa para comparação: maiúsculas, sem hífen/espaço. */
    fun normalizarPlaca(s: String): String =
        s.uppercase().filter { it.isLetterOrDigit() }

    private fun procurarPlaca(texto: String, padroes: List<Regex>): String? {
        for (re in padroes) {
            val m = re.find(texto) ?: continue
            return normalizarPlaca(m.value)
        }
        return null
    }

    private fun extrairPlaca(linhas: List<String>, texto: String): String? {
        // 1) linha rotulada "PLACA" (evita falsos positivos de outras linhas)
        for (linha in linhas) {
            if (linha.contains("PLACA")) procurarPlaca(linha, PLACAS)?.let { return it }
        }
        // 2) texto inteiro, com bordas de palavra
        procurarPlaca(texto, PLACAS)?.let { return it }
        // 3) fallback: texto compactado (OCR que separou/juntou os caracteres)
        val compacto = texto.filter { it.isLetterOrDigit() }
        return procurarPlaca(compacto, PLACAS_COMPACTO)
    }

    // ---------- combustível ----------

    /**
     * Palavras-chave em ordem de prioridade. Os retornos são EXATAMENTE
     * as opções de DbHelper.COMBUSTIVEIS (spinner do app).
     * "DIESEL" sozinho cai em Diesel S10 (é o diesel padrão dos postos hoje).
     */
    private fun extrairCombustivel(texto: String): String? = when {
        texto.contains("ARLA") -> "Arla 32"
        texto.contains("ADITIVAD") -> "Gasolina aditivada"
        Regex("""S\s?-?10(?![0-9])""").containsMatchIn(texto) -> "Diesel S10"
        Regex("""S\s?-?500(?![0-9])""").containsMatchIn(texto) -> "Diesel S500/comum"
        texto.contains("DIESEL") -> "Diesel S10"
        texto.contains("GASOLINA") -> "Gasolina comum"
        texto.contains("ETANOL") || texto.contains("ÁLCOOL") || texto.contains("ALCOOL") -> "Etanol"
        else -> null
    }

    // ---------- valor ----------

    private fun extrairValor(texto: String, linhas: List<String>): Double? {
        // 1) perto de "R$"
        Regex("""R\$\s*([0-9][0-9.,]*)""").find(texto)?.let { m ->
            parseNumeroBR(m.groupValues[1])?.let { return it }
        }
        // 2) linha com "VALOR" ou "TOTAL": usa o último número da linha
        for (linha in linhas) {
            if (linha.contains("VALOR") || linha.contains("TOTAL")) {
                val nums = numeros(linha)
                if (nums.isNotEmpty()) return nums.last()
            }
        }
        // 3) sem pista confiável: não chuta
        return null
    }

    // ---------- litros ----------

    private fun extrairLitros(texto: String, linhas: List<String>): Double? {
        // 1) linha rotulada
        for (linha in linhas) {
            if (linha.contains("LITRO") || linha.contains("QTD") || linha.contains("QUANTIDADE")) {
                val tokens = NUMERO.findAll(linha).toList()
                val tok = tokens.firstOrNull { it.value.contains(",") } ?: tokens.firstOrNull()
                if (tok != null) parseNumeroBR(tok.value)?.let { return it }
            }
        }
        // 2) número seguido de "L" (ex.: 45,10 L)
        Regex("""([0-9][0-9.,]*)\s*L(?![A-Za-z0-9])""").find(texto)?.let { m ->
            parseNumeroBR(m.groupValues[1])?.let { return it }
        }
        return null
    }

    // ---------- km ----------

    private fun digitosParteInteira(token: String): Int =
        token.substringBefore(",").replace(".", "").length

    private fun extrairKm(texto: String, linhas: List<String>): Double? {
        // 1) linha rotulada "KM": inteiro de 5 a 7 dígitos (aceita 452.300)
        for (linha in linhas) {
            if (linha.contains("KM")) {
                val candidatos = NUMERO.findAll(linha)
                    .filter { digitosParteInteira(it.value) in 5..7 }
                    .mapNotNull { parseNumeroBR(it.value) }
                    .toList()
                if (candidatos.isNotEmpty()) return candidatos.maxOrNull()
            }
        }
        // 2) fallback: número com separador de milhar solto no texto (ex.: 452.300),
        //    sem ser parte de data (09.12.2026) ou de outro número maior.
        val re = Regex("""(?<![0-9./])(?:\d{1,3}(?:\.\d{3})+)(?![0-9./])""")
        for (m in re.findAll(texto)) {
            if (m.value.replace(".", "").length in 5..7) {
                parseNumeroBR(m.value)?.let { return it }
            }
        }
        return null
    }

    // ---------- data ----------

    private fun extrairData(texto: String): Long? {
        val m = Regex("""(\d{2})/(\d{2})/(\d{4}|\d{2})""").find(texto) ?: return null
        val dia = m.groupValues[1].toInt()
        val mes = m.groupValues[2].toInt()
        var ano = m.groupValues[3].toInt()
        if (ano < 100) ano += 2000
        if (dia !in 1..31 || mes !in 1..12) return null

        val agora = Calendar.getInstance()
        var hora = agora.get(Calendar.HOUR_OF_DAY)
        var minuto = agora.get(Calendar.MINUTE)
        Regex("""(\d{2}):(\d{2})""").find(texto)?.let {
            val h = it.groupValues[1].toInt()
            val mi = it.groupValues[2].toInt()
            if (h in 0..23 && mi in 0..59) {
                hora = h
                minuto = mi
            }
        }
        return try {
            val cal = Calendar.getInstance().apply {
                isLenient = false
                set(Calendar.YEAR, ano)
                set(Calendar.MONTH, mes - 1)
                set(Calendar.DAY_OF_MONTH, dia)
                set(Calendar.HOUR_OF_DAY, hora)
                set(Calendar.MINUTE, minuto)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            cal.timeInMillis
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    // ---------- entrada principal ----------

    /** Extrai os campos do texto bruto do OCR (o texto é tratado em maiúsculas). */
    fun extrair(textoBruto: String): ComandaExtraida {
        if (textoBruto.isBlank()) return ComandaExtraida()
        val texto = textoBruto.uppercase()
        val linhas = texto.lines().map { it.trim() }.filter { it.isNotEmpty() }
        return ComandaExtraida(
            placa = extrairPlaca(linhas, texto),
            combustivel = extrairCombustivel(texto),
            valor = extrairValor(texto, linhas),
            litros = extrairLitros(texto, linhas),
            km = extrairKm(texto, linhas),
            dataHoraMillis = extrairData(texto)
        )
    }
}
