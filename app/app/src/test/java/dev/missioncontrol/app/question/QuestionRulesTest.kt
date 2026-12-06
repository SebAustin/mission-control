package dev.missioncontrol.app.question

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionRulesTest {

    @Test
    fun `empty input cannot be asked`() {
        assertFalse(QuestionRules.canAsk(""))
    }

    @Test
    fun `whitespace-only input cannot be asked`() {
        assertFalse(QuestionRules.canAsk("   \n\t "))
    }

    @Test
    fun `a normal question can be asked`() {
        assertTrue(QuestionRules.canAsk("How do reusable rockets land?"))
    }

    @Test
    fun `a question at the length limit can be asked`() {
        assertTrue(QuestionRules.canAsk("a".repeat(QuestionRules.MAX_LENGTH)))
    }

    @Test
    fun `a question over the length limit cannot be asked`() {
        assertFalse(QuestionRules.canAsk("a".repeat(QuestionRules.MAX_LENGTH + 1)))
    }

    @Test
    fun `length is measured after trimming surrounding whitespace`() {
        val padded = "  " + "a".repeat(QuestionRules.MAX_LENGTH) + "  "
        assertTrue(QuestionRules.canAsk(padded))
    }

    @Test
    fun `normalize trims surrounding whitespace`() {
        assertEquals("What is a Lagrange point?", QuestionRules.normalize("  What is a Lagrange point?\n"))
    }
}
