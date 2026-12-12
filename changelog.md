# Changelog

## 0.14.0

Formatting. Columns can be lined up on request, indentation stops drifting,
and the plugin stops claiming things it does not do.

### Aligning columns

`Ctrl+Alt+A` lines up whatever group the caret is in — ports, generics,
signals, constants, record fields, port maps, generic maps, case
alternatives, assignments. They all come down to putting `:`, `:=`, `<=`,
`=>` or a trailing comment in a column, so there is one operation rather
than one per construct. Port modes get a column of their own, so the types
behind them line up too.

**Reformat Code does not reflow a tidy file.** It keeps any column a group
already shares and changes only groups that disagree with themselves. A
formatter that rewrites thousands of lines gives you a diff nobody can
review and a `git blame` that points at the formatter; this one fixes what
is out of line and leaves settled code alone, whatever style it is in.

Some lines are never touched, each for a reason:

- **Tab-aligned code.** A tab's width moves with the column it lands on, so
  a column built over one never settles. Converting your tabs would be worse.
- **Labels.** `my_proc : process`, `ReadLoop : loop`, `u1 : entity work.x` —
  a label is not a declaration and has no column to belong to.
- **Wrapped lines** that begin with their operator. These used to ratchet:
  the operator moved twelve columns right on every pass, without end.
- **Spacing set by hand** after an operator, so operands lined up by hand
  survive being aligned.

A run also stops at a change of indent, so the `<=` of a comparison never
pairs with the `<=` of an assignment nested under it.

### Indentation

Two bugs, both of which made lines drift further right the longer a block
went on.

**A construct is measured from the start of its line, not from the column of
the keyword that opened it.** For `if` and `process` the keyword is the first
word, so the two agreed and the difference stayed hidden. `while ... loop`
and `for ... loop` carry theirs at the end of the line, which pushed the
whole body out under the word `loop` and `end loop;` into a third column.

**`when` opens a case alternative only when it starts the line.** VHDL spends
the word four ways and three of them sit inside a statement already under
way — `y <= a when b else c`, `with s select ... when`, `exit when`. Each of
those opened a frame that nothing closed. As a result, `exit when done;`
inside an alternative used to close that alternative; it no longer does.

### Honesty

- The plugin no longer advertises Sigasi project support, which never existed
- Go to definition, find references and rename are no longer listed as
  working, because they are not: the language server resolves the name (hover
  proves it) and the IDE reports "Cannot find declaration to go to"
- `features.md` describes what the plugin actually provides, and what it does
  not do yet
- `backlog.md` records the known problems, numbered

### Under the hood

The aligner's spacing is now values rather than constants, and where a column
comes from is separate from which rows may be rewritten. Neither changes
behaviour; both are what a future settings page needs.

### How this was tested

The aligner and the indent engine are both measured against four open-source
VHDL projects — [NEORV32](https://github.com/stnolting/neorv32),
[OSVVM](https://github.com/OSVVM/OSVVM), [PoC](https://github.com/VLSI-EDA/PoC)
and [VUnit](https://github.com/VUnit/vunit), 762 files — chosen because they
are written in four different styles.

Alignment has no right answer to compare against, so it is checked by
properties instead: only spacing between tokens ever changes, aligning twice
equals aligning once, already-aligned code is untouched, and GHDL's analysis
of a whole design reports exactly the same diagnostics before and after.

Indentation does have a right answer — the author's. Our engine is asked what
every line should be indented to and compared with what was written. That
measure is what found the two bugs above; agreement went from 88.5% to 91.6%
on NEORV32, 81.8% to 93.6% on VUnit, and 64.6% to 91.6% on OSVVM.
