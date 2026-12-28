package dev.crossemmet.ide

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.openapi.command.WriteCommandAction
import dev.crossemmet.engine.ExpansionEngine
import dev.crossemmet.engine.ExpansionCandidate
import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.openapi.fileTypes.FileTypeManager
import com.intellij.openapi.application.ApplicationManager

class EditorIntegrationTest : BasePlatformTestCase() {
    fun testValueContexts() {
        for (name in listOf("test.css", "test.scss", "test.xcss")) {
            myFixture.configureByText(name, "a { field-sizing: co<caret>; }")
            assertEquals(name, ValueCompletionContext("field-sizing", "co"),
                ValueCompletionContext.find(myFixture.file, myFixture.caretOffset))
            for (text in listOf("a { color: 're<caret>'; }", "a { width: calc(1r<caret>); }",
                "a { --width: 1r<caret>; }", "a { display: block fl<caret>; }", "a { /* display: fl<caret> */ }",
                "a { display: fl<caret>ex; }", "a { display:fl<caret> {} }")) {
                myFixture.configureByText(name, text)
                assertNull("$name $text", ValueCompletionContext.find(myFixture.file, myFixture.caretOffset))
            }
        }
    }

    fun testValueInsertion() {
        fun check(input: String, choice: String, expected: String) {
            myFixture.configureByText("test.xcss", "a { $input<caret> ; }")
            val items = myFixture.complete(com.intellij.codeInsight.completion.CompletionType.BASIC, 0)
            val item = items.orEmpty().single { it.lookupString == choice }
            myFixture.lookup.currentItem = item
            myFixture.finishLookup('\n')
            myFixture.checkResult("a { $expected ; }")
            myFixture.performEditorAction(IdeActions.ACTION_UNDO)
            myFixture.checkResult("a { $input<caret> ; }")
        }
        check("display: fl", "flex", "display: flex<caret>")
        check("width: 12r", "rem", "width: 12rem<caret>")
        check("background-image: lin", "linear-gradient()", "background-image: linear-gradient(<caret>)")
    }

    fun testNativeValues() {
        myFixture.configureByText("test.css", "a { display: fl<caret>; }")
        val items = myFixture.complete(com.intellij.codeInsight.completion.CompletionType.BASIC, 0)
        assertEquals(1, items.orEmpty().count { it.lookupString == "flex" })
    }

    fun testWebRefFuzzyCompletion() {
        for (name in listOf("test.css", "test.scss", "test.xcss")) {
            checkFuzzyCompletion("fieldsizingco", "field-sizing: content;", name)
        }
    }

