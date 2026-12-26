# Plan de modernización de Structura (antes Architecture Generator)

> El plugin se publica como **Structura 1.0.0**, una ficha nueva en Marketplace con id `com.github.palmerovicdev.structura`. Lo que este plan llama 2.0.0 es esa versión. El repositorio conserva su nombre. Cambian los ids de las acciones, el archivo de ajustes (`structura.xml`) y el de equipo (`.structura.json`), así que los atajos de Architecture Generator no se conservan.

Última revisión: 2026-12-25. Estado: **Fases 1 a 5 implementadas en la versión 2.0.0**, en la rama `feat/modernization-2.0`, sin publicar.

## Estado de la 2.0.0

| Comprobación | Resultado |
|---|---|
| Tests | 74, todos correctos |
| Verificador contra IU-263.9005.84 | Compatible, sin avisos |
| ZIP | `build/distributions/structura-1.0.0.zip` |
| Prueba en el IDE real | Menú, diálogo, generación, editor y ajustes funcionan en el IDE de prueba al hacer las capturas. **Falta** probar a mano arrastrar, renombrar, teclado, tema claro y lector de pantalla |
| CI en los PR | **Retirado** por decisión del usuario. GitHub no iniciaba los jobs: cuenta bloqueada por un problema de facturación |
| `release.yml` | **Sin ejecutar**; necesita que se resuelva la facturación de GitHub |

### Pendiente antes de publicar

1. Instalar el ZIP y probar a mano: seis plantillas, menú, ajustes, temas, teclado, lector de pantalla y zoom (incluye 3.13).
2. Confirmar D1: comprobar qué plataforma usa el Android Studio estable.
3. Resolver la facturación de GitHub y comprobar que los secretos de publicación siguen vigentes, o publicar desde el equipo.
4. M4: subir a Marketplace las seis diapositivas de `docs/marketplace/` (M2, hechas en el IDE real).
5. 1.12: el changelog está corregido, pero el borrador 1.0.9 sigue en GitHub. Hay que borrarlo a mano.
6. 1.16: Dependabot está agrupado; falta cerrar los PR antiguos.
7. Subir la primera versión a mano: Marketplace no admite crear un plugin nuevo con `publishPlugin`.
8. Decidir qué hacer con la ficha antigua (23431): avisar en ella del cambio u ocultarla.

### Cambios respecto a lo planificado

- Se entrega directamente la 2.0.0, sin una 1.1.0 previa (D7).
- El editor de plantillas (5.2) muestra un árbol editable y un texto con sangría, siempre sincronizados. También edita las opciones y las carpetas que dependen de ellas.
- Todas las plantillas son editables, también las incluidas (5.1). Los cambios se guardan en los ajustes del usuario con el mismo id, y se puede volver a la original. Una incluida sin cambios recibe las mejoras de versiones nuevas; una editada se queda como la dejó el usuario.
- Versiones fijadas: Gradle 9.5.0, IntelliJ Platform Gradle Plugin 2.18.1, Kotlin 2.4.20 y verificador 1.411. No son las últimas: ya estaban en la caché local y evitan descargas.
- La ruta del IDE va en `local.properties`, ignorado por Git (1.2).
- Generar sin diálogo usa la carpeta seleccionada, sin repetir el último nombre. Si hay algo que decidir, el diálogo aparece.
- Qodana y Kover se han retirado porque el CI no los usaba.
- `build.yml` se ha eliminado: no hay comprobaciones automáticas ni borrador de release (1.10 y Q2). Antes de fusionar se ejecuta `./gradlew check verifyPlugin` en local.

## Objetivo

Que Architecture Generator funcione en IntelliJ IDEA 2026.3.2 y versiones futuras, que genere estructuras de forma segura y previsible, y que se diferencie por sus **plantillas personalizables y compartibles en equipo**.

### Restricciones

- **No se descarga ni instala ningún IDE en la máquina local.** El desarrollo usa el IntelliJ ya instalado. Cualquier tarea de Gradle que pudiera resolver un IDE remoto debe fallar en local, no descargarlo.
- La prioridad es el IDE actual y los futuros. No se garantiza compatibilidad con versiones anteriores.
- No se sobrescribe ni se borra contenido del usuario de forma implícita.
- Cada entrega deja el plugin funcionando y se puede revisar por separado.

