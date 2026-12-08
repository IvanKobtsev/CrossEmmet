package dev.crossemmet.ide

import com.intellij.openapi.editor.Editor
import dev.crossemmet.engine.ExpansionCandidate

object ExpansionInsertion {
    fun insert(editor: Editor, start: Int, end: Int, candidate: ExpansionCandidate) {
        val document = editor.document
        var next = end
        while (next < document.textLength && document.charsSequence[next] in " \t") next++
        val existingSemicolon = document.charsSequence.getOrNull(next) == ';'
        val replacement = if (existingSemicolon) candidate.declaration.dropLast(1) else candidate.declaration
        document.replaceString(start, end, replacement)
        val caretOffset = if (existingSemicolon && candidate.caretOffset == candidate.declaration.length) {
            start + replacement.length + (next - end) + 1
        } else {
            start + candidate.caretOffset
        }
        editor.caretModel.moveToOffset(caretOffset)
    }
}
