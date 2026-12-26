package com.github.palmerovicdev.architecturegenerator.template

object BuiltInTemplates {
    const val FLUTTER = "flutter"
    const val SPRING = "spring"
    const val HEXAGONAL = "hexagonal"
    const val ONION = "onion"
    const val MVC = "mvc"
    const val MVVM = "mvvm"
    const val SPLIT_SOURCES = "split"

    val all: List<ArchitectureTemplate> = listOf(
        builtIn(
            FLUTTER, "Clean Architecture (Flutter)", "Data, domain and presentation layers for a feature", TemplateIcon.LAYERS,
            dir(
                "data",
                dir("repositories"),
                dir("data_sources").copy(unless = SPLIT_SOURCES),
                dir("models").copy(unless = SPLIT_SOURCES),
                dir("local", dir("models"), dir("data_sources")).copy(onlyIf = SPLIT_SOURCES),
                dir("remote", dir("models"), dir("data_sources")).copy(onlyIf = SPLIT_SOURCES),
            ),
            dir("domain", dir("repositories"), dir("use_cases"), dir("entities")),
            dir("presentation", dir("manager"), dir("pages"), dir("widgets")),
        ).copy(
            options = listOf(
                TemplateOption(
                    SPLIT_SOURCES,
                    "Split data sources into local and remote",
                    "Creates data/local and data/remote, each with its own models and data_sources",
                ),
            ),
        ),
        builtIn(
            SPRING, "Clean Architecture (Spring)", "Controllers, services, repositories and models", TemplateIcon.LEAF,
            dir("config"),
            dir("middleware").copy(formerName = "middelware"),
            dir("controller"),
            dir("repository"),
            dir("model", dir("entity"), dir("request"), dir("response")),
            dir("service"),
            dir("util"),
            dir("core", dir("enum"), dir("common")),
        ),
        builtIn(
            HEXAGONAL, "Hexagonal", "Ports and adapters around the domain", TemplateIcon.HEXAGON,
            dir(
                "infrastructure",
                dir("repository"), dir("entity"), dir("mapper"),
                dir("adapter", dir("input"), dir("output")),
            ),
            dir("application", dir("service"), dir("port", dir("input"), dir("output"))),
            dir("domain", dir("model")),
            dir("common", dir("enum"), dir("interface")),
        ),
        builtIn(
            ONION, "Onion", "Domain and application services wrapped by outer layers", TemplateIcon.ONION,
            dir("presentation"),
            dir("persistence"),
            dir("infrastructure"),
            dir("application-services", dir("domain-services"), dir("domain-models")),
        ),
        builtIn(
            MVC, "MVC", "Model, view and controller", TemplateIcon.TRIANGLE,
            dir("model"), dir("view"), dir("controller"),
        ),
        builtIn(
            MVVM, "MVVM", "Model, view and view model", TemplateIcon.BINDING,
            dir("model", dir("data"), dir("interface"), dir("repository")),
            dir("view", dir("adapter")),
            dir("viewModel"),
        ),
    )

    /** The template as shipped, whatever the user changed. */
    fun find(id: String): ArchitectureTemplate? = all.firstOrNull { it.id == id }

    fun isModified(template: ArchitectureTemplate): Boolean =
        template.origin == TemplateOrigin.BUILT_IN && template != find(template.id)

    private fun dir(name: String, vararg children: FolderNode) = FolderNode(name, children.toList())

    private fun builtIn(id: String, name: String, description: String, icon: TemplateIcon, vararg folders: FolderNode) =
        ArchitectureTemplate(id, name, description, icon, folders.toList(), origin = TemplateOrigin.BUILT_IN)
}
