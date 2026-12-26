package com.github.palmerovicdev.architecturegenerator.template

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message

class TemplateFormatException(message: String) : Exception(message)

/** Versioned JSON format shared by exported files, project files and stored templates. Input is untrusted. */
object TemplateJson {
    const val SCHEMA_VERSION = 1
    private const val MAX_DEPTH = 32
    private const val MAX_FOLDERS = 1000

    private val gson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

    fun write(templates: List<ArchitectureTemplate>): String {
        val root = JsonObject()
        root.addProperty("schemaVersion", SCHEMA_VERSION)
        root.add("templates", templates.toArray { template ->
            JsonObject().apply {
                addProperty("id", template.id)
                addProperty("name", template.name)
                addText("description", template.description)
                addProperty("icon", template.icon.name.lowercase())
                if (template.options.isNotEmpty()) {
                    add("options", template.options.toArray { option ->
                        JsonObject().apply {
                            addProperty("id", option.id)
                            addProperty("label", option.label)
                            addText("description", option.description)
                        }
                    })
                }
                add("folders", template.folders.toArray(::writeFolder))
            }
        })
        return gson.toJson(root) + "\n"
    }

    /** Parses and validates [text]. Nothing is returned unless every template is valid. */
    @Throws(TemplateFormatException::class)
    fun read(text: String, origin: TemplateOrigin): List<ArchitectureTemplate> {
        val root = try {
            JsonParser.parseString(text) as? JsonObject
        } catch (e: JsonParseException) {
            fail(message("template.error.json", e.message.orEmpty()))
        } ?: fail(message("template.error.json", ""))

        val version = root.get("schemaVersion")?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }?.asInt
            ?: fail(message("template.error.version.missing"))
        if (version > SCHEMA_VERSION) fail(message("template.error.version.newer", version))
        if (version < 1) fail(message("template.error.version.missing"))

        val templates = root.objects("templates").map { readTemplate(it, origin) }
        templates.groupBy { it.id }.values.firstOrNull { it.size > 1 }
            ?.let { fail(message("template.error.duplicate.id", it.first().id)) }
        return templates
    }

    /**
     * Text of a file that has [template] in addition to the templates it already had in [existing].
     * A template with the same id is replaced. Fails, so that nothing is lost, when [existing] cannot be read.
     */
    @Throws(TemplateFormatException::class)
    fun addTo(existing: String?, template: ArchitectureTemplate): String {
        val current = existing?.takeIf(String::isNotBlank)?.let { read(it, template.origin) }.orEmpty()
        return write(if (current.any { it.id == template.id }) current.map { if (it.id == template.id) template else it } else current + template)
    }

    /** Returns the first problem of [template], or null when it can be saved and generated. */
    fun validate(template: ArchitectureTemplate): String? {
        if (template.id.isBlank()) return message("template.error.id")
        if (template.name.isBlank()) return message("template.error.name")
        if (template.folders.isEmpty()) return message("template.error.empty")
        val optionIds = template.options.map { it.id }
        if (!optionIds.all(TemplateOption::isValidId) || optionIds.toSet().size != optionIds.size) return message("template.error.options")
        var count = 0

        fun check(siblings: List<FolderNode>, path: String, depth: Int): String? {
            if (depth > MAX_DEPTH) return message("template.error.depth", MAX_DEPTH)
            for ((index, folder) in siblings.withIndex()) {
                if (++count > MAX_FOLDERS) return message("template.error.count", MAX_FOLDERS)
                FolderNames.validate(folder.name)?.let { return message("template.error.folder", path + folder.name, it) }
                folder.formerName?.let(FolderNames::validate)?.let { return message("template.error.folder", path + folder.name, it) }
                listOfNotNull(folder.onlyIf, folder.unless).firstOrNull { it !in optionIds }
                    ?.let { return message("template.error.unknown.option", path + folder.name, it) }
                val twin = siblings.take(index).firstOrNull { it.name.equals(folder.name, ignoreCase = true) && canCoexist(it, folder) }
                if (twin != null) return message("template.error.duplicate.folder", path + folder.name)
                check(folder.children, "$path${folder.name}/", depth + 1)?.let { return it }
            }
            return null
        }
        return check(template.folders, "", 1)
    }

    /** Two folders with the same name are fine only when a single option makes them exclusive. */
    private fun canCoexist(a: FolderNode, b: FolderNode): Boolean =
        !(a.onlyIf != null && a.onlyIf == b.unless) && !(a.unless != null && a.unless == b.onlyIf)

    private fun writeFolder(folder: FolderNode): JsonObject = JsonObject().apply {
        addProperty("name", folder.name)
        addText("onlyIf", folder.onlyIf.orEmpty())
        addText("unless", folder.unless.orEmpty())
        addText("formerName", folder.formerName.orEmpty())
        if (folder.children.isNotEmpty()) add("children", folder.children.toArray(::writeFolder))
    }

    private fun readTemplate(json: JsonObject, origin: TemplateOrigin): ArchitectureTemplate {
        val template = ArchitectureTemplate(
            id = json.text("id"),
            name = json.text("name").trim(),
            description = json.text("description"),
            icon = TemplateIcon.entries.firstOrNull { it.name.equals(json.text("icon"), ignoreCase = true) } ?: TemplateIcon.FOLDERS,
            options = json.objects("options").map { TemplateOption(it.text("id"), it.text("label").ifBlank { it.text("id") }, it.text("description")) },
            folders = json.objects("folders").map { readFolder(it, 1) },
            origin = origin,
        )
        validate(template)?.let { fail(message("template.error.in", template.name.ifBlank { template.id }, it)) }
        return template
    }

    private fun readFolder(json: JsonObject, depth: Int): FolderNode {
        if (depth > MAX_DEPTH) fail(message("template.error.depth", MAX_DEPTH))
        return FolderNode(
            name = json.text("name"),
            children = json.objects("children").map { readFolder(it, depth + 1) },
            onlyIf = json.text("onlyIf").ifEmpty { null },
            unless = json.text("unless").ifEmpty { null },
            formerName = json.text("formerName").ifEmpty { null },
        )
    }

    private fun JsonObject.addText(key: String, value: String) {
        if (value.isNotEmpty()) addProperty(key, value)
    }

    private fun <T> List<T>.toArray(write: (T) -> JsonElement) = JsonArray().also { array -> forEach { array.add(write(it)) } }

    private fun JsonObject.text(key: String): String {
        val value = get(key) ?: return ""
        if (!value.isJsonPrimitive || !value.asJsonPrimitive.isString) fail(message("template.error.type", key))
        return value.asString
    }

    private fun JsonObject.objects(key: String): List<JsonObject> {
        val value = get(key) ?: return emptyList()
        if (value !is JsonArray || value.any { it !is JsonObject }) fail(message("template.error.type", key))
        return value.map { it as JsonObject }
    }

    private fun fail(message: String): Nothing = throw TemplateFormatException(message)
}
