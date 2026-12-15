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
| 40 | Every project is announced as a VHDL project. `detectSource()` cannot return null: with no `.xpr`, no file list and no Tcl script it falls through to `Source.SourceScan(dir)`, which it returns for any directory at all. The startup activity's `?: return` guard therefore never fires, and nothing afterwards checks that the scan found a single `.vhd`. A C project, a Python project or an empty folder is told it is a VHDL project and offered a mapping | open |
| 19 | Loops opened unguarded — wrong column for `end loop;`, no end-check, no label. Alignment half fixed with the label rule; indentation half still open. The body runs away: inside `while not StopClock loop` the statements land around the column of the word `loop` rather than one level in, and `end loop;` sits in a third column of its own | partly |
| 28 | `end process` lowercases the label. A process declared `ClockGenerator : process` closes as `end process clockgenerator;`. VHDL does not care, but the author wrote it one way and the editor answers in another | open |
| 24 | Navigation does not work. Go to definition reports "Cannot find declaration to go to" while hover resolves the same name, so VHDL-LS has the location and the IDE never uses it. Find references and rename share the integration. One lead: JetBrains' LSP docs require `<depends>com.intellij.modules.ultimate</depends>`, which `plugin.xml` does not declare — unconfirmed as the cause | open |
| 36 | Hover returns nothing for a library symbol. It resolves a name from the project's own design units, but not `rising_edge` or anything else out of `ieee`. The server plainly knows the function — the same call analyses without complaint when its argument has the right type. Likely the same wiring gap as 24 | open |
| 33 | The project importer does not skip a build directory of the user's own naming. The exclusions are suffix-based — `.runs`, `.cache`, `.gen`, `.hw`, `.sim`, `.ip_user_files`, `.srcs` — which are Vivado's names for its own output, not the common convention of putting output in a directory you chose. A plain `build/` matches none, so once Vivado has run, a generated `.xpr` inside it can be preferred over the Tcl script that produced it, and generated VHDL can reach the mapping | open |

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
| 37 | A failed overload names neither the argument nor what was wanted. `rising_edge(Clk)` where `Clk` is a `time` gives "could not resolve call to rising_edge"; the useful message would name the call as made, where that type came from, and what the candidates accept. GHDL is barely better. The first two are reachable from what the server already knows — though see 36, since hover is where those types would come from | open |
| 7 | — absorbed into 23 | — |

## Formatting

| # | Item | Status |
| --- | --- | --- |
| 10 | Reformat Code does not reindent. It aligns columns only | open |
| 11 | A port without a mode splits an alignment run — different shape, so the run stops. By design, but unsettled | open |
| 21 | Investigate alignment correctness on real files | done — 762 files, four corpora, seven properties |
| 22 | Whole-file cleanup. Reformat Code aligns conservatively; the named Normalize action is not built | partly |
| 25 | One wrong indent strands every row after it in a clause. The misindented row leaves the run, and rows below it are left alone. Proposed fix: indent by majority — collect past an indent change, pull a minority indent to the majority, split only when there is no majority | open |
| 34 | A continuation line gets no indent of its own. A wrapped concurrent conditional assignment puts every line after the first at the statement's own indent, because the engine indents from the enclosing construct and never notices the line above ended on `else` rather than `;`. Wanted: continuations aligned under the first operand, as other editors do. The same gap explains the aggregate rows and `use` clauses the corpus still disagrees on | open |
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
| 39 | **Tcl support.** `.tcl` files get nothing — no highlighting, no comment toggling, no file type. They open as plain text. This is odd twice over: the plugin already has a Tcl lexer and highlighter, written for `.xdc`, which is Tcl; and it already reads a project's Tcl build script to derive the library mapping, so a Tcl script is a first-class part of a VHDL project as far as the plugin is concerned. Registering `.tcl` against the existing `XdcSyntaxHighlighter` is most of it, though the keyword sets differ — a build script uses `create_project`, `add_files`, `synth_design` where a constraints file uses `create_clock` and `set_property` | open |
| 31 | **Code folding for VHDL block constructs.** No folding builder is registered at all, so nothing in a VHDL file can be collapsed. Wanted for the constructs that read as blocks: `entity`, `architecture`, `process`, `package` and `package body`, subprograms, `generate`, `for` and `while` loops, `if`/`elsif`/`else`, `case`, `component`, record type declarations, `configuration`, `context`, the parenthesised port and generic clauses, and runs of consecutive comment lines. `VhdlBlockStructure` already finds where each construct opens and closes — it is what the indent engine runs on — so this is mostly handing that to IntelliJ's `FoldingBuilder` rather than new analysis | open |
| 35 | Auto-inserted text does not retract when what caused it is removed. The plugin inserts a `;` on a port declaration, and a closing line for architectures, processes, cases, ifs, loops and entities; from then on they are the author's to delete, usually with the caret sitting in front of one. IntelliJ's bracket pairing is the model and is narrower than it first appears — backspace over the **opening** character while the pair is still **empty** and the closer goes too, and JetBrains confirm there is nothing beyond that. That narrowness is the point: an untouched pair is unambiguously still the editor's. The hard part is the same here — after a few edits nothing in the text says the `end` was ours | open |

## Hygiene

| # | Item | Status |
| --- | --- | --- |
| 12 | Stale roadmap in `plugin.xml` | done |
| 13 | `verifyPlugin` never verified | open |
| 14 | Toolchain cannot target 2026.x | open |
| 15 | Version stuck at 0.13.0 | done — 0.14.0 |
| 20 | `$default` keyboard shortcut does not reach derived keymaps | open |
| 26 | No `CHANGELOG.md` and no `<change-notes>`, so a version bump records nothing | open |
| 32 | Remove the entity-to-architecture gutter icons. They were built unasked, in place of the code folding that was actually wanted (31) | open |
| 38 | Every CI build downloads under the same name, `vhdl-toolkit-plugin`, so a downloads folder fills with copies that cannot be told apart. The version names a release; while a branch is being worked on it is the commit that distinguishes a build | open |

## Unresolved

| # | Item | Status |
| --- | --- | --- |
| 16 | `messaround` reported no library mapping after regenerating | open |
| 30 | Style settings are application-level (`@Service(Service.Level.APP)`), so `indentWhenInCase`, `endStyle` and the caret spots are shared by every project. Style learned from one project would leak into the others. Per-project settings live on the Code Style page | open |

## 0.14.1 — the goals

Items **31** to **40**, all raised while using 0.14.0. When they are done, that
is 0.14.1.

Folding (31) is the one that was asked for long before it was written down,
and the one most worth having.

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
