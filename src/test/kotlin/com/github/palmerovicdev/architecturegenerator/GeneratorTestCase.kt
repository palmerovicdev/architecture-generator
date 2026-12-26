package com.github.palmerovicdev.architecturegenerator

import com.github.palmerovicdev.architecturegenerator.plan.GenerationRequest
import com.github.palmerovicdev.architecturegenerator.settings.GeneratorProjectSettings
import com.github.palmerovicdev.architecturegenerator.settings.GeneratorSettings
import com.github.palmerovicdev.architecturegenerator.template.BuiltInTemplates
import com.intellij.openapi.application.runWriteAction
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.testFramework.HeavyPlatformTestCase
import java.nio.file.Files

/** Real project on disk, with default settings before and after each test. */
abstract class GeneratorTestCase : HeavyPlatformTestCase() {
    protected lateinit var root: VirtualFile

    override fun setUp() {
        super.setUp()
        resetSettings()
        val base = project.guessProjectDir() ?: VfsUtil.createDirectories(project.basePath!!)
        root = runWriteAction { base.createChildDirectory(this, "src") }
    }

    override fun tearDown() {
        try {
            resetSettings()
        } catch (e: Throwable) {
            addSuppressedException(e)
        } finally {
            super.tearDown()
        }
    }

    private fun resetSettings() {
        GeneratorSettings.getInstance().loadState(GeneratorSettings.Preferences())
        GeneratorProjectSettings.getInstance(project).loadState(GeneratorProjectSettings.Preferences())
    }

    protected fun template(id: String) = BuiltInTemplates.all.single { it.id == id }
    protected fun request(id: String, name: String = "") = GenerationRequest(template(id), root, name)
    protected fun folder(name: String, parent: VirtualFile = root): VirtualFile = runWriteAction { parent.createChildDirectory(this, name) }
    protected fun file(name: String, text: String = "", parent: VirtualFile = root): VirtualFile =
        runWriteAction { parent.createChildData(this, name).also { VfsUtil.saveText(it, text) } }

    /** A folder that no project contains. */
    protected fun outsideFolder(): VirtualFile {
        val path = Files.createTempDirectory("outside")
        Disposer.register(testRootDisposable) { path.toFile().deleteRecursively() }
        return LocalFileSystem.getInstance().refreshAndFindFileByNioFile(path)!!
    }

    protected fun tree(): Set<String> = buildSet {
        VfsUtilCore.iterateChildrenRecursively(root, null) { file ->
            if (file != root) add(VfsUtilCore.getRelativePath(file, root)!!)
            true
        }
    }
}
