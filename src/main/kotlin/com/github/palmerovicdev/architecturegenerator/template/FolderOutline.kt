package com.github.palmerovicdev.architecturegenerator.template

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message

/**
 * Text form of a folder tree used by the template editor: one folder per line, indentation is nesting.
 * A folder that depends on an option ends with `[if option]` or `[unless option]`.
 */
object FolderOutline {
    private const val INDENT = 2
    private const val TAB_WIDTH = 2
    private val CONDITION = Regex("""^(.*?)\s*\[(if|unless)\s+([^\]\s]+)]$""")

    fun write(folders: List<FolderNode>): String = buildString { write(folders, 0) }.trimEnd('\n')

    private fun StringBuilder.write(folders: List<FolderNode>, depth: Int) {
        for (folder in folders) {
            append(" ".repeat(depth * INDENT)).append(folder.name)
            folder.onlyIf?.let { append(" [if ").append(it).append(']') }
            folder.unless?.let { append(" [unless ").append(it).append(']') }
            append('\n')
            write(folder.children, depth + 1)
        }
    }

    /** Parses [text]; throws [TemplateFormatException] when a line is indented to a level that does not exist. */
    @Throws(TemplateFormatException::class)
    fun read(text: String): List<FolderNode> {
        class Draft(val indent: Int, val node: FolderNode, val children: MutableList<Draft> = mutableListOf()) {
            fun build(): FolderNode = node.copy(children = children.map { it.build() })
        }

        val roots = mutableListOf<Draft>()
        val open = ArrayDeque<Draft>()
        text.lines().forEachIndexed { index, raw ->
            if (raw.isBlank()) return@forEachIndexed
            val line = raw.replace("\t", " ".repeat(TAB_WIDTH))
            val indent = line.length - line.trimStart().length
            var closed: Draft? = null
            while (open.isNotEmpty() && open.last().indent >= indent) closed = open.removeLast()
            val expected = closed?.indent
            if ((expected != null && expected != indent) || (open.isEmpty() && expected == null && indent != 0)) {
                throw TemplateFormatException(message("outline.error.indent", index + 1))
            }
            val draft = Draft(indent, parseLine(line.trim()))
            (open.lastOrNull()?.children ?: roots).add(draft)
            open.addLast(draft)
        }
        return roots.map { it.build() }
    }

    private fun parseLine(line: String): FolderNode {
        val match = CONDITION.find(line)
        val name = (match?.groupValues?.get(1) ?: line).removeSuffix("/")
        val option = match?.groupValues?.get(3)
        return when (match?.groupValues?.get(2)) {
            "if" -> FolderNode(name, onlyIf = option)
            "unless" -> FolderNode(name, unless = option)
            else -> FolderNode(name)
        }
    }
}
