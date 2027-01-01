package net.matasar.keyboard.clipboard
import org.junit.Test
import org.junit.Assert.*
class ClipboardPolicyTest {
    @Test fun boundedDeduplicatedAndExpires() {
        val now = 100000000L
        var items = emptyList<ClipEntry>()
        repeat(40) { items = ClipboardPolicy.capture(items, "text $it", now + it) }
        assertEquals(30, items.size)
        items = ClipboardPolicy.capture(items, "text 35", now + 50)
        assertEquals("text 35", items.first().text)
        assertEquals(1, items.count { it.text == "text 35" })
        assertTrue(ClipboardPolicy.current(items, now + 50 + ClipboardPolicy.TTL).isEmpty())
        assertEquals(items, ClipboardPolicy.capture(items, "x".repeat(4001), now + 51))
    }
}