### Prioridades

- **P0**: sin esto no se puede publicar una versión útil.
- **P1**: necesario para la versión 2.0.
- **P2**: valor añadido posterior.

## Punto de partida

### Comprobado

| Hecho | Consecuencia |
|---|---|
| El IDE instalado es 2026.3.2, build 263.9005.84. La plataforma 262+ exige Java 25; el proyecto usa Java 17. | Hay que cambiar el toolchain. |
| El código actual compila sin errores contra las librerías de ese IDE, con su propio compilador de Kotlin y sin Gradle. | El bloqueo está en el build y en `untilBuild = 242.*`, no en APIs eliminadas. Compilar no demuestra que funcione en ejecución. |
| El build usa el plugin de Gradle 1.16.1 (línea obsoleta) y Gradle 8.5. La línea 2.x exige Gradle 9.0 o posterior y Java 17 para ejecutar Gradle. | Migración obligatoria, no una simple subida de versión. |
| En Marketplace la última versión pública es la **1.0.8, hasta `241.*`**. La 1.0.9 es un borrador en GitHub desde agosto de 2024. | Los usuarios de 2024.2 en adelante no tienen versión compatible. |
| `publishPlugin` publica en el canal `release`, que es un canal personalizado; el estable es `default`. | Una versión publicada así no llegaría a los usuarios normales. |
| El commit `c79f970` quitó del CI los tests, Qodana y el verificador. No hay tests; `src/test` solo tiene restos de la plantilla. | Nada protege contra regresiones. |
| `CHANGELOG.md` tiene `[Unreleased]` al final, con contenido de la primera versión, y el CI usa esa sección para el borrador de release. | Las notas de versión saldrían equivocadas. |
| Marketplace tiene más de una docena de generadores similares. El de Tyxz, en el que se inspira este, tiene unas 45.600 descargas; este, unas 600. | Generar carpetas fijas no diferencia. |

### Defectos encontrados por lectura del código

Todos están corregidos. Resultado de ejecutar el código original antes de cambiarlo:

- **Reproducidos:** B2, B3, B7, B9 y, en parte, B4: aceptaba nombres con espacios en los extremos; `a/b` y `..` ya los rechazaba el IDE, con un aviso poco claro.
- **No reproducido:** B1 no falló en los dos casos probados, porque depende del orden interno de las carpetas. La búsqueda exacta elimina el riesgo.
- El resto se confirmó leyendo el código.

| ID | Defecto | Ubicación |
|---|---|---|
| B1 | Hexagonal busca `infrastructure` y `application` con `contains`. Puede escribir en `old-infrastructure`, o elegir un **archivo** como `application.yml` y no crear `port`. | `ActionGenerateHex.kt:36`, `:46` |
| B2 | Si la carpeta existe, no se crean sus hijas pero las demás sí: queda una estructura incompleta. | `Generator.kt:15-20` |
| B3 | Flutter con fuentes separadas: si existe `data`, se aborta todo, incluidos `domain` y `presentation`. Sin separar, continúa. Son dos comportamientos para el mismo conflicto. | `ActionGenerateFlutter.kt:31-35` |
| B4 | El nombre no se valida: `a/b`, `..` o espacios llegan al sistema de archivos. | `Generator.kt:22` |
| B5 | Cada conflicto lanza una notificación propia. No hay confirmación de éxito. | `Generator.kt:17` |
| B6 | Los errores van a `printStackTrace()`. | `Generator.kt:30` |
| B7 | `ActionGroup.update()` consulta PSI y no declara hilo; el valor por defecto en 263 es EDT, donde no se debe acceder a PSI. | `ActionGroup.kt:9-11` |
| B8 | La visibilidad depende de `PSI_ELEMENT`, pero las acciones usan `VIRTUAL_FILE`: el menú puede mostrarse sin destino válido, u ocultarse teniéndolo. | `ActionGroup.kt:10` |
| B9 | El comando de escritura no tiene nombre, así que Deshacer no lo identifica. | Las seis acciones |
| B10 | Hexagonal y MVVM muestran el título "Clean-Architecture Generator". | `ui/Hexagonal/FeatureDialog.kt:37` |
| B11 | Los diálogos fijan 100×50 px. Los `.form` no se usan; sus tooltips, que explican el nombre vacío, nunca se ven. | `ui/*/FeatureDialog.*` |
| B12 | Spring crea `middelware`. El README dice `vire`, anuncia cinco arquitecturas (son seis) y omite MVVM. | `ActionGenerateSpring.kt:24`, `README.md` |
| B13 | El icono es de trazo negro, sin variante oscura, y mide 32 px (se piden 40). | `META-INF/pluginIcon.svg` |

