package dev.vhdltoolkit.editing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VhdlAlignmentTest {

    /** Aligns around the line marked `|`, returning the whole text back. */
    private fun align(marked: String): String {
        val lines = marked.trimIndent().lines()
        val caret = lines.indexOfFirst { it.contains('|') }
        require(caret >= 0) { "mark a line with |" }
        val text = lines.map { it.replace("|", "") }

        val edits = VhdlAlignment.alignAround(text.joinToString("\n"), caret)
        val out = text.toMutableList()
        for (edit in edits) out[edit.line] = edit.text
        return out.joinToString("\n")
    }

    // ------------------------------------------------------- one column

    @Test
    fun portDeclarationsLineUpOnTheirColon() {
        assertEquals(
            """
            entity counter is
                port (
                    clk     : in  std_logic;
                    reset_n : in  std_logic;
                    q       : out std_logic_vector(3 downto 0)
                );
            """.trimIndent(),
            align(
                """
                entity counter is
                    port (
                        |clk : in  std_logic;
                        reset_n : in  std_logic;
                        q : out std_logic_vector(3 downto 0)
                    );
                """,
            ),
        )
    }

    @Test
    fun signalDeclarationsLineUpTheSameWay() {
        assertEquals(
            """
            architecture rtl of counter is
                signal count : unsigned(3 downto 0);
                signal ready : std_logic;
            begin
            """.trimIndent(),
            align(
                """
                architecture rtl of counter is
                    |signal count : unsigned(3 downto 0);
                    signal ready       : std_logic;
                begin
                """,
            ),
        )
    }

    @Test
    fun portMapsLineUpOnTheArrow() {
        assertEquals(
            """
                    clk   => sys_clk,
                    reset => sys_reset,
                    q     => counter_q
            """.trimIndent(),
            align(
                """
                        |clk => sys_clk,
                        reset => sys_reset,
                        q => counter_q
                """,
            ),
        )
    }

    @Test
    fun caseAlternativesLineUpOnTheArrow() {
        val result = align(
            """
            |when "00" => y <= a;
            when others => y <= b;
            """,
        )
        assertEquals(
            """
            when "00"   => y <= a;
            when others => y <= b;
            """.trimIndent(),
            result,
        )
    }

    // ---------------------------------------------------- several columns

    /**
     * The case a list of per-construct operations cannot express: two anchors
     * on one line, both wanting a column.
     */
    @Test
    fun aLineWithTwoAnchorsGetsTwoColumns() {
        assertEquals(
            """
            constant WIDTH : integer := 8;
            constant N     : integer := 16;
            """.trimIndent(),
            align(
                """
                |constant WIDTH : integer := 8;
                constant N : integer := 16;
                """,
            ),
        )
    }

    @Test
    fun trailingCommentsGetAColumnToo() {
        assertEquals(
            """
            signal a   : std_logic;  -- clock
            signal bbb : std_logic;  -- reset
            """.trimIndent(),
            align(
                """
                |signal a : std_logic; -- clock
                signal bbb : std_logic;     -- reset
                """,
            ),
        )
    }

    @Test
    fun assignmentsLineUpOnTheirArrow() {
        assertEquals(
            """
            y        <= a and b;
            long_one <= c or d;
            """.trimIndent(),
            align(
                """
                |y <= a and b;
                long_one <= c or d;
                """,
            ),
        )
    }

    // ------------------------------------------------------ where runs end

    /**
     * A blank line is a deliberate separation. Lining up across it would drag
     * the first pair out to the width of a name the author had set apart.
     */
    @Test
    fun aBlankLineEndsTheRun() {
        assertEquals(
            """
            signal a   : std_logic;
            signal bbb : std_logic;

            signal c                : unsigned(3 downto 0);
            signal dddddddddddddddd : unsigned(3 downto 0);
            """.trimIndent(),
            align(
                """
                |signal a : std_logic;
                signal bbb : std_logic;

                signal c                : unsigned(3 downto 0);
                signal dddddddddddddddd : unsigned(3 downto 0);
                """,
            ),
        )
    }

    /** A comment on its own line is a heading, not a row: it divides nothing. */
    @Test
    fun aCommentOnItsOwnLineDoesNotEndTheRun() {
        assertEquals(
            """
            signal a   : std_logic;
            -- the wide one
            signal bbb : std_logic;
            """.trimIndent(),
            align(
                """
                |signal a : std_logic;
                -- the wide one
                signal bbb : std_logic;
                """,
            ),
        )
    }

    /**
     * A line of a different shape ends the run without having to be
     * recognised as anything — `begin`, `);` and a header all carry no
     * anchor, so they stop it by having nothing to line up.
     */
    @Test
    fun aDifferentShapeEndsTheRun() {
        assertEquals(
            """
            signal a   : std_logic;
            signal bbb : std_logic;
            begin
            y <= a;
            """.trimIndent(),
            align(
                """
                |signal a : std_logic;
                signal bbb : std_logic;
                begin
                y <= a;
                """,
            ),
        )
    }

    /**
     * Indent is the structure a flat token tree has. The `<=` here is a
     * comparison inside the `if`; the one below it is the assignment nested
     * under it. Same token, different meaning, different depth.
     */
    @Test
    fun aDifferentIndentDoesNotJoinARun() {
        val text = "    if max_len <= remaining then\n      len <= max_len;"
        assertTrue(VhdlAlignment.alignAround(text, 1).isEmpty())
        assertTrue(VhdlAlignment.alignRange(text, 0, 1).isEmpty())
    }

    @Test
    fun aDeclarationDoesNotJoinAnAssignment() {
        // `:` and `<=` are different shapes, so the run stops between them.
        val result = align(
            """
            |signal a : std_logic;
            yy <= a;
            """,
        )
        assertEquals("signal a : std_logic;\nyy <= a;", result)
    }

    // ------------------------------------------------------- left alone

    @Test
    fun anAnchorInsideBracketsIsPartOfTheExpression() {
        // The `=>` of an aggregate belongs to the value, not the line.
        assertEquals(
            """
            signal a   : std_logic_vector(3 downto 0) := (others => '0');
            signal bbb : std_logic_vector(3 downto 0) := (others => '1');
            """.trimIndent(),
            align(
                """
                |signal a : std_logic_vector(3 downto 0) := (others => '0');
                signal bbb : std_logic_vector(3 downto 0) := (others => '1');
                """,
            ),
        )
    }

    @Test
    fun anAnchorInsideAStringIsNotAnAnchor() {
        val result = align(
            """
            |report "a : b" severity note;
            report "c : d" severity note;
            """,
        )
        assertEquals("report \"a : b\" severity note;\nreport \"c : d\" severity note;", result)
    }

    @Test
    fun aLineWithNoAnchorYieldsNothing() {
        assertTrue(VhdlAlignment.alignAround("begin\nend architecture rtl;", 0).isEmpty())
    }

    @Test
    fun aRowWithNoNeighbourIsLeftAlone() {
        assertTrue(VhdlAlignment.alignAround("signal a : std_logic;\n\nbegin", 0).isEmpty())
    }

    @Test
    fun alreadyAlignedTextProducesNoEdits() {
        val text = "signal a   : std_logic;\nsignal bbb : std_logic;"
        assertTrue(VhdlAlignment.alignAround(text, 0).isEmpty())
    }

    /**
     * Padding is interior: it goes between a cell and its anchor, never in
     * front of the line. Built without trimIndent, which would strip the
     * very thing being checked.
     */
    @Test
    fun theLeadingIndentIsUntouched() {
        val text = "\t\tclk : in std_logic;\n\t\treset_n : in std_logic;"
        val edits = VhdlAlignment.alignAround(text, 0)
        assertEquals(1, edits.size)
        assertEquals("\t\tclk     : in std_logic;", edits.single().text)
    }

    /**
     * A tab's width depends on the column it lands on, so a column built
     * over one never settles: each pass measures it differently and the
     * text keeps changing. Substituting spaces would settle it, but that
     * converts a tab-aligned file's whitespace wholesale. A line aligned
     * with tabs is not a row at all, and is left exactly as written.
     */
    @Test
    fun aLineWithAnInteriorTabIsLeftAlone() {
        val text = "signal\ta : std_logic;\nsignal bbbbbbbbb : std_logic;"
        assertTrue(VhdlAlignment.alignAround(text, 0, tabSize = 4).isEmpty())
    }

    /** Tabs before the first word are indentation, not alignment. */
    @Test
    fun aTabOnlyInTheIndentIsStillARow() {
        val text = "\t\tclk : in std_logic;\n\t\treset_n : in std_logic;"
        assertEquals(1, VhdlAlignment.alignAround(text, 0).size)
    }

    /**
     * A wrapped expression continues onto a line that opens with its
     * operator. That line is not a row: padding its empty first cell would
     * merge into the indent on the next read, and every pass would push
     * the operator further right, without end.
     */
    @Test
    fun aContinuationLineIsNotARow() {
        val text = """
            sd_a_nxt  (imin(10, C_BITS)-1 downto 0)
                       <= col_addr(imin(10, C_BITS)-1 downto 0);
            sd_a_nxt(10) <= precharge_all;
        """.trimIndent()
        assertTrue(VhdlAlignment.alignAround(text, 1).isEmpty())
        // And from the whole-range path, which is what Reformat Code runs.
        assertTrue(VhdlAlignment.alignRange(text, 0, 2).isEmpty())
    }

    // ------------------------------------------------------------- labels

    /**
     * A colon after a label introduces a statement, not a declaration:
     * nothing on the line is a column, and padding `response:` out to a
     * neighbouring declaration's width was the clearest wrong edit the
     * corpus run found.
     */
    @Test
    fun aLabelColonIsNotAColumn() {
        val text = "response: process(port_rsp)\nsig : std_logic;"
        assertTrue(VhdlAlignment.alignAround(text, 0).isEmpty())
        // Nor does the label line join a declaration run from the other side.
        assertTrue(VhdlAlignment.alignAround(text, 1).isEmpty())
    }

    @Test
    fun loopGenerateAndInstantiationLabelsAreLabelsToo() {
        for (text in listOf(
            "ReadLoop : loop\nWriteLoop : loop",
            "gen : for i in 0 to 3 generate\nsig : std_logic;",
            "u1 : entity work.counter\nu2 : entity work.timer",
        )) {
            assertTrue(text, VhdlAlignment.alignAround(text, 0).isEmpty())
        }
    }

    // --------------------------------------------------------------- tails

    /**
     * What follows the last anchor is the author's, spacing included.
     * These operands were lined up by hand; aligning the `<=` must not
     * flatten them.
     */
    @Test
    fun theTailKeepsTheSpacingItCameWith() {
        assertEquals(
            """
            y        <=        a;
            long_one <=        b;
            """.trimIndent(),
            align(
                """
                |y <=        a;
                long_one <=        b;
                """,
            ),
        )
    }

    @Test
    fun anOutOfRangeLineIsRefused() {
        assertTrue(VhdlAlignment.alignAround("signal a : std_logic;", 99).isEmpty())
        assertTrue(VhdlAlignment.alignAround("signal a : std_logic;", -1).isEmpty())
    }

    // ----------------------------------------------------------- a range

    @Test
    fun aRangeAlignsEveryRunInsideIt() {
        val text = """
            signal a : std_logic;
            signal bbb : std_logic;

            clk => sys_clk,
            reset_n => sys_reset,
        """.trimIndent()

        val edits = VhdlAlignment.alignRange(text, 0, text.lines().lastIndex)
        val out = text.lines().toMutableList()
        for (edit in edits) out[edit.line] = edit.text

        assertEquals(
            """
            signal a   : std_logic;
            signal bbb : std_logic;

            clk     => sys_clk,
            reset_n => sys_reset,
            """.trimIndent(),
            out.joinToString("\n"),
        )
    }

    // ------------------------------------------------- the author's column

    /**
     * Two of three rows already agree on a wider column, so that column is
     * the author's decision: the straggler joins it, rather than all three
     * moving to the computed one.
     */
    @Test
    fun anExistingMajorityColumnIsKept() {
        assertEquals(
            """
            clk     : in std_logic;
            rst     : in std_logic;
            enable  : in std_logic;
            """.trimIndent(),
            align(
                """
                clk     : in std_logic;
                rst     : in std_logic;
                |enable : in std_logic;
                """,
            ),
        )
    }

    /** The author's column is kept only while the content still fits. */
    @Test
    fun anOutgrownColumnIsRecomputed() {
        assertEquals(
            """
            clk           : in std_logic;
            rst           : in std_logic;
            a_longer_name : in std_logic;
            """.trimIndent(),
            align(
                """
                |clk : in std_logic;
                rst : in std_logic;
                a_longer_name : in std_logic;
                """,
            ),
        )
    }

    /**
     * The default comment gap is two spaces, but a file that consistently
     * uses one has decided. Zero edits, not a converted file.
     */
    @Test
    fun anExistingCommentGapIsKept() {
        val text = "signal a   : std_logic; -- clock\nsignal bbb : std_logic; -- reset"
        assertTrue(VhdlAlignment.alignAround(text, 0).isEmpty())
    }

    /**
     * Anchors already standing in shared columns are finished work, even
     * when one row's gap is zero or another's is doubled. Repairing the
     * glued operator would shift the whole run by one for no gain.
     */
    @Test
    fun aConsistentRunIsLeftAloneEvenWhenCramped() {
        val glued = "timer_cmd_start <= '1';\ntimer_tRAS_start<= '1';"
        assertTrue(VhdlAlignment.alignAround(glued, 0).isEmpty())

        val doubled = "constant A  :  in  integer;\nconstant BB :  in  integer;"
        assertTrue(VhdlAlignment.alignAround(doubled, 0).isEmpty())
    }

    // -------------------------------------------------------- tightening

    /** Aligns around the marked line, computing the column. */
    private fun tighten(marked: String): String {
        val lines = marked.trimIndent().lines()
        val caret = lines.indexOfFirst { it.contains('|') }
        val text = lines.map { it.replace("|", "") }
        val edits = VhdlAlignment.alignAround(
            text.joinToString("\n"), caret,
            columns = VhdlAlignment.Columns.COMPUTED,
            rows = VhdlAlignment.Rows.ANY,
        )
        val out = text.toMutableList()
        for (edit in edits) out[edit.line] = edit.text
        return out.joinToString("\n")
    }

    /**
     * Deleting the longest name in a group leaves a column nothing needs
     * any more. Nothing in the text says whether that width was chosen or
     * stranded -- both read as settled -- so asking for the group to be
     * aligned computes the column rather than keeping it.
     */
    @Test
    fun aStrandedColumnIsClosedUp() {
        assertEquals(
            """
            AA : in  std_logic;
            C  : out std_logic
            """.trimIndent(),
            tighten(
                """
                |AA                  : in  std_logic;
                C                   : out std_logic
                """,
            ),
        )
    }

    /**
     * And when the deletion leaves only one port, which is the case that
     * actually turns up: the lone row has nothing to line up with, but it
     * still carries the width of a name that has gone.
     */
    @Test
    fun aLoneRowIsClosedUpToo() {
        assertEquals(
            """
            Port(
                A : in std_logic
            );
            """.trimIndent(),
            tighten(
                """
                Port(
                    |A                   : in std_logic
                );
                """,
            ),
        )
    }

    /** Through a selection as well, which is the same gesture. */
    @Test
    fun aLoneRowInASelectionIsClosedUp() {
        val text = "    A                   : in std_logic"
        val edits = VhdlAlignment.alignRange(
            text, 0, 0, 4,
            VhdlAlignment.Columns.COMPUTED, VhdlAlignment.Rows.ANY,
        )
        assertEquals("    A : in std_logic", edits.single().text)
    }

    /** But keeping still leaves a lone row exactly as written. */
    @Test
    fun aLoneRowSurvivesKeeping() {
        val text = "    A                   : in std_logic"
        assertTrue(VhdlAlignment.alignAround(text, 0).isEmpty())
        assertTrue(VhdlAlignment.alignRange(text, 0, 0).isEmpty())
    }

    /** Whereas reformatting leaves the same group alone. */
    @Test
    fun theSameStrandedColumnSurvivesReformatting() {
        val text = "AA                  : in  std_logic;\nC                   : out std_logic"
        assertTrue(VhdlAlignment.alignRange(text, 0, 1).isEmpty())
    }

    @Test
    fun tighteningAlsoClosesAnExistingMajorityColumn() {
        assertEquals(
            """
            clk    : in std_logic;
            rst    : in std_logic;
            enable : in std_logic;
            """.trimIndent(),
            tighten(
                """
                clk        : in std_logic;
                rst        : in std_logic;
                |enable    : in std_logic;
                """,
            ),
        )
    }

    /** Tightening is still idempotent: the second pass has nothing to do. */
    @Test
    fun tighteningTwiceChangesNothingTheSecondTime() {
        val once = tighten(
            """
            |AA                  : in  std_logic;
            C                   : out std_logic
            """,
        )
        assertTrue(
            VhdlAlignment.alignAround(
                once, 0,
                columns = VhdlAlignment.Columns.COMPUTED,
                rows = VhdlAlignment.Rows.ANY,
            ).isEmpty(),
        )
    }

    /** And it respects the rules that make a line unalignable at all. */
    @Test
    fun tighteningStillSkipsTabsLabelsAndContinuations() {
        val tabbed = "signal\ta : std_logic;\nsignal bbbbbbbbb : std_logic;"
        val labelled = "ReadLoop : loop\nWriteLoop : loop"
        for (text in listOf(tabbed, labelled)) {
            assertTrue(
                text,
                VhdlAlignment.alignAround(
                    text, 0,
                    columns = VhdlAlignment.Columns.COMPUTED,
                    rows = VhdlAlignment.Rows.ANY,
                ).isEmpty(),
            )
        }
    }

    // ------------------------------------------------------- port modes

    /**
     * With the modes ragged the types behind them never line up, which is
     * most of what makes a port clause look unfinished.
     */
    @Test
    fun portModesGetAColumnOfTheirOwn() {
        assertEquals(
            """
            port (
                clk   : in    std_logic;
                q     : out   std_logic_vector(3 downto 0);
                bidir : inout std_logic
            );
            """.trimIndent(),
            align(
                """
                port (
                    |clk : in std_logic;
                    q : out std_logic_vector(3 downto 0);
                    bidir : inout std_logic
                );
                """,
            ),
        )
    }

    @Test
    fun bufferAndLinkageAreModesToo() {
        val result = align(
            """
            |a : buffer  std_logic;
            b : linkage std_logic;
            c : in      std_logic;
            """,
        )
        assertEquals(
            """
            a : buffer  std_logic;
            b : linkage std_logic;
            c : in      std_logic;
            """.trimIndent(),
            result,
        )
    }

    /**
     * A mode is a column, so a line without one has a different shape. The
     * run stops rather than inventing a column that is not there.
     */
    @Test
    fun aDeclarationWithNoModeDoesNotJoinPorts() {
        val result = align(
            """
            |signal aa : std_logic;
            clk : in std_logic;
            """,
        )
        assertEquals("signal aa : std_logic;\nclk : in std_logic;", result)
    }

    /** `in` names a mode only after a colon; elsewhere it is ordinary text. */
    @Test
    fun theWordInsideARangeIsNotAMode() {
        val result = align(
            """
            |x    <= a;
            yyyy <= b;
            """,
        )
        assertEquals("x    <= a;\nyyyy <= b;", result)
    }
}
