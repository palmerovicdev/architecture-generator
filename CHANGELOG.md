<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# architecture-generator Changelog

## [Unreleased]

### Added

- One dialog for all architectures, with a preview of new folders, existing ones and conflicts.
- Uncheck folders in the preview to leave them out.
- Settings in **Tools | Architecture Generator**.
- Edit any architecture, including the built-in ones, and reset those to the original.
- Template editor with a folder tree and text, always in sync, and options that folders can depend on.
- Your own templates: duplicate, create from a folder, import and export.
- Templates shared by a team in `.architecture-templates.json`.
- Optional `.gitkeep` files, so that Git keeps empty folders.
- The **New Architecture…** action, available from Find Action.
- Icons for light and dark themes.

### Changed

- Requires an IDE based on the IntelliJ Platform 2026.3 or later.
- The menu is now **New | Architecture**. Shortcuts assigned to the previous actions still work.
- Existing folders are reused and completed. Before, their contents were skipped.
- Spring, Onion and MVC also show the dialog and accept a root folder. The old behavior is available in the settings.
- The Spring folder `middelware` is now `middleware`. Existing folders are not renamed.

### Fixed

- Hexagonal could use a folder or file with a similar name, such as `application.yml`.
- Flutter with split data sources created nothing when `data` already existed.
- Folder names are validated before anything is created.
- One notification reports the result, instead of one for each problem.
- Undo now shows what it will revert.

## [1.0.9] - 2024-08-13
- Add compatibility with IntelliJ IDEA 2024.2

## [1.0.8] - 2024-04-10
- Add compatibility with IntelliJ IDEA 2024.1

## [1.0.7] - 2024-01-07

### Fixed
- Fixed the bug that caused folders with dots in their name to be generated in the hexagonal architecture

### Added
- Added MVVM architecture with features creation

## [1.0.6] - 2023-12-29

### Fixed

- Fixed bug that caused the dialog to display incorrectly in the flutter and hexagonal plugin.

## [1.0.5] - 2023-12-29

### Added

- Add flutter generator based on  [Tyxz](https://github.com/Tyxz/clean_architecture_plugin).
- Initial scaffold created from [IntelliJ Platform Plugin Template](https://github.com/JetBrains/intellij-platform-plugin-template)
- Add spring, hexagonal, onion, mvc generator based on  [Tyxz](https://github.com/Tyxz/clean_architecture_plugin).

### Improved

- Improve project documentation.

### Fixed

- Fix flutter generator bug to show the dialog.
- Fix hexagonal generator's bug to show the dialog.
- Fix flutter generator bug when the checkbox is unchecked.