## Decisiones

Se han aplicado las recomendaciones. D1 conviene confirmarla antes de publicar.

| ID | Decisión | Aplicada | Motivo |
|---|---|---|---|
| D1 | Versión mínima | `sinceBuild = 263`, sin `untilBuild` | Es lo único verificable en local. **Coste:** excluye IDEs con plataforma anterior; hay que comprobar qué plataforma usa el Android Studio estable, porque afecta al público de Flutter. |
| D2 | Conflicto con carpetas existentes | Fusionar: reutilizar la carpeta y crear solo lo que falta | No es destructivo y permite completar estructuras. |
| D3 | Alcance de las plantillas propias | Globales, y de proyecto en un archivo versionable | Lo segundo permite compartirlas por Git. |
| D4 | Formato de plantilla | JSON con `schemaVersion` | Legible en revisiones y fácil de migrar. |
| D5 | Nombres dudosos (`viewModel`, `interface`, `enum`, guiones en Onion) | Mantenerlos en 2.0 y permitir editarlos en una copia | `interface` y `enum` son palabras reservadas y no sirven como paquete Java, pero cambiarlos altera el resultado actual. |
| D6 | Idioma de la interfaz | Inglés, con textos en un bundle | Permite traducir después sin reescribir. |
| D7 | Versionado | 1.1.0 para compatibilidad y defectos; 2.0.0 para el nuevo flujo | Los usuarios recuperan soporte sin esperar al rediseño. |

## Arquitectura objetivo

```text
action/    una acción genérica por plantilla y otra general buscable
template/  ArchitectureTemplate, FolderNode, TemplateOption, catálogo y serialización
plan/      GenerationPlanner: plantilla + opciones + destino -> GenerationPlan
apply/     GenerationExecutor: aplica el plan en un único comando con nombre
ui/        diálogo común, vista previa y notificaciones
settings/  estado persistente, página de ajustes y editor
```

Reglas:

- `template` y `plan` no dependen de Swing ni crean nada: se prueban sin abrir el IDE.
- El plan clasifica cada ruta como **crear**, **reutilizar** o **conflicto** (hay un archivo donde iría una carpeta). La vista previa y el ejecutor usan ese mismo plan.
- El plan se recalcula justo antes de aplicar, por si el disco cambió con el diálogo abierto.
- Añadir una arquitectura es añadir datos, no una clase nueva.
- Se conservan los IDs de las acciones actuales para no romper los atajos de los usuarios.

## Fase 1. Base compatible (P0)

### Build

- [x] 1.1 Migrar a IntelliJ Platform Gradle Plugin 2.x, Gradle 9.x, Java 25 y un Kotlin compatible con el de la plataforma (2026.3 incluye la stdlib 2.4.21-RC). Versiones vistas en esta revisión: plugin 2.20.1, Gradle 9.9.4, Kotlin 2.4.21.
- [x] 1.2 Leer la ruta del IDE de una propiedad (`localIdePath`) en `~/.gradle/gradle.properties` o `-P`. No guardar rutas personales en el repositorio.
- [x] 1.3 Si falta la propiedad y no es CI, **fallar con un mensaje claro** en lugar de descargar un IDE. Solo el CI usa una plataforma remota con versión fija.
- [x] 1.4 Comprobar si el JBR 25 del IDE sirve como toolchain. En local solo hay otros JDK 17, 21 y 27; si no sirve, decidir antes de descargar un JDK.
- [x] 1.5 Antes de la primera ejecución, enumerar qué se descargará (Gradle, plugins, framework de tests, verificador) y confirmar que no incluye un IDE.
- [x] 1.6 Aplicar D1 y retirar `untilBuild`, el tipo `IC` y la propiedad experimental `kotlin.assignment`.
- [x] 1.7 Quitar lo que no se use (Kover y la tarea de UI robot) o justificarlo. Conservar Qodana solo si vuelve al CI.

