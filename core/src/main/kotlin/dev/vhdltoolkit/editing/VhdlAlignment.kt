package dev.vhdltoolkit.editing

import dev.vhdltoolkit.lexer.VhdlTokenizer

/**
 * Lines up declarations, associations and assignments into columns.
 *
 * The obvious reading of the problem is a list of constructs — align port
 * declarations, align signal declarations, align record fields — but those
 * are the same operation wearing different hats. All of them put a `:` in a
 * column. What actually differs between them is nothing, and writing them
 * separately would be several chances for them to disagree.
 *
 * What does differ is the token a column is built around, and there are only
 * five: `:`, `:=`, `<=`, `=>` and a trailing comment. So a line is read as a
 * row of cells split at those tokens, and cells at the same index across
 * neighbouring rows share a column. One pass lines up every construct, and
 * lines that happen to carry two anchors get both columns rather than one:
 *
 * ```vhdl
 * constant WIDTH : integer := 8;   -- data path
 * constant N     : integer := 16;  -- counters
 * ```
 *
 * Rows join a run only when their anchors match in kind and number, so a
 * signal assignment never drags a declaration out of shape, and a line
 * carrying no anchor at all — `begin`, `);`, a header — ends the run without
 * needing to be recognised as anything in particular.
 *
 * What a caller asks for is two separate questions, and they are kept
 * apart on purpose. [Columns] is where a column's position comes from:
 * computed from the content, or taken from one the rows already share.
 * [Rows] is which rows may be rewritten at all: any of them, or only those
 * in a run that disagrees with itself.
 *
 * They were one setting once, which hid the useful combination: compute
 * the column, but still leave settled code alone. Reformatting a file
 * wants exactly that — it is pressed reflexively, often on code somebody
 * else wrote — while pointing at one group and pressing a key is a direct
 * request about that group and may change it whatever state it is in.
 *
 * The distinction is needed because no property of the text separates a
 * wide column the author chose from one left stranded by deleting the
 * longest name in the group. Both read as settled. Only what was asked
 * for tells them apart.
 *
 * [Style] holds the spacing a column is built with. Its defaults are what
 * this has always used; they are values rather than constants so that a
 * project's own spacing can be put in their place.
 */
object VhdlAlignment {

    /** Where a column's position comes from. */
    enum class Columns {
        /** The narrowest column the content fits in. */
        COMPUTED,

        /**
         * A column the run's rows already share, while the content still
         * fits under it; otherwise computed. What the author wrote is
         * evidence, so a group spaced wide on purpose stays that way.
         */
        EXISTING,
    }

    /** Which rows may be rewritten. */
    enum class Rows {
        /**
         * Only rows in a run that disagrees with itself. A run already in
         * shared columns is left exactly as written, and so is a row with
         * no neighbour -- padding that would add trailing space and
         * nothing else.
         */
        DISAGREEING,

        /**
         * Any row, settled runs and lone rows included. What pointing at a
         * group and pressing a key asks for: a column left behind by
         * deleting the longest name in the group is closed up.
         */
        ANY,
    }

    /**
     * The spacing a column is built with. The defaults are the numbers
     * this has always used: a trailing comment set two spaces off, which
     * is where formatters seem to settle, and one space before an
     * operator.
     */
    data class Style(
        val commentGap: Int = 2,
        val operatorGap: Int = 1,
        /**
         * Whether a trailing comment gets a column of its own. Switched off,
         * each comment stays exactly where its author left it, and only the
         * code in front of it is lined up. Real projects split on this: it
         * is a bigger difference between house styles than any gap width.
         */
        val alignComments: Boolean = true,
    )

    /**
     * A column's worth of a line: the text, trimmed, and the token that ends
     * it. The spacing between them is this object's to decide — though what
     * the author wrote is the first candidate, which is why the offsets are
     * kept.
     *
     * [anchor] is null for a column that is padded but separated by nothing —
     * a port's mode, which wants a column of its own without a symbol between
     * it and the type that follows.
     *
     * [contentStart] and [anchorStart] are offsets into the raw line, for
     * measuring the slot the author actually used.
     */
    data class Cell(
        val content: String,
        val anchor: String?,
        val contentStart: Int,
        val anchorStart: Int,
    )

