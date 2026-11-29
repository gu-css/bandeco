package br.unicamp.bandeco.core.util

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LotacaoFilaTest {

    @Test
    fun `nivelLotacao e siglaLotacao classificam todas as faixas`() {
        assertEquals("—", nivelLotacao(null))
        assertEquals("—", siglaLotacao(null))

        assertEquals("Vazio", nivelLotacao(0))
        assertEquals("Vazio", siglaLotacao(0))

        assertEquals("Tranquilo", nivelLotacao(8))
        assertEquals("Tranq.", siglaLotacao(1))

        assertEquals("Moderado", nivelLotacao(18))
        assertEquals("Mod.", siglaLotacao(9))

        assertEquals("Cheio", nivelLotacao(35))
        assertEquals("Cheio", siglaLotacao(19))

        assertEquals("Lotado", nivelLotacao(36))
        assertEquals("Lotado", siglaLotacao(50))
    }

    @Test
    fun `imagemCongelada detecta frame com mais de 15 minutos`() {
        val agora = LocalDateTime.of(2026, 10, 8, 12, 30, 0)

        assertFalse(imagemCongelada("2026:10:08 12:15:00", agora))
        assertNull(avisoImagemParada("2026:10:08 12:15:00", agora))

        assertTrue(imagemCongelada("2026:10:08 12:14:59", agora))
        assertEquals("Imagem parada às 12:14", avisoImagemParada("2026:10:08 12:14:59", agora))

        assertFalse(imagemCongelada(null, agora))
        assertFalse(imagemCongelada("invalido", agora))
    }
}
