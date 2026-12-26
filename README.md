# Structura

<!-- Plugin description -->
Create the folder structure of an architecture in a few seconds, and see exactly what will be created before anything is written.

- **Six architectures included:** Clean Architecture for Flutter and Spring, Hexagonal, Onion, MVC and MVVM.
- **Preview:** new folders, existing ones and conflicts are shown in a tree. Uncheck the ones you do not want.
- **Safe:** existing files are never changed, incomplete structures can be completed, and the whole operation can be undone.
- **Your own templates:** start from an included one, from an existing folder or from scratch.
- **Made for teams:** keep templates in a file of the project and share them with Git.

Inspired by the [Clean Architecture plugin](https://github.com/Tyxz/clean_architecture_plugin) by Tyxz.
<!-- Plugin description end -->

![IntelliJ IDEA after creating a hexagonal architecture in the orders folder: 13 folders created and 5 reused](docs/marketplace/01-architecture-in-seconds.png)

## Requirements

An IDE based on the IntelliJ Platform 2026.3 (build 263) or later.

## Install

- From the IDE: **Settings | Plugins | Marketplace**, search for *Structura*.
- From a ZIP: **Settings | Plugins | ⚙ | Install Plugin from Disk…**

### Coming from Architecture Generator

Structura replaces the Architecture Generator plugin. They are separate plugins: install Structura, uninstall the old one, and assign your shortcuts again.

## Use

1. Right-click a folder and choose **New | Architecture**, then an architecture. You can also run **New Architecture…** from Find Action and assign a shortcut to it.
2. Optionally enter a root folder, for example the name of a feature. Leave it empty to create the folders directly in the selected location.
3. Check the preview and click **Create**.

When a folder already exists, only what is missing is added to it. Clear **Reuse existing folders** to stop instead. If a file has the name of a folder, rename it or uncheck that folder.

![The New Architecture dialog: a tree that marks each folder as new, exists or skipped](docs/marketplace/02-see-it-before-it-exists.png)

## Included architectures

![The New Architecture menu, with the six included architectures and one from the project](docs/marketplace/04-six-architectures-included.png)

<details><summary>Clean Architecture (Flutter)</summary>

```text
data/            data_sources, models, repositories
domain/          entities, repositories, use_cases
presentation/    manager, pages, widgets
```

With **Split data sources into local and remote**:

```text
data/            repositories
data/local/      data_sources, models
data/remote/     data_sources, models
```
</details>

<details><summary>Clean Architecture (Spring)</summary>

```text
config/
controller/
core/            common, enum
middleware/
model/           entity, request, response
repository/
service/
util/
```
</details>

<details><summary>Hexagonal</summary>

```text
application/     service
application/port/              input, output
common/          enum, interface
domain/          model
infrastructure/  entity, mapper, repository
infrastructure/adapter/        input, output
```
</details>

<details><summary>Onion</summary>

```text
application-services/   domain-models, domain-services
infrastructure/
persistence/
presentation/
```
</details>

<details><summary>MVC</summary>

```text
controller/
model/
view/
```
</details>

<details><summary>MVVM</summary>

```text
model/           data, interface, repository
view/            adapter
viewModel/
```
</details>

## Settings

**Settings | Tools | Structura**

| Setting | Scope |
|---|---|
| Initial architecture, reuse of existing folders, skipping the dialog, selecting the result | All projects |
| Root folder name style, `.gitkeep` in empty folders, split Flutter data sources | This project, stored in `.idea/structura.xml` |
| Templates: visibility and order in the menu, your own templates and your changes to the included ones | All projects |

![The settings page, with general options, project options and the list of templates](docs/marketplace/05-make-it-yours.png)

## Templates

![The template editor: the folders as a tree and as text, and the options below](docs/marketplace/03-edit-every-architecture.png)

Every template can be edited, including the built-in ones: use **Edit…** in the dialog or in the settings. **Reset to Original** in the settings restores a built-in template.

The editor shows the folders as a tree and as text. In the tree, rename folders in place, drag them to move them, and choose which ones depend on an option. In the text, write one folder per line and indent it to nest it:

```text
api
  controller
  dto
domain
```

To share templates with your team, export them to `.structura.json` in the project folder and commit that file. Everyone who opens the project will see them.

```json
{
  "schemaVersion": 1,
  "templates": [
    {
      "id": "vertical-slice",
      "name": "Vertical Slice",
      "options": [{ "id": "tests", "label": "Add a tests folder" }],
      "folders": [
        { "name": "api", "children": [{ "name": "dto" }] },
        { "name": "domain" },
        { "name": "tests", "onlyIf": "tests" }
      ]
    }
  ]
}
```

![A project template file next to the dialog that uses it](docs/marketplace/06-share-with-your-team.png)

Template files can only describe folders. Paths such as `..` or `/tmp` are rejected.

## Development

Local builds use an IntelliJ IDEA that is already installed and never download one. Create `local.properties`, which Git ignores:

```properties
localIdePath=/Applications/IntelliJ IDEA.app
```

A JDK 25 is needed. The runtime bundled with the IDE works:

```bash
export JAVA_HOME="/Applications/IntelliJ IDEA.app/Contents/jbr/Contents/Home"
```

| Task | Purpose |
|---|---|
| `./gradlew test` | Run the tests |
| `./gradlew runIde` | Try the plugin in a separate instance of the IDE |
| `./gradlew buildPlugin` | Build the ZIP in `build/distributions` |
| `./gradlew verifyPlugin` | Check binary compatibility with the installed IDE |

In the release workflow, where `CI=true` and no path is set, the IDE version in `platformVersion` is downloaded.

There are no automatic checks on pull requests: run `./gradlew check verifyPlugin` before merging.

The first version of a new plugin must be uploaded by hand on [JetBrains Marketplace](https://plugins.jetbrains.com/plugin/add). For later ones, publish a GitHub release whose tag is the version. That runs `publishPlugin`, which needs the secrets `PUBLISH_TOKEN`, `CERTIFICATE_CHAIN`, `PRIVATE_KEY` and `PRIVATE_KEY_PASSWORD`. Versions such as `2.1.0-beta.1` go to the `beta` channel.

## License

[MIT](LICENSE)