    /**
     * One line, read as cells. [tail] is whatever follows the last anchor and
     * is left exactly as written.
     */
    data class Row(
        val line: Int,
        val indent: String,
        val cells: List<Cell>,
        val tail: String,
        /** The line exactly as written, for deciding whether anything moved. */
        val raw: String,
    ) {
        /** Two rows belong to the same run when their shapes match. */
        val shape: List<String> get() = cells.map { it.anchor ?: BARE_COLUMN }
    }

    /** A line to replace, and what to replace it with. */
    data class Edit(val line: Int, val text: String)

    /** `--` is not an operator, so it is recognised by the tokenizer's kind. */
    const val COMMENT_ANCHOR = "--"

    private val OPERATOR_ANCHORS = setOf(":", ":=", "<=", "=>")

    /**
     * Port modes. A mode is not a separator, but it reads as a column: with
     * `in`, `out` and `inout` ragged, the types behind them never line up,
     * which is most of what makes a port clause look unfinished. `buffer`
     * and `linkage` are here for the same reason — a port using one would
     * otherwise be the single line that refuses to join its neighbours.
     */
    private val MODES = setOf("in", "out", "inout", "buffer", "linkage")

    /**
     * What can follow a label's colon. `response: process(...)`,
     * `gen : for i in 0 to 3 generate` and `u1 : entity work.counter` all
     * carry a `:` that separates a label from a statement, and neither side
     * of it is a declaration with a column to belong to.
     */
    private val STATEMENT_KEYWORDS = setOf(
        "process", "block", "if", "for", "while", "case", "loop", "generate",
        "assert", "postponed", "entity", "component", "configuration",
    )

    /** Stands in for a padded column with no separator, when comparing shapes. */
    private const val BARE_COLUMN = "\u0000mode"

    // ------------------------------------------------------------- aligning

    /**
     * Aligns the run of lines containing [line], returning only the lines
     * whose text actually changes.
     *
     * Returns nothing when the line carries no anchor, or when it stands
     * alone — a single row has no neighbour to line up with, and padding it
     * would only add trailing space.
     */
    fun alignAround(
        text: CharSequence,
        line: Int,
        tabSize: Int = 4,
        columns: Columns = Columns.EXISTING,
        rows: Rows = Rows.DISAGREEING,
        style: Style = Style(),
    ): List<Edit> {
        val lines = text.lines()
        if (line !in lines.indices) return emptyList()

        val anchor = rowOf(lines, line, style) ?: return emptyList()
        val run = runAround(lines, anchor, style)

        // A lone row has nothing to line up with, so padding it would add
        // trailing space and nothing else. It can still carry width it no
        // longer needs, though -- deleting every other port in a clause
        // leaves exactly that -- so a caller reaching every row closes it
        // up rather than passing over it.
        if (run.size < 2 && rows == Rows.DISAGREEING) return emptyList()

        return align(run, tabSize, columns, rows, style)
    }

    /**
     * Aligns every run between [from] and [to] inclusive, which is what a
     * selection asks for.
     */
    fun alignRange(
        text: CharSequence,
        from: Int,
        to: Int,
        tabSize: Int = 4,
        columns: Columns = Columns.EXISTING,
        rows: Rows = Rows.DISAGREEING,
        style: Style = Style(),
    ): List<Edit> {
        val lines = text.lines()
        val edits = ArrayList<Edit>()
        var at = from.coerceAtLeast(0)
        val last = to.coerceAtMost(lines.lastIndex)

        while (at <= last) {
            val row = rowOf(lines, at, style)
            if (row == null) {
                at++
                continue
            }
            // The run may reach outside the selection; only its rows inside
            // are rewritten, but the whole of it decides where to resume so
            // the walk cannot stall on a row it has already handled.
            val run = runAround(lines, row, style)
            val selected = run.filter { it.line in from..last }
            // As above: a lone row is passed over by a caller changing
            // only what disagrees, and closed up by one reaching every row.
            val enough = if (rows == Rows.DISAGREEING) 2 else 1
            if (selected.size >= enough) {
                edits += align(selected, tabSize, columns, rows, style)
            }
            at = maxOf(run.last().line, at) + 1
        }
        return edits
    }

