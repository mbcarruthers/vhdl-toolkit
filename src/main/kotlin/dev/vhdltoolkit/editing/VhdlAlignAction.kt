package dev.vhdltoolkit.editing

import com.intellij.application.options.CodeStyle
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import dev.vhdltoolkit.VhdlLanguage

/**
 * Lines the current declarations, associations or assignments into columns.
 *
 * There is one action rather than one per construct. What to align is read
 * from where the caret is: the line's own anchors decide the shape, and the
 * neighbouring lines sharing that shape decide how far the run reaches. A
 * selection aligns every run inside it.
 *
 * Two of them, differing only in [mode]. Pressing the shortcut computes the
 * narrowest column that fits, because pointing at a group and asking for it
 * to be aligned is a direct request about that group -- including when the
 * column is only wide because the longest name in it has just been deleted.
 * The second action keeps columns the group already shares, for when the
 * existing ones are wanted. Reformat Code keeps them too; see
 * [VhdlPostFormatProcessor].
 */
sealed class VhdlAlignActionBase : AnAction() {

    protected abstract val mode: VhdlAlignment.Mode

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(event: AnActionEvent) {
        val file = event.getData(CommonDataKeys.PSI_FILE)
        event.presentation.isEnabledAndVisible =
            file?.language is VhdlLanguage && event.getData(CommonDataKeys.EDITOR) != null
    }

    override fun actionPerformed(event: AnActionEvent) {
        val project = event.getData(CommonDataKeys.PROJECT) ?: return
        val editor = event.getData(CommonDataKeys.EDITOR) ?: return
        val file = event.getData(CommonDataKeys.PSI_FILE) ?: return
        if (file.language !is VhdlLanguage) return

        val document = editor.document
        val tabSize = tabSizeOf(project, document)
        val selection = editor.selectionModel

        val edits = if (selection.hasSelection()) {
            VhdlAlignment.alignRange(
                text = document.charsSequence,
                from = document.getLineNumber(selection.selectionStart),
                to = document.getLineNumber(selection.selectionEnd),
                tabSize = tabSize,
                mode = mode,
            )
        } else {
            VhdlAlignment.alignAround(
                text = document.charsSequence,
                line = document.getLineNumber(editor.caretModel.offset),
                tabSize = tabSize,
                mode = mode,
            )
        }
        if (edits.isEmpty()) return

        WriteCommandAction.runWriteCommandAction(project, templatePresentation.text ?: NAME, null, {
            applyEdits(document, edits)
        }, file)
    }

    private fun tabSizeOf(project: Project, document: Document): Int =
        runCatching { CodeStyle.getIndentOptions(project, document).TAB_SIZE }
            .getOrNull()?.takeIf { it > 0 } ?: VhdlLineIndentProvider.DEFAULT_INDENT

    protected companion object {
        const val NAME = "Align VHDL Columns"

        /**
         * Applied from the bottom up, so that rewriting one line cannot move
         * the lines still to be rewritten.
         */
        fun applyEdits(document: Document, edits: List<VhdlAlignment.Edit>) {
            for (edit in edits.sortedByDescending { it.line }) {
                if (edit.line !in 0 until document.lineCount) continue
                document.replaceString(
                    document.getLineStartOffset(edit.line),
                    document.getLineEndOffset(edit.line),
                    edit.text,
                )
            }
        }
    }
}

/**
 * The shortcut. Computes the column, so a group keeps no more width than
 * its longest remaining name needs.
 */
class VhdlAlignAction : VhdlAlignActionBase() {
    override val mode = VhdlAlignment.Mode.TIGHTEN
}

/**
 * For when the columns a group already shares are the ones wanted -- a
 * roomy port clause left wide on purpose, or a file whose spacing is not
 * this one's to change.
 */
class VhdlAlignKeepAction : VhdlAlignActionBase() {
    override val mode = VhdlAlignment.Mode.KEEP
}
