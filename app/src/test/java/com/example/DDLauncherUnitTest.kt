package com.example

import com.example.core.common.FormatUtils
import com.example.integration.documents.IsoInspector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DDLauncherUnitTest {

    @Test
    fun parseSystemCnf_detectsNtscUSerialAndRegion() {
        val sample = """
            BOOT2 = cdrom0:\SCUS_971.77;1
            VER = 1.00
            VMODE = NTSC
        """.trimIndent()
        val (serial, region) = IsoInspector.parseSystemCnf(sample)
        assertEquals("SCUS-97177", serial)
        assertEquals("NTSC-U", region)
    }

    @Test
    fun parseSystemCnf_detectsPalSerialAndRegion() {
        val sample = "BOOT2=cdrom0:\\SLES_522.02;1\nVMODE=PAL"
        val (serial, region) = IsoInspector.parseSystemCnf(sample)
        assertEquals("SLES-52202", serial)
        assertEquals("PAL", region)
    }

    @Test
    fun parseSystemCnf_returnsNullWhenUnrecognized() {
        val (serial, region) = IsoInspector.parseSystemCnf("NOT_A_VALID_SYSTEM_CNF")
        assertNull(serial)
        assertNull(region)
    }

    @Test
    fun formatBytes_scalesUnitsProperly() {
        assertEquals("0 B", FormatUtils.formatBytes(0L))
        assertEquals("1.0 KB", FormatUtils.formatBytes(1024L))
        assertEquals("2.50 MB", FormatUtils.formatBytes((2.5 * 1024 * 1024).toLong()))
        assertEquals("1.50 GB", FormatUtils.formatBytes((1.5 * 1024 * 1024 * 1024).toLong()))
    }
}
