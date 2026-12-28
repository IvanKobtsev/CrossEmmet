package dev.crossemmet.ide

import com.intellij.psi.PsiFile
import com.intellij.psi.css.CssDeclaration
import com.intellij.psi.util.PsiTreeUtil
import dev.crossemmet.engine.WebRef

data class ValueCompletionContext(val property: String, val prefix: String) {
    companion object {
        fun find(file: PsiFile, offset: Int): ValueCompletionContext? {
            if (!AbbreviationContext.supports(file)) return null
            val text = file.viewProvider.document?.charsSequence ?: return null
            if (offset !in 1..text.length) return null
            var i = offset
            while (i > 0 && (text[i - 1].isLetterOrDigit() || text[i - 1] in ".%+-")) i--
            val prefix = text.subSequence(i, offset).toString()
            while (i > 0 && text[i - 1].isWhitespace()) i--
            if (i == 0 || text[--i] != ':') return null
            while (i > 0 && text[i - 1].isWhitespace()) i--
            val end = i
            while (i > 0 && (text[i - 1].isLetterOrDigit() || text[i - 1] == '-')) i--
            val property = text.subSequence(i, end).toString()
            if (property.isEmpty() || property.startsWith("--")) return null
            if (file.language.id in setOf("CSS", "SCSS")) {
                val declaration = PsiTreeUtil.getParentOfType(file.findElementAt(i), CssDeclaration::class.java, false)
                    ?: return null
                if (declaration.textRange.startOffset != i) return null
            } else {
                var before = i
                while (before > 0 && text[before - 1].isWhitespace()) before--
                if (before == 0 || text[before - 1] !in "{;}") return null
            }
            if (!AbbreviationContext.isDeclarationSlot(text, i, offset) || WebRef.property(property) == null) return null
            return ValueCompletionContext(property, prefix)
        }
    }
}
