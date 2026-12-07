package com.velaelina.cards

import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class M05HandoverTest {
    private val handover = File("../design/VELA_M05_Integration.zip")

    @Test
    fun approvedLayoutMatchesTheOwnerReferenceAndTheNestedHandover() {
        ZipFile(handover).use { archive ->
            val approvedLayout = archive.read("approved/Vela_M05_Diseno.png")
            val approvedHash = "de52af4a05fd755da3fbafafe54bd9d0078356fdd13c57083c2951da2a3d2e8b"
            val actualHash = MessageDigest.getInstance("SHA-256").digest(approvedLayout)
                .joinToString("") { "%02x".format(it) }
            assertEquals(approvedHash, actualHash)

            val nestedHandover = archive.read("history/Vela_M05_Codex_Handover.zip")
            ZipInputStream(nestedHandover.inputStream()).use { nested ->
                val layout = generateSequence { nested.nextEntry }
                    .first { it.name == "Vela_M05_Diseno.png" }
                assertEquals(false, layout.isDirectory)
                assertArrayEquals(approvedLayout, nested.readBytes())
            }
        }
    }

    @Test
    fun transitionTableAgreesWithTheIndependentTechnicalTestSheet() {
        val expected = listOf(
            listOf("01", "Largo", "Través", "Cazar — подобрать", "—"),
            listOf("02", "Través", "Ceñida", "Cazar — подобрать", "—"),
            listOf("03", "Ceñida", "Través", "Lascar — отпустить", "—"),
            listOf("04", "Través", "Largo", "Lascar — отпустить", "—"),
            listOf("05", "Largo", "Ceñida", "Cazar — подобрать", "Да"),
            listOf("06", "Ceñida", "Largo", "Lascar — отпустить", "Да")
        )
        val section = ZipFile(handover).use { archive ->
            archive.read("VELA_M05_SPECIFICATION.md").decodeToString()
                .substringAfter("## 3. Состав и порядок заданий", missingDelimiterValue = "")
                .substringBefore("## 4.")
        }
        val actual = section.lineSequence()
            .filter { it.startsWith("| 0") }
            .map { row ->
                val fields = row.trim('|').split('|').map(String::trim)
                listOf(fields[0], fields[1], fields[2], fields[4], fields[5])
            }
            .toList()
        assertEquals(expected, actual)
    }

    private fun ZipFile.read(path: String): ByteArray =
        getInputStream(requireNotNull(getEntry(path)) { "Missing M05 handover entry: $path" })
            .use { it.readBytes() }
}
