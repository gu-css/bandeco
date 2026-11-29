package br.unicamp.bandeco.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class HashSenhaTest {

    @Test
    fun `formatRa aplica zero padding ate 6 digitos apenas para numericos curtos`() {
        assertEquals("084920", formatRa("84920"))
        assertEquals("000123", formatRa("123"))
        assertEquals("123456", formatRa("123456"))
        assertEquals("1234567", formatRa("1234567"))
        assertEquals("RA12345", formatRa("RA12345"))
        assertEquals("198487", formatRa(" 198487 "))
        assertEquals("012345", formatRa("12 345"))
    }

    @Test
    fun `hashSenha gera Base64 de SHA-512 sem quebra de linha`() {
        val hash = hashSenha("teste123")
        assertEquals(
            "U19W5kR+oPzz7xv1OXBm0Dfp67f9FBBo6N6aI+zo6256z0bQ5rvxft8uvmyAQFmRvlM2YTjoNcMVMBnxZDQGGQ==",
            hash,
        )
        assertEquals(88, hash.length)
        assertFalse('\n' in hash || '\r' in hash)
    }
}
