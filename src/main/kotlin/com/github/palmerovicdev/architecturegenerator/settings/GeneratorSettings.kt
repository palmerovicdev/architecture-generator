package com.github.palmerovicdev.architecturegenerator.settings

import com.github.palmerovicdev.architecturegenerator.template.ArchitectureTemplate
import com.github.palmerovicdev.architecturegenerator.template.NameStyle
import com.github.palmerovicdev.architecturegenerator.template.TemplateFormatException
import com.github.palmerovicdev.architecturegenerator.template.TemplateJson
import com.github.palmerovicdev.architecturegenerator.template.TemplateOrigin
import com.intellij.openapi.components.BaseState
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.SimplePersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project

/** Preferences shared by all projects, including the user's own templates. */
@Service(Service.Level.APP)
@State(name = "ArchitectureGeneratorSettings", storages = [Storage("architecture-generator.xml")])
class GeneratorSettings : SimplePersistentStateComponent<GeneratorSettings.Preferences>(Preferences()) {
    class Preferences : BaseState() {
        /** Template preselected by "New Architecture"; null means the last one used. */
        var defaultTemplate by string()
        var lastTemplate by string()
        var reuseExisting by property(true)
        var skipDialog by property(false)
        var selectResult by property(true)
        var hiddenTemplates by stringSet()
        var templateOrder by list<String>()

        /** Templates in the same versioned JSON used by exported files. */
        var userTemplates by string()
    }

    /** Fails when the stored data is damaged or was written by a newer plugin version; it is then left untouched. */
    @Throws(TemplateFormatException::class)
    fun readUserTemplates(): List<ArchitectureTemplate> =
        state.userTemplates?.takeIf(String::isNotBlank)?.let { TemplateJson.read(it, TemplateOrigin.USER) }.orEmpty()

    fun writeUserTemplates(templates: List<ArchitectureTemplate>) {
        state.userTemplates = if (templates.isEmpty()) null else TemplateJson.write(templates)
    }

    companion object {
        fun getInstance(): GeneratorSettings = service()
    }
}

/** Preferences that belong to one project; stored in .idea, so a team can share them. */
@Service(Service.Level.PROJECT)
@State(name = "ArchitectureGeneratorProjectSettings", storages = [Storage("architecture-generator.xml")])
class GeneratorProjectSettings : SimplePersistentStateComponent<GeneratorProjectSettings.Preferences>(Preferences()) {
    class Preferences : BaseState() {
        var gitkeep by property(false)
        var nameStyle by enum(NameStyle.FREE)

        /** Enabled template options as "templateId:optionId". */
        var enabledOptions by stringSet()
    }

    fun enabledOptions(template: ArchitectureTemplate): Set<String> =
        template.options.map { it.id }.filterTo(mutableSetOf()) { "${template.id}:$it" in state.enabledOptions }

    fun setOption(templateId: String, optionId: String, enabled: Boolean) {
        val key = "$templateId:$optionId"
        state.enabledOptions = state.enabledOptions.toMutableSet().apply { if (enabled) add(key) else remove(key) }
    }

    companion object {
        fun getInstance(project: Project): GeneratorProjectSettings = project.service()
    }
}
