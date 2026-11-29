package br.unicamp.bandeco.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionCompareTest {

    @Test
    fun `v1_1_0 is newer than 1_0_0`() {
        assertTrue(VersionCompare.isNewer("v1.1.0", "1.0.0"))
        assertTrue(VersionCompare.compare("v1.1.0", "1.0.0") > 0)
    }

    @Test
    fun `equal versions with or without v prefix compare as zero`() {
        assertEquals(0, VersionCompare.compare("v1.0.0", "1.0.0"))
        assertFalse(VersionCompare.isNewer("v1.0.0", "1.0.0"))
    }

    @Test
    fun `numeric segments compare numerically rather than lexicographically`() {
        assertTrue(VersionCompare.isNewer("v1.10.0", "1.2.0"))
        assertTrue(VersionCompare.isNewer("v2.0.0", "1.99.99"))
        assertFalse(VersionCompare.isNewer("1.0.1", "v1.0.2"))
    }

    @Test
    fun `stable release is newer than same-number prerelease`() {
        assertTrue(VersionCompare.isNewer("v1.1.0", "1.1.0-rc1"))
        assertFalse(VersionCompare.isNewer("1.1.0-beta", "v1.1.0"))
    }

    @Test
    fun `different segment lengths pad missing trailing parts with zero`() {
        assertEquals(0, VersionCompare.compare("1.2", "1.2.0"))
        assertTrue(VersionCompare.isNewer("1.2.1", "1.2"))
    }
}
