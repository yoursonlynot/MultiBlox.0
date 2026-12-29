package app.multiblox
import org.junit.Assert.*
import org.junit.Test

class ModelTest {
    private val a = Instance("1", "Zed", device = "D1", username = "zed1", lastUsed = 2)
    private val b = Instance("2", "Amy", group = "alt", favorite = true, lastUsed = 1)

    @Test fun usernames() {
        assertTrue(validUsername("Good_Name1"))
        listOf("ab", "_abc", "abc_", "a_b_c", "has space").forEach { assertFalse(validUsername(it)) }
    }
    @Test fun duplicates() {
        assertNotNull(problem(Instance("3", "New", device = "d1"), listOf(a)))
        assertNotNull(problem(Instance("3", "New", username = "ZED1"), listOf(a)))
        assertNull(problem(a, listOf(a, b)))
    }
    @Test fun ordering() {
        assertEquals("Amy", visible(listOf(a, b), "", null, true).first().name)
        assertEquals(1, visible(listOf(a, b), "d1", null, false).size)
    }
}
