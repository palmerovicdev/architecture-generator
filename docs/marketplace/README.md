# Marketplace and Reddit

Six slides of 2400×1520, twice the 1200×760 minimum of JetBrains Marketplace, and the Reddit post.

| Slide | What it shows |
|---|---|
| `01-architecture-in-seconds.png` | The IDE after completing a feature with Hexagonal |
| `02-see-it-before-it-exists.png` | The dialog, with new, existing and skipped folders |
| `03-edit-every-architecture.png` | The editor of a built-in template: tree, text and options |
| `04-six-architectures-included.png` | The **New \| Architecture** menu |
| `05-make-it-yours.png` | The settings page |
| `06-share-with-your-team.png` | `.structura.json` and the dialog with that template |

## Publish

- **Marketplace, Media section:** upload them in order. The first one is shown in the search results.
- **README:** it links the slides by name. Change it too when renaming one.
- **Reddit:** `reddit-post.md` marks where each image goes. The install link works once the plugin is approved.

## Take the captures again

The installed IDE runs in its sandbox with an invented project, paints its own windows and closes. It works offline. The project lives in `/Users/Shared/storefront` during the capture and is removed at the end.

```bash
docs/marketplace/tools/capture.sh          # or some steps: capture.sh menu,hero
python3 docs/marketplace/tools/compose.py  # or some slides: compose.py 01
```

- `demo.sh` creates the project, `capture.groovy` prepares and paints each scene, and `compose.py` builds the slides, which `render.swift` renders with WebKit.
- In a new sandbox, `CONFIG_FROM=<config folder of another sandbox>` copies its theme and dismissed promotions.
- Swing does not paint the macOS title bars, so `compose.py` adds them.
