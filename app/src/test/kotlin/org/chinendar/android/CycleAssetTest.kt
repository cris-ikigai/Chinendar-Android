package org.chinendar.android

import java.io.File
import java.security.MessageDigest
import java.util.Base64
import org.junit.Assert.*
import org.junit.Test

class CycleAssetTest {
    @Test fun packagedScriptMatchesContentPolicy() {
        val html = File("src/main/assets/ciclo60.html").readText().replace("\r\n","\n")
        val script = html.substringAfter("<script>").substringBefore("</script>")
        val hash = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(script.toByteArray()))
        assertTrue(html.contains("default-src 'none'; script-src 'sha256-$hash';"))
        assertFalse(html.contains(" onclick="))
        assertFalse(html.contains(" onchange="))
    }
}
