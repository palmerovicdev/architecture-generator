package com.github.palmerovicdev.architecturegenerator.plan

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.actionSystem.LangDataKeys
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile

/** Decides where to generate, the same way for every action. */
object Destination {
    /** The selected folder, or the folder of the selected file. */
    fun from(context: DataContext): VirtualFile? {
        val selected = CommonDataKeys.VIRTUAL_FILE.getData(context)
            ?: LangDataKeys.IDE_VIEW.getData(context)?.directories?.firstOrNull()?.virtualFile
            ?: return null
        return if (selected.isDirectory) selected else selected.parent
    }

    /** Returns why nothing can be generated in [folder], or null when it is a valid destination. */
    fun problem(project: Project, folder: VirtualFile?): String? = when {
        folder == null || !folder.isValid || !folder.isDirectory -> message("destination.error.missing")
        folder.fileSystem.isReadOnly || !folder.isWritable -> message("destination.error.read.only")
        !isInProject(project, folder) -> message("destination.error.outside")
        else -> null
    }

    private fun isInProject(project: Project, folder: VirtualFile): Boolean {
        val root = project.guessProjectDir()
        if (root != null && VfsUtilCore.isAncestor(root, folder, false)) return true
        return runReadActionBlocking { ProjectFileIndex.getInstance(project).isInContent(folder) }
    }
}

class VirtualExistingFile(private val file: VirtualFile) : ExistingFile {
    override val isDirectory: Boolean get() = file.isDirectory
    override fun child(name: String): ExistingFile? = file.findChild(name)?.let(::VirtualExistingFile)
}