### Correcciones mínimas

- [x] 1.8 Corregir B7 y B8: actualización en segundo plano y visibilidad basada en un destino válido.
- [x] 1.9 Corregir B1, B6, B9, B10 y B12 con cambios pequeños. El resto se resuelve en la Fase 2.

### CI y publicación

- [ ] 1.10 (retirado) Recuperar los jobs de tests y `verifyPlugin`, y actualizar a Java 25 y a las acciones vigentes.
- [x] 1.11 Publicar en el canal `default`; usar `beta` u otro solo para versiones preliminares.
- [ ] 1.12 Mover `[Unreleased]` al inicio del changelog, limpiar su contenido y decidir qué hacer con el borrador 1.0.9.
- [x] 1.13 En `release.yml`, pasar el texto de la release por variable de entorno en lugar de interpolarlo en el script, porque hoy permite inyectar comandos.
- [x] 1.14 Sustituir `secrets.TOKEN` por `GITHUB_TOKEN` con permisos mínimos, salvo que haya un motivo para el token propio.
- [x] 1.15 Eliminar `run-ui-tests.yml` mientras no existan tests de interfaz.
- [ ] 1.16 Agrupar Dependabot y pasarlo a semanal. Revisar los diez PR abiertos: los que toquen piezas retiradas se cierran.

### Limpieza

- [x] 1.17 Sacar de Git los `.DS_Store` y `.idea/gradle.xml`, e ignorarlos. Borrar `src/test/testData/rename` y los `.form`.
- [x] 1.18 Actualizar las configuraciones de `.run` a las tareas nuevas.

**Terminado cuando:** el ZIP se construye con el IDE local sin descargar otro, el verificador pasa contra 263, y las seis acciones se han probado a mano en 2026.3.2.

## Fase 2. Generación fiable (P0/P1)

- [x] 2.1 Fijar con tests la estructura actual de las seis arquitecturas y las dos variantes de Flutter, y reproducir B1-B4 **antes** de refactorizar.
- [x] 2.2 Crear el modelo de plantilla y pasar las seis arquitecturas a datos. Los árboles deben ser idénticos salvo `middleware`.
- [x] 2.3 Unificar la resolución del destino para carpeta, archivo y ausencia de selección.
- [x] 2.4 Crear el planificador, con búsqueda por nombre exacto. Tener en cuenta los sistemas que no distinguen mayúsculas.
- [x] 2.5 Validar nombres: vacío, `.`, `..`, separadores, caracteres inválidos, espacios en los extremos y nombres reservados de Windows.
- [x] 2.6 Aplicar D2. Un archivo que ocupe el lugar de una carpeta bloquea la operación y se explica.
- [x] 2.7 Detectar destino de solo lectura, eliminado o fuera del proyecto.
- [x] 2.8 Ejecutar todo en un comando con nombre, por ejemplo "Generate Hexagonal Architecture". Comprobar qué hace Deshacer, sobre todo si después se añadieron archivos.
- [x] 2.9 Mostrar un único resultado: creadas, reutilizadas y errores. Si falla a mitad, indicar qué se creó.
- [x] 2.10 Usar el logger del IDE y registrar un grupo de notificaciones en `plugin.xml`.
- [x] 2.11 No renombrar carpetas `middelware` que ya existan. Avisar en la vista previa si se detecta una, para no acabar con dos.

**Terminado cuando:** B1-B9 tienen test de regresión y ninguna generación deja una estructura parcial sin avisar.

## Fase 3. Nuevo flujo de generación (P1, versión 2.0.0)

### Acceso

- [x] 3.1 Renombrar el grupo "Generator" a **Architecture**, dentro de New, y escribir bien los nombres: MVC, MVVM, Clean Architecture (Flutter), Clean Architecture (Spring).
- [x] 3.2 Añadir una acción general, **New Architecture…**, buscable y con atajo asignable.
- [x] 3.3 Añadir iconos por arquitectura en variantes clara y oscura.
- [x] 3.4 Ocultar el grupo cuando no haya destino en el menú contextual. Si la acción general no puede ejecutarse, explicar el motivo.

### Diálogo común