    private fun align(
        run: List<Row>,
        tabSize: Int,
        columns: Columns,
        rows: Rows,
        style: Style,
    ): List<Edit> {
        // A run whose anchors already stand in shared columns is settled
        // work, whatever its gaps look like -- a glued `x<=` or a
        // double-spaced `:  in` included. A caller changing only what
        // disagrees leaves it by rule, not because the arithmetic below
        // happens to reproduce it. Note this is independent of where a
        // column would come from: a caller may well want this one's own
        // style and still not want settled code touched.
        if (rows == Rows.DISAGREEING && isSettled(run, tabSize)) return emptyList()

        val observed = run.map { observedSlots(it, tabSize) }

        val slots = IntArray(run.first().cells.size) { column ->
            val required = run.maxOf { displayWidth(it.cells[column].content, tabSize) }
            val gap = if (run.first().cells[column].anchor == COMMENT_ANCHOR) {
                style.commentGap
            } else {
                style.operatorGap
            }

            // A strict majority of rows already putting this anchor in one
            // column is a convention; two rows that disagree have none. The
            // majority column is kept only while the content fits under it,
            // so a name that has outgrown the old column still widens it.
            val majority = if (columns == Columns.EXISTING) {
                observed.map { it[column] }
                    .groupingBy { it }.eachCount()
                    .filter { it.value * 2 > run.size }
                    .keys.firstOrNull()
            } else {
                null
            }

            if (majority != null && majority >= required + 1) majority else required + gap
        }

        return run.mapNotNull { row ->
            val rendered = render(row, slots, tabSize)
            if (rendered == row.raw) null else Edit(row.line, rendered)
        }
    }

    /** True when every anchor already stands in one column across the run. */
    private fun isSettled(run: List<Row>, tabSize: Int): Boolean {
        val columns = run.map { row ->
            row.cells.map { columnOf(row.raw, it.anchorStart, tabSize) }
        }
        return (0 until run.first().cells.size).all { cell ->
            columns.map { it[cell] }.distinct().size == 1
        }
    }

    /**
     * The slot each cell occupies as written: from the start of its content
     * to the start of its anchor, in display columns. That is the content
     * plus whatever gap the author left — exactly the decision being read.
     */
    private fun observedSlots(row: Row, tabSize: Int): IntArray =
        IntArray(row.cells.size) { i ->
            val cell = row.cells[i]
            columnOf(row.raw, cell.anchorStart, tabSize) -
                columnOf(row.raw, cell.contentStart, tabSize)
        }

    /**
     * A slot is the content plus the gap behind it, so padding to the slot
     * places the anchor — no separate separator. A mode cell's slot carries
     * it to the start of its type the same way.
     */
    private fun render(row: Row, slots: IntArray, tabSize: Int): String = buildString {
        append(row.indent)
        row.cells.forEachIndexed { index, cell ->
            append(cell.content)
            repeat((slots[index] - displayWidth(cell.content, tabSize)).coerceAtLeast(
                if (cell.content.isEmpty()) 0 else 1,
            )) { append(' ') }

            if (cell.anchor == null) return@forEachIndexed

            append(cell.anchor)
            if (index < row.cells.lastIndex) {
                append(' ')
            } else if (row.tail.isNotEmpty() && !row.tail.first().isWhitespace()) {
                // The tail brings its own gap when the author wrote one;
                // this is the floor for when they did not.
                append(' ')
            }
        }
        append(row.tail)
    }.trimEnd()

    // -------------------------------------------------------------- reading

    /** The run of rows sharing [seed]'s shape, with [seed] inside it. */
    private fun runAround(lines: List<String>, seed: Row, style: Style): List<Row> {
        val run = ArrayDeque<Row>()
        run.add(seed)

        for (direction in listOf(-1, 1)) {
            var at = seed.line + direction
            while (at in lines.indices) {
                // A blank line is a deliberate separation: lining up across
                // it would force a group's widest name onto lines the author
                // had set apart.
                if (lines[at].isBlank()) break

                // A comment on its own line is a heading, not a row. It
                // neither joins the run nor ends it, so a commented block
                // still lines up as one.
                if (isCommentOnly(lines[at])) {
                    at += direction
                    continue
                }

                val row = rowOf(lines, at, style) ?: break
                if (row.shape != seed.shape) break

                // Indent is the structure a flat token tree has. A column
                // cannot span lines that start at different depths, and the
                // `<=` of a comparison inside an `if` must not pair with
                // the `<=` of the assignment nested under it.
                if (row.indent != seed.indent) break

                if (direction < 0) run.addFirst(row) else run.addLast(row)
                at += direction
            }
        }
        return run.toList()
    }

