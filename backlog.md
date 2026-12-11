# Backlog

Known problems and missing features, numbered so they can be referred to
without re-describing them. Numbers are never reused.

Status: **open** · **done** · **partly** (some of it landed, the rest named).

## Ships broken

| # | Item | Status |
| --- | --- | --- |
| 1 | Bundled language server may never reach users — binaries stage to `VHDL Toolkit/vhdl_ls/`, plugin directory may be `vhdl-toolkit`. Unverified: inspect a built zip, or check whether diagnostics work with no `vhdl_ls` on `PATH` | open |
| 2 | Sigasi falsely advertised in `plugin.xml` | done |
| 3 | `context work.stdctx;` inserts `end context work;` | open |
| 4 | Tcl quoting wrong on Windows | open |
| 19 | Loops opened unguarded — wrong column for `end loop;`, no end-check, no label. Alignment half fixed with the label rule; indentation half still open. The body runs away: inside `while not StopClock loop` the statements land around the column of the word `loop` rather than one level in, and `end loop;` sits in a third column of its own | partly |
| 28 | `end process` lowercases the label. A process declared `ClockGenerator : process` closes as `end process clockgenerator;`. VHDL does not care, but the author wrote it one way and the editor answers in another | open |
| 24 | Navigation does not work. Go to definition reports "Cannot find declaration to go to" while hover resolves the same name, so VHDL-LS has the location and the IDE never uses it. Find references and rename share the integration. One lead: JetBrains' LSP docs require `<depends>com.intellij.modules.ultimate</depends>`, which `plugin.xml` does not declare — unconfirmed as the cause | open |

## Error analysis

This is a loop, not a task. The plugin reports clean on code that is not;
each case found while writing VHDL should be captured and kept. Worth
building the capture mechanism rather than trying to close the gap in one
pass.

| # | Item | Status |
| --- | --- | --- |
| 23 | Plugin reports clean on code that is not — close the gap against GHDL lint | open |
| 5 | Cascade matching pinned to VHDL-LS wording | open |
| 6 | Absent context clause not collapsed | open |
| 7 | — absorbed into 23 | — |

## Formatting

| # | Item | Status |
| --- | --- | --- |
| 10 | Reformat Code does not reindent. It aligns columns only | open |
| 11 | A port without a mode splits an alignment run — different shape, so the run stops. By design, but unsettled | open |
| 21 | Investigate alignment correctness on real files | done — 762 files, four corpora, seven properties |
| 22 | Whole-file cleanup. Reformat Code aligns conservatively; the named Normalize action is not built | partly |
| 25 | One wrong indent strands every row after it in a clause. The misindented row leaves the run, and rows below it are left alone. Proposed fix: indent by majority — collect past an indent change, pull a minority indent to the majority, split only when there is no majority | open |
| 27 | A `when` line jumped: indented one way while typed, then snapping back on Enter. Enter has to choose a column before the word is known, so the guess was measured — after a finished alternative the next line is another `when` or the `end` in 65% to 100% of four projects, and after an empty one it is a statement every time | done |
| 29 | Inside a `case`, successive alternatives drift right. `Y <= '1' when '1';` lands one level in, and the line after it lands several columns further out again, roughly under the content of the line above rather than beside it | open |

Items 19, 27 and 29 are three sightings of one shape: the indent of a new
line is taken from what the line above *contains* rather than from how deep
the construct is, so each line in a body starts further right than the last.
Worth treating as one bug until proven otherwise.

## Missing

| # | Item | Status |
| --- | --- | --- |
| 8 | `use ieee.` does not complete package names | open |
| 9 | No `CONTEXT` kind in `VhdlDesignUnits`, so a declared context is not offered in completion | open |
| 17 | Rename refactoring of our own (currently VHDL-LS only, and see 24) | open |
| 18 | Occurrence highlighting — clicking a name does not highlight its other uses | open |

## Hygiene

| # | Item | Status |
| --- | --- | --- |
| 12 | Stale roadmap in `plugin.xml` | done |
| 13 | `verifyPlugin` never verified | open |
| 14 | Toolchain cannot target 2026.x | open |
| 15 | Version stuck at 0.13.0 | done — 0.14.0 |
| 20 | `$default` keyboard shortcut does not reach derived keymaps | open |
| 26 | No `CHANGELOG.md` and no `<change-notes>`, so a version bump records nothing | open |

## Unresolved

| # | Item | Status |
| --- | --- | --- |
| 16 | `messaround` reported no library mapping after regenerating | open |
| 30 | Style settings are application-level (`@Service(Service.Level.APP)`), so `indentWhenInCase`, `endStyle` and the caret spots are shared by every project. Style learned from one project would leak into the others. Per-project settings live on the Code Style page | open |

## Style inference — where it got to

Paused after step 3, deliberately, with nothing half-built: the defaults are
unchanged and verified byte-identical across 762 files.

**Done.** The aligner takes a `Style` instead of holding constants. The
harness can search: it formats a project with every candidate style and
keeps the one that changes it least — the approach whatstyle, unformat and
clang-unformat all use. Ours can be exhaustive rather than heuristic because
the style surface is two numbers and a flag, not clang-format's 150 options.

**What the four corpora said.**

| | finding |
| --- | --- |
| Space before an operator | 1, unanimously. Not worth a setting |
| Trailing comments in a column | **No, unanimously.** We do it; nobody else does |
| Comment gap, when aligned | 1 in three of four projects; we default to 2 |
| Where a run starts and stops | not inferable — and it is 60–70% of what is left |

Switching the comment column off took neorv32 from 9.37% of lines changed
to 3.64%. What remains is almost entirely padding before `:`, which is the
run-boundary question (item 11), not a number any search can find.

**The two defaults this implies are deliberately unchanged**, because they
decide how the plugin writes code for someone with no settings, which is a
different question from what other projects happen to do.

**Step 4, when it resumes.** A `VhdlCodeStyleSettings` holding
`ALIGN_TRAILING_COMMENTS` and `COMMENT_GAP`, shown on the Code Style page
that already exists, read by the align action and the post-format
processor. It has to be that page rather than `VhdlSettings`: see item 30.
Then a Tools action that fills them in by scanning, reusing the search —
which should move from the harness into `core` so both share one copy.

## Fixed on the formatting branch

Found by running the aligner over four open-source projects, or by testing
in the editor. Kept here because each is a rule with a reason, and the
reasons are easy to undo by accident.

- Interior tabs are left alone — a tab's width moves with the column it
  lands on, so a column built over one never settles
- Label colons are not columns — `my_proc : process`, `ReadLoop : loop`,
  `u1 : entity work.counter`
- A line opening with its operator is a continuation, not a row. It used to
  ratchet: the operator moved 12 columns right on every pass, without end
- Text after the last anchor keeps its spacing, so hand-aligned operands
  survive
- A run never crosses a change of indent, so the `<=` of a comparison does
  not pair with the `<=` of an assignment nested under it
- A column no remaining name needs is closed up when the column is computed
  (`Ctrl+Alt+A`), including when only one row is left
