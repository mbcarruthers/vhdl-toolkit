# What VHDL Toolkit does

VHDL Toolkit is a free VHDL plugin for JetBrains IDEs. It brings syntax
highlighting, completion, alignment and project setup of its own, and wraps the
open-source [VHDL-LS](https://github.com/VHDL-LS/rust_hdl) language server for
the parts that need to understand your whole design — diagnostics, go to
definition, find references.

It also handles Xilinx constraints files and can run Vivado in batch mode
without leaving the editor.

## Keyboard shortcuts

Only one binding is the plugin's own. Everything else is a standard IDE
shortcut that the plugin teaches to understand VHDL.

| Shortcut | What it does | Whose |
| --- | --- | --- |
| `Ctrl+Alt+A` | Align VHDL Columns | the plugin's |
| `Ctrl+Alt+L` | Reformat Code — aligns columns across the file | the IDE's |
| `Ctrl+Shift+Enter` | Complete Statement — finish the construct and move on | the IDE's |
| `Ctrl+/` | Comment or uncomment with `--` | the IDE's |
| `Ctrl+Space` | Completion — though it also opens on its own as you type | the IDE's |

Go to definition, find references and rename are not working yet — see
[Understanding code](#understanding-code).

In the menus, with no binding of their own:

- **Code → Align VHDL Columns (Keep Existing)** — aligns a group but keeps any
  column it already shares
- **Tools → Sync VHDL Library Mapping** — rebuild `vhdl_ls.toml` from your
  project

If `Ctrl+Alt+A` does nothing, your desktop may have claimed it before the IDE
sees it. Rebind it under **Settings → Keymap** and search for "Align VHDL".

## Reading code

`.vhd` and `.vhdl` files are recognised and lexed as VHDL-2008.

**Semantic colouring.** Rather than colouring keywords and little else, the
plugin tells apart types, design units, libraries, packages, subprogram calls,
labels, declared objects and attributes, and gives each its own colour. Every
one is editable under **Settings → Editor → Color Scheme → VHDL**, so it fits
whatever theme you already use.

**Brace matching** pairs brackets as you move through them, and **comment
toggling** uses `--` rather than guessing.

## Writing code

**Completion opens as you type**, without `Ctrl+Space`. It covers the language
itself — keywords, declarations, whole construct skeletons — while VHDL-LS
completes the names it has seen in your design.

**Blocks close themselves.** Open a process, architecture, entity or `if`, and
the matching `end` arrives with it, indented to the right column. Nested
constructs of the same kind are handled, and `begin` is inserted for
architectures, processes and subprograms.

**The caret lands where you would have put it.** After creating a process it
goes into the body, after `begin`; after an architecture it goes into the
declarative part, before `begin`. Each construct is configurable — see
[Settings](#settings).

**Indentation follows the construct**, including on Enter, when a line is
completed, and when you type a keyword that should outdent — typing `else`
inside an `if` pulls it back to its parent's column.

**Complete Statement** (`Ctrl+Shift+Enter`) finishes the construct you are in
and moves the caret past it.

Indent width and the usual spacing options live under **Settings → Editor →
Code Style → VHDL**.

## Formatting and alignment

One operation lines up ports, generics, signals, constants, variables, record
fields, port maps, generic maps, case alternatives and assignments — they all
come down to putting `:`, `:=`, `<=`, `=>` or a trailing comment in a column.
Port modes (`in`, `out`, `inout`) get a column of their own, so the types behind
them line up too.

Two gestures, and the difference between them matters:

| | What it does | When to use it |
| --- | --- | --- |
| `Ctrl+Alt+A` | Computes the column: the group keeps no more width than its longest remaining name needs | After editing a group — including deleting its longest name, which otherwise strands the column |
| **Reformat Code** | Keeps any column a group already shares, and changes only groups that disagree with themselves | On a whole file, especially one you did not write |

**Reformat Code will not reflow a tidy file.** That is deliberate. A formatter
that rewrites thousands of lines gives you a diff nobody can review and a
`git blame` that points at the formatter instead of the author — so it only
fixes what is genuinely out of line and leaves settled code alone, whatever
style that code is in.

**Code → Align VHDL Columns (Keep Existing)** does the same thing for one group
rather than the whole file.

Some lines are never touched, on purpose:

- **Tab-aligned code.** A tab's width depends on where it lands, so a column
  built over one never settles. Converting your tabs to spaces would be worse.
- **Labels.** `my_proc : process`, `ReadLoop : loop`, `u1 : entity work.counter`
  — a label is not a declaration and has no column to belong to.
- **Wrapped lines** that begin with their operator.
- **Spacing you set by hand** after an operator, so operands you lined up
  yourself survive.

Runs also stop at a change of indent, so the `<=` of a comparison never pairs
with the `<=` of an assignment nested under it.

## Understanding code

These come from VHDL-LS, which reads your whole design rather than one file:

- **Live diagnostics** — errors and warnings as you work
- **Hover** for what a name is, showing its declaration
- **Completion** of names already declared

Navigation — go to definition, find references, rename — is not working yet.
VHDL-LS resolves the name (hover proves it: the declaration appears in the
popup), but the IDE reports "Cannot find declaration to go to". That is a gap
in how the plugin registers with the platform, not in the language server.

Two things smooth over how a language server behaves in an editor:

**Problems wait for you to stop typing.** A language server re-checks on every
keystroke, so a half-written line gets reported as an error while you are still
writing it. Diagnostics are held until you pause, the way the IDE treats its own
languages.

**Cascaded errors are collapsed.** One typo in a `use` clause makes every name
from that package unresolvable, turning a single mistake into dozens of errors
with the real one buried. The plugin reconstructs the chain and reports only the
root cause, noting how many others follow from it.

**Gutter navigation** marks design units, so an entity jumps to its architecture
and back from the margin.

The server is looked for in two places, in order: bundled with the plugin
(Linux and Windows, x86-64), then `vhdl_ls` on your `PATH`.

## Projects and libraries

VHDL-LS needs a `vhdl_ls.toml` saying which files belong to which library.
Writing one by hand for a real project is tedious and goes stale.

The plugin derives it instead, from whichever of these it finds: a Vivado
`.xpr`, a project Tcl script, an HDL file list, or just the VHDL sources under
your project root. For a Vivado project that means filesets, per-file libraries
and the project's default library — and it is kept in step as the project file
changes.

Run it again any time from **Tools → Sync VHDL Library Mapping**.

If a library reference in your code does not match the mapping, that is reported
rather than left to surface as a confusing missing-unit error.

## Running Vivado

The plugin adds a **Vivado** run configuration, so you can run Vivado in batch
mode from the IDE and read its output in the run window instead of switching to
a terminal.

Point it at your installation under Settings; it will try to find one itself
first.

## Constraints files

`.xdc` files are Xilinx design constraints, which are Tcl. They get their own
highlighting — constraint commands, property names, option switches and Tcl
substitution — with its own colour page under **Settings → Editor → Color
Scheme → XDC**, and `#` comment toggling.

## Settings

**Settings → Languages & Frameworks → VHDL Toolkit**

| Setting | Default |
| --- | --- |
| Collapse errors caused by another error in the same file | on |
| Wait until typing stops before reporting problems | on |
| Insert the matching `end` when a block is opened | on |
| Also insert `begin` for architectures, processes and subprograms | on |
| How `end` is written — keyword only, or keyword and name | keyword and name |
| Indent `when` inside `case` | on |
| Where the caret lands — set separately for architecture, process, subprogram, block and generate | body for processes and subprograms, declarative part for architectures and blocks |
| Vivado installation path | found automatically |

The caret and `end` style options exist because VHDL has no single accepted
house style, and the plugin should not pick one for you.

Elsewhere:

- **Settings → Editor → Color Scheme → VHDL** — and **→ XDC**
- **Settings → Editor → Code Style → VHDL** — indent width and spacing
- **Settings → Keymap** — search "Align VHDL" to rebind

## Not there yet

Worth knowing before you rely on something that is not here.

- **Reformat Code does not fix indentation.** It aligns columns only.
  Indentation is corrected as you type, not retroactively across a file.
- **Navigation does not work.** Go to definition reports "Cannot find
  declaration to go to" even where hover resolves the same name. Find
  references and rename depend on the same integration.
- **No occurrence highlighting** — clicking a name does not highlight its other
  uses.
- **`use ieee.` does not complete package names.**
- **Context declarations are incompletely handled** — a declared context is not
  offered in completion, and closing one can insert the wrong `end`.
- **`for ... loop` can put `end loop;` in the wrong column.**
- **Diagnostics are only as good as VHDL-LS.** Some things a dedicated analyser
  such as GHDL catches — an incomplete sensitivity list, an unused signal — are
  not reported.

## How the alignment is tested

The alignment engine is checked against four open-source VHDL projects —
[NEORV32](https://github.com/stnolting/neorv32),
[OSVVM](https://github.com/OSVVM/OSVVM),
[PoC](https://github.com/VLSI-EDA/PoC) and
[VUnit](https://github.com/VUnit/vunit) — 762 files in all, chosen because they
are written in four different styles.

There is no correct VHDL style to compare output against, and picking one
project's would quietly make it the standard. So the tests check properties
instead: that only spacing between tokens ever changes, that aligning twice
equals aligning once, that already-aligned code is untouched, and that GHDL's
analysis of a whole design reports exactly the same diagnostics before and
after.