```text
┌ New Architecture ───────────────────────────────────┐
│ Architecture  [Hexagonal                        ▾]  │
│               Ports and adapters around the domain  │
│ Location      [src/main/kotlin/com/acme        📁]  │
│ Root folder   [orders                            ]  │
│               Leave empty to use the location       │
│ Options       (solo si la plantilla las tiene)      │
│ Preview                                             │
│   orders/                                 new       │
│     application/                          exists    │
│     domain/                               new       │
│ 11 folders to create, 1 reused                      │
│                       [Cancel] [Create 11 Folders]  │
└─────────────────────────────────────────────────────┘
```

- [x] 3.5 Implementarlo con Kotlin UI DSL, sin tamaños fijos y recordando el tamaño.
- [x] 3.6 Actualizar la vista previa al cambiar cualquier campo, sin bloquear la interfaz.
- [x] 3.7 Distinguir nuevo, existente y conflicto con icono y texto, no solo con color.
- [x] 3.8 Permitir desmarcar carpetas para esta generación concreta.
- [x] 3.9 Validar junto al campo, con foco inicial en el nombre y Enter para crear.
- [x] 3.10 Si no hay nada que crear, decirlo y desactivar el botón.
- [x] 3.11 Mostrar las opciones según la plantilla. En Flutter, explicar qué cambia al separar local y remoto.
- [x] 3.12 Al terminar, seleccionar la carpeta en el árbol y mostrar una notificación con el resumen.
- [ ] 3.13 Accesibilidad: etiquetas asociadas, mnemónicos, lector de pantalla y recorrido completo con teclado.
- [x] 3.14 Pasar todos los textos a un bundle (D6).

**Terminado cuando:** las seis arquitecturas comparten el flujo y se ha probado a mano en tema claro y oscuro, con zoom, con teclado y con conflictos.

## Fase 4. Ajustes (P1)

Ubicación: **Settings | Tools | Architecture Generator**.

| Ajuste | Alcance | Valor inicial |
|---|---|---|
| Arquitectura inicial: última usada o una fija | Global | Última usada |
| Comportamiento ante carpetas existentes: fusionar o cancelar | Global | Fusionar |
| Mostrar el diálogo siempre, o generar directamente con los últimos valores | Global | Siempre |
| Seleccionar la carpeta creada | Global | Sí |
| Añadir `.gitkeep` en carpetas vacías | Proyecto | No |
| Estilo del nombre raíz: libre, `snake_case`, `kebab-case`, `camelCase` | Proyecto | Libre |
| Arquitecturas visibles en el menú y su orden | Global | Todas |
| Separar fuentes de datos en Flutter | Proyecto | No |

- [x] 4.1 Guardar el estado global y el de proyecto por separado, y explicar en la página dónde se guarda cada uno.
- [x] 4.2 Permitir restaurar los valores predeterminados y buscar los ajustes desde Settings.
- [x] 4.3 Tolerar valores desconocidos o de una plantilla eliminada volviendo al valor inicial.
- [x] 4.4 Añadir `.gitkeep` al plan y a la vista previa cuando esté activo: Git no conserva carpetas vacías, así que la estructura generada se pierde al clonar.

**Terminado cuando:** los ajustes sobreviven al reinicio con el alcance indicado.

## Fase 5. Plantillas personalizadas y de equipo (P1/P2)

Es la principal diferenciación del plugin. Para 2.0 basta con 5.1-5.5; el resto puede ir en 2.1.

- [x] 5.1 Editar cualquier plantilla, también las incluidas, y volver a la original.
- [x] 5.2 Editor de árbol: añadir, renombrar, mover y eliminar, con la misma vista previa del diálogo.
- [x] 5.3 Crear desde cero, con nombre, descripción e icono de un conjunto cerrado.
- [x] 5.4 Impedir rutas inválidas y nombres hermanos duplicados. Avisar antes de descartar cambios.
- [x] 5.5 Versionar el formato. Si la versión es más nueva que el plugin, no tocar el archivo y avisar.
- [x] 5.6 Importar y exportar, validando antes de guardar.
- [x] 5.7 Plantillas de proyecto en un archivo versionable. Tratarlas como **datos no confiables**: rechazar rutas absolutas y `..`, y no ejecutar nada.
- [x] 5.8 Crear una plantilla a partir de una carpeta existente, leyendo solo su estructura.

