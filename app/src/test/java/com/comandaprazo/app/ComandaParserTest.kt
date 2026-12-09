package com.comandaprazo.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

/**
 * Testes do extrator de campos da comanda (OCR) com textos de exemplo
 * no estilo das comandas impressas/preenchidas do posto.
 */
class ComandaParserTest {

    private fun camposData(millis: Long): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return Triple(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )
    }

    /** Exemplo 1 — comanda completa com rótulos, placa Mercosul/variante DRT349R. */
    @Test
    fun comandaCompletaMercosul() {
        val texto = """
            POSTO AVENIDA
            COMANDA DE ABASTECIMENTO
            CLIENTE: CEARA
            PLACA: DRT349R
            VEICULO: VOLVO FH540
            COMBUSTIVEL: DIESEL S10
            VALOR: R$ 350,00
            LITROS: 58,2
            KM: 452.300
            DATA: 09/12/2026
        """.trimIndent()

        val r = ComandaParser.extrair(texto)
        assertEquals("DRT349R", r.placa)
        assertEquals("Diesel S10", r.combustivel)
        assertEquals(350.0, r.valor!!, 0.001)
        assertEquals(58.2, r.litros!!, 0.001)
        assertEquals(452300.0, r.km!!, 0.001)
        assertEquals(Triple(9, 12, 2026), camposData(r.dataHoraMillis!!))
    }

    /** Exemplo 2 — placa antiga com hífen, Diesel S500, total com milhar, data curta. */
    @Test
    fun comandaPlacaAntiga() {
        val texto = """
            COMANDA
            CLIENTE: ZE DO LEITE
            PLACA: KJF-4821
            VEICULO: SCANIA R450
            COMBUSTIVEL: DIESEL S500
            TOTAL: R$ 1.250,00
            QUANTIDADE: 200,5 LITROS
            KM: 781450
            DATA: 02/01/26
        """.trimIndent()

        val r = ComandaParser.extrair(texto)
        assertEquals("KJF4821", r.placa)
        assertEquals("Diesel S500/comum", r.combustivel)
        assertEquals(1250.0, r.valor!!, 0.001)
        assertEquals(200.5, r.litros!!, 0.001)
        assertEquals(781450.0, r.km!!, 0.001)
        assertEquals(Triple(2, 1, 2026), camposData(r.dataHoraMillis!!))
    }

    /** Exemplo 3 — Mercosul clássica (BRA2E19), gasolina aditivada, litros como "45,10 L", data com hora. */
    @Test
    fun comandaAditivadaLitrosComL() {
        val texto = """
            POSTO CENTRAL
            COMANDA Nº 1234
            CLIENTE: MARIA
            PLACA BRA2E19
            GASOLINA ADITIVADA
            VALOR R$ 200,00
            45,10 L
            KM 123.987
            DATA 15/11/2026 08:30
        """.trimIndent()

        val r = ComandaParser.extrair(texto)
        assertEquals("BRA2E19", r.placa)
        assertEquals("Gasolina aditivada", r.combustivel)
        assertEquals(200.0, r.valor!!, 0.001)
        assertEquals(45.10, r.litros!!, 0.001)
        assertEquals(123987.0, r.km!!, 0.001)
        assertEquals(Triple(15, 11, 2026), camposData(r.dataHoraMillis!!))
        val cal = Calendar.getInstance().apply { timeInMillis = r.dataHoraMillis!! }
        assertEquals(8, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, cal.get(Calendar.MINUTE))
    }

    /** Exemplo 4 — etanol, sem valor e sem km: o extrator NÃO chuta (fica null). */
    @Test
    fun comandaIncompletaNaoChuta() {
        val texto = """
            COMANDA
            ETANOL
            PLACA: XYZ-9876
            LITROS: 30,0
        """.trimIndent()

        val r = ComandaParser.extrair(texto)
        assertEquals("XYZ9876", r.placa)
        assertEquals("Etanol", r.combustivel)
        assertEquals(30.0, r.litros!!, 0.001)
        assertNull(r.valor)
        assertNull(r.km)
        assertNull(r.dataHoraMillis)
    }

    /** Exemplo 5 — texto vazio/ilegível: tudo null, sem exceção. */
    @Test
    fun textoVazio() {
        val r = ComandaParser.extrair("   \n  ")
        assertEquals(ComandaExtraida(), r)
    }
}
