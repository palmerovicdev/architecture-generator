package com.github.palmerovicdev.architecturegenerator.template

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The generated structures are a public contract: these trees match version 1.0.9, except for "middleware". */
class BuiltInTemplatesTest {
    private fun paths(id: String, vararg options: String): Set<String> {
        val result = sortedSetOf<String>()
        fun visit(folder: FolderNode, prefix: String) {
            result += prefix + folder.name
            folder.children.forEach { visit(it, "$prefix${folder.name}/") }
        }
        BuiltInTemplates.all.single { it.id == id }.foldersFor(options.toSet()).forEach { visit(it, "") }
        return result
    }

    private fun assertPaths(actual: Set<String>, vararg expected: String) =
        assertEquals(expected.flatMap { it.split(' ') }.toSortedSet(), actual)

    private val flutterCommon = "domain domain/repositories domain/use_cases domain/entities " +
        "presentation presentation/manager presentation/pages presentation/widgets data data/repositories"

    @Test
    fun flutter() = assertPaths(paths("flutter"), flutterCommon, "data/data_sources data/models")

    @Test
    fun flutterWithSplitSources() = assertPaths(
        paths("flutter", "split"), flutterCommon,
        "data/local data/local/models data/local/data_sources data/remote data/remote/models data/remote/data_sources",
    )

    @Test
    fun spring() = assertPaths(
        paths("spring"),
        "config middleware controller repository model model/entity model/request model/response service util core core/enum core/common",
    )

    @Test
    fun hexagonal() = assertPaths(
        paths("hexagonal"),
        "infrastructure infrastructure/repository infrastructure/entity infrastructure/mapper",
        "infrastructure/adapter infrastructure/adapter/input infrastructure/adapter/output",
        "application application/service application/port application/port/input application/port/output",
        "domain domain/model common common/enum common/interface",
    )

    @Test
    fun onion() = assertPaths(
        paths("onion"),
        "presentation persistence infrastructure application-services application-services/domain-services application-services/domain-models",
    )

    @Test
    fun mvc() = assertPaths(paths("mvc"), "model view controller")

    @Test
    fun mvvm() = assertPaths(paths("mvvm"), "model model/data model/interface model/repository view view/adapter viewModel")

    @Test
    fun allAreValid() = BuiltInTemplates.all.forEach { assertNull(it.id, TemplateJson.validate(it)) }
}