    /** Splits a line into cells, or null when it carries no anchor. */
    fun rowOf(lines: List<String>, line: Int, style: Style = Style()): Row? {
        if (line !in lines.indices) return null
        val text = lines[line]
        if (text.isBlank() || isCommentOnly(text)) return null

        val indent = text.takeWhile { it == ' ' || it == '\t' }

        // A tab past the indent is the author aligning with tabs. A tab's
        // width depends on the column it lands on, so the same cell measures
        // differently as its neighbours move, and a column built over one
        // never settles: aligning a second time keeps producing new text.
        // Substituting spaces would be stable, but it converts the file's
        // whitespace style wholesale. A tab-aligned line is left as written.
        if (text.indexOf('\t', indent.length) >= 0) return null

        val cells = ArrayList<Cell>()
        var cellStart = indent.length
        var depth = 0

        // Indexed rather than streamed, because a mode is recognised by what
        // follows the colon and so needs a look ahead.
        val tokens = VhdlTokenizer.tokenize(text).toList()

        fun contentStartFrom(at: Int): Int {
            var j = at
            while (j < text.length && (text[j] == ' ' || text[j] == '\t')) j++
            return j
        }

        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            val value = text.substring(token.start, token.end)

            when {
                token.kind == VhdlTokenizer.Kind.LPAREN -> depth++
                token.kind == VhdlTokenizer.Kind.RPAREN -> depth--

                // An anchor inside brackets belongs to the expression it sits
                // in — the `=>` of an aggregate, the `:` of a qualified
                // choice — not to the line's own shape.
                depth != 0 -> Unit

                token.kind == VhdlTokenizer.Kind.OPERATOR && value in OPERATOR_ANCHORS -> {
                    val next = tokens.drop(i + 1)
                        .firstOrNull { it.kind != VhdlTokenizer.Kind.WHITESPACE }
                    val word = next?.let { text.substring(it.start, it.end) }

                    // A colon followed by a statement keyword names a label,
                    // not a declaration. A label is not a column, and the
                    // line has nothing else to line up.
                    if (value == ":" && word != null && word.lowercase() in STATEMENT_KEYWORDS) {
                        return null
                    }

                    val start = contentStartFrom(cellStart)
                    cells += Cell(text.substring(start, token.start).trimEnd(), value, start, token.start)
                    cellStart = token.end

                    if (value == ":" && word != null && word.lowercase() in MODES) {
                        val after = tokens.drop(tokens.indexOf(next) + 1)
                            .firstOrNull { it.kind != VhdlTokenizer.Kind.WHITESPACE }
                        cells += Cell(word, null, next.start, after?.start ?: next.end)
                        cellStart = next.end
                        i = tokens.indexOf(next)
                    }
                }

                token.kind == VhdlTokenizer.Kind.LINE_COMMENT && style.alignComments -> {
                    // Only the marker anchors; the comment's own text is tail.
                    val start = contentStartFrom(cellStart)
                    cells += Cell(
                        text.substring(start, token.start).trimEnd(),
                        COMMENT_ANCHOR, start, token.start,
                    )
                    cellStart = token.start + COMMENT_ANCHOR.length
                }

                else -> Unit
            }
            i++
        }

        if (cells.isEmpty()) return null

        // A line opening with an anchor -- `<= col_addr(...)` wrapped from
        // the line above -- is the continuation of an expression, not a row.
        // Padding its empty first cell would merge into the indent on the
        // next read, so every pass would push the operator further right.
        if (cells.first().content.isEmpty()) return null

        // What follows the last anchor is the author's, spacing included:
        // trimming it is what flattened runs lined up by hand further along
        // the line, such as the operands of a when/else. After a bare mode
        // column the next word sits in a computed column instead, so only
        // there is the gap normalised.
        val raw = text.substring(cellStart)
        val tail = if (cells.last().anchor != null) raw.trimEnd() else raw.trim()
        return Row(line, indent, cells, tail, text)
    }

    private fun isCommentOnly(text: String): Boolean = text.trimStart().startsWith("--")

    private fun displayWidth(text: String, tabSize: Int): Int {
        var width = 0
        for (c in text) {
            width = if (c == '\t' && tabSize > 0) (width / tabSize + 1) * tabSize else width + 1
        }
        return width
    }

    /** Display column of a character offset, expanding tabs on the way. */
    private fun columnOf(text: String, offset: Int, tabSize: Int): Int {
        var width = 0
        for (i in 0 until offset.coerceAtMost(text.length)) {
            width = if (text[i] == '\t' && tabSize > 0) (width / tabSize + 1) * tabSize else width + 1
        }
        return width
    }
}
