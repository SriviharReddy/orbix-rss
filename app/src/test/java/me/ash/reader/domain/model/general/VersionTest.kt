package me.ash.reader.domain.model.general

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {

    @Test
    fun parsesPlainAndPrefixedVersions() {
        assertEquals("0.16.2", "0.16.2".toVersion().toString())
        assertEquals("0.16.3", "v0.16.3".toVersion().toString())
        assertEquals("1.2.3", "V1.2.3".toVersion().toString())
        assertEquals("1.0.0", " v1.0.0 ".toVersion().toString())
    }

    @Test
    fun comparesPrefixedTagAgainstInstalledVersion() {
        val current = "0.16.2".toVersion()
        val skip = "0.0.0".toVersion()

        assertTrue("v0.16.3".toVersion().whetherNeedUpdate(current, skip))
        assertTrue("v1.0.0".toVersion().whetherNeedUpdate(current, skip))
        assertFalse("v0.16.2".toVersion().whetherNeedUpdate(current, skip))
        assertFalse("v0.16.3".toVersion().whetherNeedUpdate(current, "0.16.3".toVersion()))
    }
}