    fun testFuzzyCompletionAcrossSupportedFiles() {
        listOf("test.css", "test.scss", "test.xcss").forEach { name ->
            checkFuzzyCompletion("widht100p", "width: 100%;", name)
            checkFuzzyCompletion("hfit", "height: fit-content;", name)
            checkFuzzyCompletion("widht", "width: ;", name)
        }
    }
    fun testFuzzyCompletionUndo() {
        checkFuzzyCompletion("hcf", "height: fit-content;", "test.css")
        myFixture.performEditorAction(IdeActions.ACTION_UNDO)
        myFixture.checkResult("a { hcf<caret>; }")
    }
    fun testFuzzyCompletionExcludedContexts() {
        listOf("test.css", "test.scss", "test.xcss").forEach { name ->
            listOf("/* a { widht<caret> } */", "a { color: widht<caret>; }", "widht<caret> {}",
                "a { content: 'widht<caret>'; }").forEach { text ->
                myFixture.configureByText(name, text)
                val items = myFixture.complete(com.intellij.codeInsight.completion.CompletionType.BASIC, 0)
                assertFalse(items.orEmpty().any { it.`object` is ExpansionCandidate })
                if (myFixture.lookup != null) myFixture.performEditorAction(IdeActions.ACTION_EDITOR_ESCAPE)
            }
        }
    }
    private fun checkFuzzyCompletion(input: String, declaration: String, name: String) {
        myFixture.configureByText(name, "a { $input<caret>; }")
        val items = myFixture.complete(com.intellij.codeInsight.completion.CompletionType.BASIC, 0)
        val item = items.orEmpty().firstOrNull { (it.`object` as? ExpansionCandidate)?.declaration == declaration }
        assertNotNull("Fuzzy completion for $input in $name", item)
        val presentation = com.intellij.codeInsight.lookup.LookupElementPresentation()
        item!!.renderElement(presentation)
        assertEquals("CrossEmmet · fuzzy", presentation.typeText)
        myFixture.lookup.currentItem = item
        myFixture.finishLookup('\n')
        val expected = if (declaration.endsWith(": ;")) declaration.dropLast(1) + "<caret>;"
            else "$declaration<caret>"
        myFixture.checkResult("a { $expected }")
    }
    fun testSizingKeywordCompletion() {
        listOf("test.css", "test.scss", "test.xcss").forEach { name ->
            listOf("hf", "hfc", "wf", "wfc").forEach { abbreviation ->
                val property = if (abbreviation.startsWith("h")) "height" else "width"
                checkAutomaticCompletion(abbreviation, "$property: fit-content", name)
                checkAutomaticCompletion(abbreviation, "$property: fit-content", name, suffix = "")
            }
        }
    }
    fun testNestedLogicalSizingCompletion() {
        myFixture.configureByText("test.scss", ".a { .b { miiszfc<caret>; } }")
        myFixture.complete(com.intellij.codeInsight.completion.CompletionType.BASIC, 0)
        assertEquals("min-inline-size: fit-content;",
            (checkNotNull(myFixture.lookup.currentItem).`object` as ExpansionCandidate).declaration)
        myFixture.finishLookup('\n')
        myFixture.checkResult(".a { .b { min-inline-size: fit-content;<caret> } }")
    }
    fun testSizingKeywordActionAndUndo() {
        listOf("test.css", "test.scss", "test.xcss").forEach { name ->
            val before = if (name.endsWith("scss")) ".a { .b { hfc<caret>; } }" else "a { hfc<caret>; }"
            val after = before.replace("hfc<caret>;", "height: fit-content;<caret>")
            myFixture.configureByText(name, before)
            myFixture.testAction(ExpandAction())
            myFixture.checkResult(after)
            myFixture.performEditorAction(IdeActions.ACTION_UNDO)
            myFixture.checkResult(before)
        }
    }
    fun testAutomaticWidthCompletion() = checkAutomaticCompletion("w12", "width: 12px")
    fun testAutomaticEmptyWidthCompletion() = checkAutomaticCompletion("w", "width: ")
    fun testAutomaticPercentageAliasCompletion() = checkAutomaticCompletion("w100p", "width: 100%")
    fun testAutomaticKeywordCompletion() = checkAutomaticCompletion("tac", "text-align: center")
    fun testAutomaticFlexCompletion() = checkAutomaticCompletion("df", "display: flex")
    fun testAutomaticJustifyCompletion() = checkAutomaticCompletion("jcc", "justify-content: center")
    fun testXcssAutomaticCompletion() = checkAutomaticCompletion("w12", "width: 12px", "test.xcss")
    fun testBackgroundAliasCompletion() = checkAutomaticCompletion("bgc", "background-color: ")
    fun testXcssBorderAliasCompletion() = checkAutomaticCompletion("bd", "border: ", "test.xcss")
    fun testCompletionBeforeExistingProperties() {
        listOf("test.css", "test.scss", "test.xcss").forEach { name ->
            val prefix = if (name.endsWith("scss")) ".outer {\n" else ""
            val suffix = if (name.endsWith("scss")) "\n}" else ""
            myFixture.configureByText(name, "$prefix.myBox {\n  mi16<caret>\n  width: 20px;\n  font-size: 12px;\n}$suffix")
            val items = myFixture.complete(com.intellij.codeInsight.completion.CompletionType.BASIC, 0)
            val item = items.orEmpty().firstOrNull {
                (it.`object` as? ExpansionCandidate)?.declaration == "margin-inline: 16px;"
            }
            assertNotNull("Completion before existing properties in $name", item)
            myFixture.lookup.currentItem = item
            myFixture.finishLookup('\n')
            myFixture.checkResult("$prefix.myBox {\n  margin-inline: 16px;<caret>\n  width: 20px;\n  font-size: 12px;\n}$suffix")
        }
    }
    fun testExpansionBeforeExistingProperties() {
        listOf("test.css", "test.scss", "test.xcss").forEach { name ->
            checkExpansion(name,
                ".myBox {\n  mi16<caret>\n  width: 20px;\n  font-size: 12px;\n}",
                ".myBox {\n  margin-inline: 16px;<caret>\n  width: 20px;\n  font-size: 12px;\n}")
        }
    }
    fun testCompletionBeforeNestedRules() {
        listOf("test.css", "test.scss", "test.xcss").forEach { name ->
            listOf("&:hover", ".child", ":hover", "[title=';']", "/* ; */ .child", "\n  &:focus").forEach { selector ->
                checkAutomaticCompletion("w12", "width: 12px", name, "\n  $selector { color: red; }\n")
            }
        }
    }
    fun testActionBeforeNestedRules() {
        val suffix = "\n  &:hover { color: red; }\n}"
        listOf("test.css", "test.scss", "test.xcss").forEach { name ->
            myFixture.configureByText(name, "a {\n  pbs8<caret>$suffix")
            myFixture.testAction(ExpandAction())
            myFixture.checkResult("a {\n  padding-block-start: 8px;<caret>$suffix")
        }
    }
    fun testFuzzyCompletionBeforeNestedRules() {
        listOf("test.css", "test.scss", "test.xcss").forEach { name ->
            checkAutomaticCompletion("widht100p", "width: 100%", name, "\n  .child { color: red; }\n")
        }
    }
    fun testSelectorContinuationsAndPartialTokensAreExcluded() {
        listOf("test.css", "test.scss", "test.xcss").forEach { name ->
            listOf(
                "a { mi16<caret>px; }",
                "a { mi16<caret> width: 20px; }",
                "a { mi16<caret>:hover { width: 20px; } }",
                "a { mi16<caret> .child { width: 20px; } }",
                "a { mi16<caret>\n  { width: 20px; } }"
            ).forEach { text ->
                myFixture.configureByText(name, text)
                assertNull("$name: $text", AbbreviationContext.find(myFixture.file, myFixture.caretOffset))
            }
        }
    }
    fun testAliasCollisionCompletion() {
        myFixture.configureByText("test.css", "a { op<caret>; }")
        val items = myFixture.complete(com.intellij.codeInsight.completion.CompletionType.BASIC, 0)
        val candidates = items.orEmpty().mapNotNull { it.`object` as? ExpansionCandidate }
        assertEquals(setOf("opacity", "object-position"), candidates.map { it.property.name }.toSet())
        assertEquals("opacity", (checkNotNull(myFixture.lookup.currentItem).`object` as ExpansionCandidate).property.name)
        myFixture.finishLookup('\n')
        myFixture.checkResult("a { opacity: <caret>; }")
    }
    fun testScssNestedAliasCompletion() {
        myFixture.configureByText("test.scss", ".a { .b { bdrs8<caret>; } }")
        myFixture.complete(com.intellij.codeInsight.completion.CompletionType.BASIC, 0)
        assertEquals("border-radius", (checkNotNull(myFixture.lookup.currentItem).`object` as ExpansionCandidate).property.name)
        myFixture.finishLookup('\n')
        myFixture.checkResult(".a { .b { border-radius: 8px;<caret> } }")
    }
    fun testAliasActionAndUndo() {
        myFixture.configureByText("test.css", "a { bdrs8<caret> }")
        myFixture.testAction(ExpandAction())
        myFixture.checkResult("a { border-radius: 8px;<caret> }")
        myFixture.performEditorAction(IdeActions.ACTION_UNDO)
        myFixture.checkResult("a { bdrs8<caret> }")
    }
    private fun checkAutomaticCompletion(abbreviation: String, declaration: String, name: String = "test.css", suffix: String = ";") {
        myFixture.configureByText(name, "a { $abbreviation<caret>$suffix }")
        val items = myFixture.complete(com.intellij.codeInsight.completion.CompletionType.BASIC, 0)
        val item = items?.firstOrNull { (it.`object` as? ExpansionCandidate)?.declaration == "$declaration;" }
        assertNotNull("Automatic completion should offer $abbreviation", item)
        assertEquals("Enter should accept the expected expansion", item, myFixture.lookup.currentItem)
        myFixture.finishLookup('\n')
        val expanded = if (declaration.endsWith(": ")) "$declaration<caret>;" else "$declaration;<caret>"
        val remaining = suffix.removePrefix(";")
        myFixture.checkResult("a { $expanded$remaining }")
    }
    fun testWidthCompletionWithoutSemicolon() = checkAutomaticCompletion("w", "width: ", suffix = "")
    fun testPercentageCompletionWithoutSemicolon() = checkAutomaticCompletion("w100p", "width: 100%", suffix = "")
    fun testKeywordCompletionWithoutSemicolon() = checkAutomaticCompletion("df", "display: flex", suffix = "")
    fun testCssInsertion() = checkExpansion("test.css", "a { mi16<caret> }", "a { margin-inline: 16px;<caret> }")
    fun testScssNestedInsertion() = checkExpansion("test.scss", ".a { .b { mis-8<caret>; } }", ".a { .b { margin-inline-start: -8px;<caret> } }")
    fun testXcssInsertionWithExternalCssAssociation() {
        val manager = FileTypeManager.getInstance()
        val original = manager.getFileTypeByExtension("xcss")
        val css = manager.getFileTypeByExtension("css")
        ApplicationManager.getApplication().runWriteAction { manager.associateExtension(css, "xcss") }
        try {
            checkExpansion("test.xcss", "a { mi1.5rem<caret> }", "a { margin-inline: 1.5rem;<caret> }")
        } finally {
            ApplicationManager.getApplication().runWriteAction {
                manager.removeAssociatedExtension(css, "xcss")
                if (original != com.intellij.openapi.fileTypes.UnknownFileType.INSTANCE) manager.associateExtension(original, "xcss")
            }
        }
    }
    fun testEmptyValueCaret() = checkExpansion("test.css", "a { mis<caret> }", "a { margin-inline-start: <caret>; }")
    fun testSpacedSemicolon() = checkExpansion("test.css", "a { mis8<caret> ; }", "a { margin-inline-start: 8px ;<caret> }")
    fun testTabbedSemicolon() = checkExpansion("test.css", "a { mis8<caret> \t; }", "a { margin-inline-start: 8px \t;<caret> }")
    fun testEmptyValueWithSpacedSemicolon() = checkExpansion("test.css", "a { mis<caret> \t; }", "a { margin-inline-start: <caret> \t; }")
    fun testSemicolonOnNextLine() = checkExpansion("test.css", "a {\n  mis8<caret>\n;\n}", "a {\n  margin-inline-start: 8px;<caret>\n;\n}")
    fun testEmptyValueWithSemicolonOnNextLine() = checkExpansion("test.css", "a {\n  mis<caret>\n;\n}", "a {\n  margin-inline-start: <caret>;\n;\n}")
    fun testActionAndUndo() {
        myFixture.configureByText("test.css", "a { pbs8<caret>; }")
        myFixture.testAction(ExpandAction())
        myFixture.checkResult("a { padding-block-start: 8px;<caret> }")
        myFixture.performEditorAction(IdeActions.ACTION_UNDO)
        myFixture.checkResult("a { pbs8<caret>; }")
    }
    fun testXcssHasNoPluginAssociation() {
        val manager = FileTypeManager.getInstance()
        assertFalse(manager.getFileTypeByExtension("xcss").name == "CSS")
        checkExpansion("test.xcss", "a { mis8<caret>; }", "a { margin-inline-start: 8px;<caret> }")
        assertFalse(myFixture.file.language.id in setOf("CSS", "SCSS"))
        assertFalse(manager.getFileTypeByExtension("xcss").name == "CSS")
    }
    fun testXcssNestedInsertion() = checkExpansion("test.xcss", ".a { .b { mi1.5rem<caret> } }", ".a { .b { margin-inline: 1.5rem;<caret> } }")
    fun testXcssActionAndUndo() {
        myFixture.configureByText("test.xcss", "a { pbs8<caret>; }")
        myFixture.testAction(ExpandAction())
        myFixture.checkResult("a { padding-block-start: 8px;<caret> }")
        myFixture.performEditorAction(IdeActions.ACTION_UNDO)
        myFixture.checkResult("a { pbs8<caret>; }")
    }
    fun testXcssCompletionConfidence() {
        myFixture.configureByText("test.xcss", "a { w12<caret>; }")
        assertEquals(com.intellij.util.ThreeState.NO, CrossEmmetCompletionConfidence().shouldSkipAutopopup(
            myFixture.editor, myFixture.file.findElementAt(myFixture.caretOffset - 1)!!,
            myFixture.file, myFixture.caretOffset
        ))
    }
    fun testXcssExcludedContexts() {
        listOf(
            "/* { mi16<caret> */", "// { mi16<caret>", "a { color: mi16<caret>; }",
            "mi16<caret> {}", "a { content: '{ mi16<caret>'; }", "a { .mi16<caret> {} }",
            "a { #{mi16<caret>} }", "a { fn(; mi16<caret>); }", "a[title='{ mi16<caret>'] {}",
            "a {} ; mi16<caret>", "a { mi16<caret>px; }"
        ).forEach {
            myFixture.configureByText("test.xcss", it)
            assertNull(it, AbbreviationContext.find(myFixture.file, myFixture.caretOffset))
        }
    }
    fun testUnrelatedPlainTextIsExcluded() {
        myFixture.configureByText("test.txt", "a { mi16<caret>; }")
        assertFalse(AbbreviationContext.supports(myFixture.file))
        assertNull(AbbreviationContext.find(myFixture.file, myFixture.caretOffset))
    }
    fun testExcludedContexts() {
        listOf("/* { mi16<caret> */", "a { color: mi16<caret>; }", "mi16<caret> {}", "a { content: '{ mi16<caret>'; }", "a { .mi16<caret> {} }", "a { #{mi16<caret>} }").forEach {
            myFixture.configureByText("test.scss", it)
            assertNull(it, AbbreviationContext.find(myFixture.file, myFixture.caretOffset))
        }
    }
    fun testCompletion() {
        myFixture.configureByText("test.css", "a { mis8<caret>; }")
        val items = myFixture.completeBasic()
        val item = items?.firstOrNull { it.`object` is ExpansionCandidate }
        if (item != null) {
            myFixture.lookup.currentItem = item
            myFixture.finishLookup('\n')
        }
        myFixture.checkResult("a { margin-inline-start: 8px;<caret> }")
    }
    private fun checkExpansion(name: String, before: String, after: String) {
        myFixture.configureByText(name, before)
        val slot = checkNotNull(AbbreviationContext.find(myFixture.file, myFixture.caretOffset))
        val candidate = ExpansionEngine.expand(slot.text).first { it.property.name.startsWith("margin-inline") }
        WriteCommandAction.runWriteCommandAction(project) {
            ExpansionInsertion.insert(myFixture.editor, slot.start, slot.end, candidate)
        }
        myFixture.checkResult(after)
    }
}
