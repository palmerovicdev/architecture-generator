package com.github.palmerovicdev.architecturegenerator.template

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message

object FolderNames {
    private const val MAX_LENGTH = 255
    private const val FORBIDDEN = "<>:\"|?*"
    private val WINDOWS_RESERVED = setOf("CON", "PRN", "AUX", "NUL") + (1..9).flatMap { listOf("COM$it", "LPT$it") }

    /**
     * Returns why [name] cannot be a single folder name, or null when it is valid.
     * The strictest rules of every OS apply, because projects are shared between machines.
     */
    fun validate(name: String): String? = when {
        name.isBlank() -> message("name.error.blank")
        name == "." || name == ".." -> message("name.error.relative", name)
        name.any { it == '/' || it == '\\' } -> message("name.error.separator")
        name != name.trim() -> message("name.error.spaces")
        name.endsWith('.') -> message("name.error.trailing.dot")
        name.any { it in FORBIDDEN || it.isISOControl() } -> message("name.error.characters", FORBIDDEN)
        name.substringBefore('.').uppercase() in WINDOWS_RESERVED -> message("name.error.reserved", name)
        name.toByteArray().size > MAX_LENGTH -> message("name.error.length")
        else -> null
    }
}

enum class NameStyle(val displayName: String) {
    FREE("As typed"),
    SNAKE("snake_case"),
    KEBAB("kebab-case"),
    CAMEL("camelCase");

    fun apply(name: String): String {
        if (this == FREE) return name
        // Path-like input is left as is, so that validation reports it instead of hiding it.
        if (name.any { it == '/' || it == '\\' } || name.all { it == '.' }) return name
        val words = name
            .replace(Regex("(\\p{Ll}|\\d)(\\p{Lu})"), "$1 $2")
            .split(' ', '_', '-')
            .filter(String::isNotEmpty)
            .map(String::lowercase)
        return when (this) {
            SNAKE -> words.joinToString("_")
            KEBAB -> words.joinToString("-")
            else -> words.mapIndexed { i, word -> if (i == 0) word else word.replaceFirstChar(Char::uppercase) }.joinToString("")
        }
    }

    override fun toString(): String = displayName
}
