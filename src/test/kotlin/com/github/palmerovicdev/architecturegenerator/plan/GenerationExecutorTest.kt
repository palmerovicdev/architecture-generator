package com.github.palmerovicdev.architecturegenerator.plan

import com.github.palmerovicdev.architecturegenerator.GeneratorTestCase
import com.github.palmerovicdev.architecturegenerator.template.BuiltInTemplates
import com.intellij.openapi.command.undo.UndoManager
import com.intellij.openapi.ui.TestDialog
import com.intellij.openapi.ui.TestDialogManager
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VfsUtilCore

class GenerationExecutorTest : GeneratorTestCase() {
    fun testEveryTemplateCreatesWhatItsPlanShows() {
        for (template in BuiltInTemplates.all) {
            val request = request(template.id, template.id)
            val expected = request.plan().active.map { it.path.joinToString("/") }
            val result = GenerationExecutor.execute(project, request)
            assertNull(result.error)
            assertEquals(expected.size, result.createdFolders)
            assertTrue(tree().containsAll(expected))
            assertEquals(template.id, result.target.name)
        }
    }

    fun testHexagonalIgnoresSimilarNames() {
        folder("a-infrastructure-old")
        file("application.yml", "key: value")
        assertNull(GenerationExecutor.execute(project, request(BuiltInTemplates.HEXAGONAL)).error)
        assertTrue(tree().containsAll(listOf("infrastructure/adapter/input", "application/port/output")))
        assertFalse(tree().any { it.startsWith("a-infrastructure-old/") })
    }

    fun testExistingFoldersAreCompletedAndTheirFilesKept() {
        file("notes.txt", "mine", folder("data"))
        val result = GenerationExecutor.execute(project, request(BuiltInTemplates.FLUTTER).copy(enabledOptions = setOf("split")))
        assertNull(result.error)
        assertEquals(1, result.reusedFolders)
        assertTrue(tree().containsAll(listOf("data/local/models", "domain/entities", "presentation/pages")))
        assertEquals("mine", VfsUtilCore.loadText(root.findFileByRelativePath("data/notes.txt")!!))
    }

    fun testConflictsAndExistingFoldersChangeNothingWhenBlocked() {
        file("view", "text")
        assertNotNull(GenerationExecutor.execute(project, request(BuiltInTemplates.MVC)).error)
        assertEquals(setOf("view"), tree())

        folder("presentation")
        assertNotNull(GenerationExecutor.execute(project, request(BuiltInTemplates.ONION).copy(reuseExisting = false)).error)
        assertEquals(setOf("view", "presentation"), tree())
    }

    fun testDeletedDestinationIsReported() {
        val request = GenerationRequest(template(BuiltInTemplates.MVC), folder("gone"))
        com.intellij.openapi.application.runWriteAction { request.destination.delete(this) }
        assertNotNull(GenerationExecutor.execute(project, request).error)
    }

    fun testFolderOutsideTheProjectIsRejected() {
        val outside = outsideFolder()
        assertNotNull(Destination.problem(project, outside))
        assertNull(Destination.problem(project, root))
        assertNotNull(GenerationExecutor.execute(project, GenerationRequest(template(BuiltInTemplates.MVC), outside)).error)
        assertEmpty(outside.children)
    }

    fun testGitkeep() {
        val result = GenerationExecutor.execute(project, request(BuiltInTemplates.MVC).copy(gitkeep = true))
        assertEquals(3, result.createdFolders)
        assertTrue(tree().contains("model/.gitkeep"))
    }

    fun testUndoIsNamedAndRemovesTheStructure() {
        folder("model")
        GenerationExecutor.execute(project, request(BuiltInTemplates.MVC))
        val undo = UndoManager.getInstance(project)
        assertTrue(undo.isUndoAvailable(null))
        assertTrue(undo.getUndoActionNameAndDescription(null).first.contains("Generate MVC"))
        TestDialogManager.setTestDialog(TestDialog.OK)
        try {
            undo.undo(null)
        } finally {
            TestDialogManager.setTestDialog(TestDialog.DEFAULT)
        }
        VfsUtil.markDirtyAndRefresh(false, true, true, root)
        assertEquals(setOf("model"), tree())
    }
}