**Terminado cuando:** una plantilla propia genera exactamente lo que muestra la vista previa y una actualización del plugin no pierde datos.

## Fase 6. Ampliaciones a evaluar (P2)

En orden de valor estimado:

- [ ] 6.1 Variables en nombres, como `${feature}`, con vista previa.
- [ ] 6.2 Plantillas de archivos basadas en File and Code Templates del IDE. No reemplazan archivos existentes.
- [ ] 6.3 Varias features a la vez, por ejemplo `orders, users`.
- [ ] 6.4 Sugerir plantilla según el proyecto (`pubspec.yaml`, Spring en el build), sin cambiar la selección del usuario.
- [ ] 6.5 Más plantillas incluidas: feature-first de Flutter, vertical slice, modular monolith, Android MVVM/MVI.
- [ ] 6.6 Comprobar si una carpeta sigue cumpliendo su plantilla y ofrecer completar lo que falta.
- [ ] 6.7 Búsqueda y favoritos cuando crezca el catálogo.
- [ ] 6.8 Traducción de la interfaz.

Fuera de alcance: ejecutar comandos externos, instalar dependencias e inspeccionar imports entre capas.

## Pruebas

| Nivel | Qué cubre |
|---|---|
| Unitario | Plantillas, planificador, validación, serialización y migraciones |
| Plataforma | Ejecución real, conflictos, Deshacer, persistencia y visibilidad de acciones |
| Verificador | Compatibilidad binaria contra las versiones declaradas |
| Manual | Instalar el ZIP, seis plantillas, temas, teclado, zoom, reinicio y conservación de atajos |

- [x] Q1 Cubrir como mínimo: archivo seleccionado, carpeta parcialmente existente, archivo en conflicto, coincidencia parcial de nombre, solo lectura y cancelar sin cambios.
- [ ] Q2 (retirado) El CI bloquea la fusión si fallan los tests o el verificador.
- [ ] Q3 Probar cada versión nueva del IDE antes de anunciar soporte.

## Documentación y Marketplace

- [x] M1 Reescribir README y descripción: qué hace en una frase, las seis arquitecturas, ajustes y plantillas. Mantener el crédito a Tyxz.
- [x] M2 Hacer capturas nuevas de la interfaz final; las actuales muestran el menú antiguo sin MVVM.
- [x] M3 Crear un icono de 40×40 con variante oscura (B13).
- [ ] M4 Completar en Marketplace la documentación, el enlace de incidencias y las etiquetas; hoy solo tiene "Code Quality" y "Folder".
- [x] M5 Documentar el desarrollo: IDE local, tests, verificador y publicación.
- [x] M6 Avisar en el changelog de `middleware`, la versión mínima y el nuevo comportamiento de fusión.

## Orden de entrega

| Entrega | Contenido | Depende de |
|---|---|---|
| **2.0.0** | Fases 1 a 5 | Pendientes del inicio |
| **2.1.0** | 6.1 y comentarios de la 2.0.0 | 2.0.0 |
| Después | Resto de la Fase 6, según uso real | Comentarios de usuarios |

## Riesgos

| Riesgo | Mitigación |
|---|---|
| Gradle descarga un IDE en local | 1.3 y 1.5 |
| Fijar 263 deja fuera a usuarios de Android Studio | Resolver D1 antes de publicar |
| Deshacer no revierte carpetas como se espera | Cubierto por un test; falta la prueba manual |
| Secretos de firma y publicación caducados desde 2024 | Comprobarlos antes de publicar |

## Referencias

- [Versiones de plataforma y Java](https://plugins.jetbrains.com/docs/intellij/build-number-ranges.html)
- [IntelliJ Platform Gradle Plugin 2.x](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html)
- [Sistema de acciones e hilos](https://plugins.jetbrains.com/docs/intellij/action-system.html)
- [Kotlin y stdlib incluida](https://plugins.jetbrains.com/docs/intellij/using-kotlin.html)
- [Persistencia de ajustes](https://plugins.jetbrains.com/docs/intellij/persisting-state-of-components.html)
- [Icono del plugin](https://plugins.jetbrains.com/docs/intellij/plugin-icon-file.html)
- [Ficha en Marketplace](https://plugins.jetbrains.com/plugin/23431-architecture-generator)
