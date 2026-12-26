package com.github.palmerovicdev.structura.settings

import com.github.palmerovicdev.structura.StructuraBundle.message
import com.github.palmerovicdev.structura.template.FolderNames
import com.github.palmerovicdev.structura.template.FolderNode
import com.github.palmerovicdev.structura.template.TemplateFormatException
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
