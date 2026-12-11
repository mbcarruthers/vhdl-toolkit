package dev.vhdltoolkit.editing

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Both `when` styles must be reachable. The plugin has a default but no
 * opinion: the language permits either, so this is the author's choice.
 */
class VhdlWhenIndentTest {

    private val case = """
        architecture a of b is
        begin
            process (sel)
            begin
                case sel is
        """.trimIndent() + "\n"

    private fun indentOfWhen(indented: Boolean): Int =
        VhdlBlockStructure.indentFor(
            text = case,
            offset = case.length,
            indentSize = 4,
            lineStartsWith = "when",
            indentWhenInCase = indented,
        )

    @Test
    fun indentedIsTheDefaultStyle() {
        // `case` sits at column 8, so its alternatives sit at 12.
        assertEquals(12, indentOfWhen(indented = true))
    }

    @Test
    fun levelWithTheCaseIsAvailable() {
        assertEquals(8, indentOfWhen(indented = false))
    }

    @Test
    fun theDefaultArgumentKeepsTheOlderBehaviour() {
        assertEquals(
            indentOfWhen(indented = true),
            VhdlBlockStructure.indentFor(case, case.length, 4, "when"),
        )
    }

    /**
     * VHDL spends `when` four ways and only one opens an alternative. The
     * other three sit inside a statement already under way, and treating
     * one of them as an alternative opened a frame nothing ever closed —
     * so every line after it drifted further right.
     *
     * The one that opens an alternative is the one standing at the head of
     * its line; the others always have something in front of them.
     */
    @Test
    fun onlyAnAlternativeOpensAnAlternative() {
        val head = "architecture a of b is\nbegin\n"
        fun indent(body: String, startsWith: String? = null): Int {
            val text = head + body
            return VhdlBlockStructure.indentFor(text, text.length, 4, startsWith)
        }

        // A conditional assignment, inside a case, carrying `when`.
        assertEquals(8, indent("    case s is\n        y <= '1' when '1';\n"))
        // The same outside one, and a selected assignment.
        assertEquals(4, indent("    y <= a when b else c;\n"))
        assertEquals(4, indent("    with s select y <= a when \"00\",\n"))

        // `exit when` and `next when` must leave the alternative they are
        // written inside standing.
        for (word in listOf("exit", "next")) {
            assertEquals(
                word,
                12,
                indent("    case s is\n        when \"00\" =>\n            $word when done;\n"),
            )
        }

        // And a real alternative still opens, and still closes.
        assertEquals(12, indent("    case s is\n        when \"00\" =>\n"))
        assertEquals(8, indent("    case s is\n        when \"00\" =>\n            y <= a;\n", "when"))
        assertEquals(4, indent("    case s is\n        when \"00\" =>\n            y <= a;\n", "end"))
    }

    /**
     * Pressing Enter has to choose a column before anyone knows what word is
     * coming, and inside a case the answer depends on how the alternative
     * was written. An empty one is always followed by a statement; a
     * finished one is followed by another `when` or the `end` in 65% to 100%
     * of four open-source projects. Guessing a statement for both made the
     * line visibly jump left as soon as `when` was typed.
     */
    @Test
    fun enterAfterAFinishedAlternativeExpectsAnother() {
        val head = "architecture a of b is\nbegin\n    process (x)\n    begin\n        case c is\n"
        fun onEnter(body: String) =
            VhdlBlockStructure.indentFor(head + body, (head + body).length, 4, null)

        // Finished: the next line is most likely another alternative.
        assertEquals(12, onEnter("            when '0' => y <= a;\n"))
        // Missing its arrow is wrong VHDL, but the line should not jump
        // about while it is being repaired.
        assertEquals(12, onEnter("            when '0' y <= a;\n"))
        // Empty: a statement comes next, in every file measured.
        assertEquals(16, onEnter("            when '0' =>\n"))
        assertEquals(16, onEnter("            when '0' => -- a note\n"))
        // A semicolon that is only a choice decides nothing.
        assertEquals(16, onEnter("            when ';' =>\n"))
        assertEquals(16, onEnter("            when \"a;b\" =>\n"))
    }

    /**
     * Whichever style is chosen, what sits inside an alternative is measured
     * from the `when` as written, so a file formatted either way stays
     * self-consistent.
     */
    @Test
    fun statementsFollowTheWhenAsWritten() {
        for (column in listOf(8, 12)) {
            val text = case + " ".repeat(column) + "when '0' =>\n"
            assertEquals(
                column + 4,
                VhdlBlockStructure.indentFor(text, text.length, 4, null),
            )
        }
    }
}
