package com.github.palmerovicdev.architecturegenerator.settings

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message
import com.github.palmerovicdev.architecturegenerator.template.FolderNames
import com.github.palmerovicdev.architecturegenerator.template.FolderNode
import com.github.palmerovicdev.architecturegenerator.template.TemplateFormatException
import com.intellij.openapi.vfs.VFileProperty
import com.intellij.openapi.vfs.VirtualFile

/** Reads the folder structure below a folder. Files, hidden folders and symbolic links are ignored. */
object FolderScanner {
    private const val MAX_DEPTH = 12
    private const val MAX_FOLDERS = 500

    @Throws(TemplateFormatException::class)
    fun scan(folder: VirtualFile): List<FolderNode> {
        var count = 0
        fun visit(parent: VirtualFile, depth: Int): List<FolderNode> = parent.children
            .filter { it.isDirectory && !it.name.startsWith('.') && !it.`is`(VFileProperty.SYMLINK) && FolderNames.validate(it.name) == null }
            .sortedBy { it.name }
            .map {
                if (++count > MAX_FOLDERS || depth > MAX_DEPTH) throw TemplateFormatException(message("scan.error.size", MAX_FOLDERS, MAX_DEPTH))
                FolderNode(it.name, visit(it, depth + 1))
            }
        return visit(folder, 1).ifEmpty { throw TemplateFormatException(message("scan.error.empty")) }
    }
}
