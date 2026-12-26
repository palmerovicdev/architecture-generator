package com.github.palmerovicdev.architecturegenerator.settings

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message
import com.github.palmerovicdev.architecturegenerator.template.ArchitectureTemplate
import com.github.palmerovicdev.architecturegenerator.template.BuiltInTemplates
import com.github.palmerovicdev.architecturegenerator.template.TemplateFormatException
import com.github.palmerovicdev.architecturegenerator.template.TemplateJson
import com.github.palmerovicdev.architecturegenerator.template.TemplateOrigin
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import java.io.IOException

/** All templates available in a project: built-in ones, the user's and those of the project file. */
class TemplateCatalog private constructor(val templates: List<ArchitectureTemplate>, val problems: List<String>) {
    val visible: List<ArchitectureTemplate>
        get() = templates.filter { it.id !in GeneratorSettings.getInstance().state.hiddenTemplates }

    fun find(id: String?): ArchitectureTemplate? = templates.firstOrNull { it.id == id }

    /** Template to preselect; unknown or deleted ids fall back to the first one. */
    fun preferred(): ArchitectureTemplate {
        val state = GeneratorSettings.getInstance().state
        return find(state.defaultTemplate) ?: find(state.lastTemplate) ?: visible.firstOrNull() ?: templates.first()
    }

    companion object {
        const val PROJECT_FILE = ".architecture-templates.json"
        private const val PROJECT_ID_PREFIX = "project:"
        private const val MAX_FILE_SIZE = 1024 * 1024

        fun load(project: Project): TemplateCatalog {
            val problems = mutableListOf<String>()
            fun attempt(source: String, read: () -> List<ArchitectureTemplate>): List<ArchitectureTemplate> = try {
                read()
            } catch (e: TemplateFormatException) {
                problems += message("catalog.problem", source, e.message.orEmpty())
                emptyList()
            } catch (e: IOException) {
                logger<TemplateCatalog>().warn("Could not read templates from $source", e)
                problems += message("catalog.problem", source, e.localizedMessage.orEmpty())
                emptyList()
            }

            val stored = attempt(message("catalog.source.user")) { GeneratorSettings.getInstance().readUserTemplates() }
            val templates = BuiltInTemplates.all.map { original ->
                stored.firstOrNull { it.id == original.id }?.copy(origin = TemplateOrigin.BUILT_IN) ?: original
            } +
                stored.filter { BuiltInTemplates.find(it.id) == null } +
                attempt(PROJECT_FILE) { readProjectTemplates(project) }
            return TemplateCatalog(sort(templates, GeneratorSettings.getInstance().state.templateOrder), problems)
        }

        fun sort(templates: List<ArchitectureTemplate>, order: List<String>): List<ArchitectureTemplate> =
            templates.sortedBy { template -> order.indexOf(template.id).let { if (it < 0) Int.MAX_VALUE else it } }

        /** Reads a template file chosen by the user or found in a project. Its content is only parsed, never run. */
        @Throws(TemplateFormatException::class, IOException::class)
        fun readFile(file: VirtualFile, origin: TemplateOrigin): List<ArchitectureTemplate> {
            if (file.length > MAX_FILE_SIZE) throw TemplateFormatException(message("template.error.size"))
            return TemplateJson.read(VfsUtilCore.loadText(file), origin)
        }

        /** Saves one edited template where it belongs, without touching the others. */
        @Throws(TemplateFormatException::class, IOException::class)
        fun save(project: Project, template: ArchitectureTemplate) {
            fun List<ArchitectureTemplate>.with(new: ArchitectureTemplate) =
                if (any { it.id == new.id }) map { if (it.id == new.id) new else it } else this + new

            if (template.origin == TemplateOrigin.PROJECT) {
                writeProjectTemplates(project, readProjectTemplates(project).with(template))
            } else {
                val settings = GeneratorSettings.getInstance()
                val others = settings.readUserTemplates().filter { it.id != template.id }
                settings.writeUserTemplates(others + template)
            }
        }

        /** Replaces the templates of the project file, creating it when needed. */
        @Throws(IOException::class)
        fun writeProjectTemplates(project: Project, templates: List<ArchitectureTemplate>) {
            val text = TemplateJson.write(templates.map { it.copy(id = it.id.removePrefix(PROJECT_ID_PREFIX)) })
            val root = project.guessProjectDir() ?: throw IOException(message("destination.error.missing"))
            WriteCommandAction.writeCommandAction(project)
                .withName(message("command.templates"))
                .run<IOException> {
                    VfsUtil.saveText(root.findChild(PROJECT_FILE) ?: root.createChildData(this, PROJECT_FILE), text)
                }
        }

        @Throws(TemplateFormatException::class, IOException::class)
        private fun readProjectTemplates(project: Project): List<ArchitectureTemplate> {
            val file = project.guessProjectDir()?.findChild(PROJECT_FILE)?.takeIf { !it.isDirectory } ?: return emptyList()
            // Prefixed ids: a project file can never replace a built-in or user template.
            return readFile(file, TemplateOrigin.PROJECT).map { it.copy(id = PROJECT_ID_PREFIX + it.id) }
        }
    }
}
