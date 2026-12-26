"""Builds the Marketplace slides from the captures: one HTML page per slide, rendered at 2x by
render.swift (the WebKit of macOS) into docs/marketplace/.

Every capture in build/marketplace/shots/raw is painted at 2x of its logical size, so crops are
given in logical pixels (x, y, w, h) and scaled with `s` (CSS px per logical px).

Rule for every slide: each picture is a whole thing (a window, a tool window island, a dialog, a
popup) and sits inside the slide with a margin. Nothing runs off the edge, and a crop only ever
goes through empty space, never through a line of text.

    python3 docs/marketplace/tools/compose.py [slide-name-part...]
"""
import os
import subprocess
import sys

TOOLS = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(TOOLS)))
W_DIR = os.path.join(ROOT, "build", "marketplace")
RAW = os.path.join(W_DIR, "shots", "raw")
HTML = os.path.join(W_DIR, "slides")
OUT = os.path.join(ROOT, "docs", "marketplace")
ICON = os.path.join(ROOT, "src", "main", "resources", "META-INF", "pluginIcon_dark.svg")
W, H = 1200, 760
M = 56  # side margin

CYAN, GREEN, BLUE, PURPLE = "#45c4d8", "#3fb950", "#3574f0", "#ab7df8"

os.makedirs(HTML, exist_ok=True)


def png_size(path):
    with open(path, "rb") as f:
        head = f.read(24)
    return int.from_bytes(head[16:20], "big"), int.from_bytes(head[20:24], "big")


def load_geometry():
    out = {}
    path = os.path.join(W_DIR, "shots", "geometry.txt")
    for line in open(path):
        parts = line.split()
        if len(parts) == 5:
            out[parts[0]] = tuple(int(float(v)) for v in parts[1:])
    return out


GEOM = load_geometry()


def raw(name):
    return os.path.join(RAW, name + ".png")


def size(name):
    pw, ph = png_size(raw(name))
    return pw / 2, ph / 2


def shot(name, x=None, y=None, w=None, h=None, s=1.0, left=0, top=0, lights=False, radius=12, extra=""):
    """An absolutely placed piece of a capture: [x, y, w, h] in logical px, drawn at scale s."""
    lw, lh = size(name)
    x = 0 if x is None else x
    y = 0 if y is None else y
    w = lw - x if w is None else w
    h = lh - y if h is None else h
    traffic = ""
    if lights and x == 0 and y == 0:
        traffic = "".join(
            f'<i style="left:{cx * s - 6 * s}px;top:{20 * s - 6 * s}px;width:{12 * s}px;height:{12 * s}px;background:{c}"></i>'
            for cx, c in ((20, "#ff5f57"), (40, "#febc2e"), (60, "#28c840"))
        )
    return (
        f'<div class="shot" style="left:{left}px;top:{top}px;width:{w * s}px;height:{h * s}px;border-radius:{radius}px;{extra}">'
        f'<img src="file://{raw(name)}" style="width:{lw * s}px;height:{lh * s}px;left:{-x * s}px;top:{-y * s}px">'
        f"{traffic}</div>"
    )


def dialog(name, title, s, left, top):
    """A dialog with its macOS title and buttons, which Swing does not paint: it leaves their
    place empty at the top of the window."""
    lw, _ = size(name)
    bar = 28 * s
    dots = "".join(
        f'<i style="left:{(12 + i * 20) * s}px;top:{8 * s}px;width:{12 * s}px;height:{12 * s}px;background:{c}"></i>'
        for i, c in enumerate(("#ff5f57", "#febc2e", "#28c840"))
    )
    return shot(name, s=s, left=left, top=top) + (
        f'<div class="bar" style="left:{left}px;top:{top}px;width:{lw * s}px;height:{bar}px;line-height:{bar}px;font-size:{13 * s}px">'
        f"{dots}<span>{title}</span></div>")


def page(slide, body):
    icon = open(ICON).read() if os.path.exists(ICON) else ""
    glow = slide.get("glow", (CYAN, BLUE))
    center = slide.get("center", False)
    brand_pos = "left:0;right:0;justify-content:center" if center else f"left:{M}px"
    return f"""<!doctype html><html><head><meta charset="utf-8"><style>
html,body{{margin:0;width:{W}px;height:{H}px;overflow:hidden}}
body{{font-family:-apple-system,BlinkMacSystemFont,"SF Pro Display","Helvetica Neue",sans-serif;color:#f3f4f6;
  background:
    radial-gradient(900px 520px at 88% -10%, {glow[0]}38, transparent 70%),
    radial-gradient(800px 600px at -10% 110%, {glow[1]}33, transparent 70%),
    linear-gradient(160deg,#16181d 0%,#0f1013 100%);position:relative}}
.brand{{position:absolute;{brand_pos};top:36px;display:flex;align-items:center;gap:10px;font-size:15px;font-weight:600;color:#c9ccd3;letter-spacing:.2px}}
.brand svg{{width:22px;height:22px}}
h1{{position:absolute;margin:0;font-size:{slide.get("size", 40)}px;line-height:1.12;font-weight:700;letter-spacing:-.6px}}
p.sub{{position:absolute;margin:0;font-size:18px;line-height:1.5;color:#a6adbb}}
p.sub b{{color:#e8eaee;font-weight:600}}
code,.key{{font-family:"JetBrains Mono",ui-monospace,Menlo,monospace;font-size:.84em;color:#e8eaee;background:#ffffff14;padding:1px 6px;border-radius:6px}}
.shot{{position:absolute;overflow:hidden;box-shadow:0 30px 80px #000000b0,0 0 0 1px #ffffff17}}
.shot img{{position:absolute;max-width:none}}
.shot i,.bar i{{position:absolute;border-radius:50%}}
.bar{{position:absolute;font-weight:600;color:#c9ccd3;text-align:center;z-index:1}}
.legend{{position:absolute}}
.legend div{{display:flex;align-items:center;gap:14px;margin-bottom:14px}}
.legend .key{{min-width:72px;text-align:center;font-size:13px;padding:5px 10px;border-radius:8px;white-space:nowrap}}
.legend span:last-child{{font-size:16px;color:#c3c8d2;line-height:1.35}}
.caption{{position:absolute;font-size:13px;font-weight:600;letter-spacing:.6px;text-transform:uppercase;color:#8b93a3}}
.bullets div{{display:flex;gap:12px;margin-bottom:14px;font-size:17px;color:#c3c8d2;line-height:1.45}}
.bullets b{{color:{CYAN};font-weight:700}}
.bullets code{{font-size:.8em}}
</style></head><body>
<div class="brand">{icon}<span>Structura</span></div>
{body}
</body></html>"""


def render(name, slide, body):
    html = os.path.join(HTML, name + ".html")
    with open(html, "w") as f:
        f.write(page(slide, body))
    out = os.path.join(OUT, name + ".png")
    subprocess.run(["swift", os.path.join(TOOLS, "render.swift"), ROOT, str(W), str(H), html, out], check=True, timeout=60)
    print("slide", out)


def header_center(title, sub, top=74):
    return (f'<h1 style="left:{M}px;right:{M}px;top:{top}px;text-align:center">{title}</h1>'
            f'<p class="sub" style="left:{M + 40}px;right:{M + 40}px;top:{top + 52}px;text-align:center">{sub}</p>')


def header_side(title, sub, left, width, top, title_lines=2, after="", sub_gap=18):
    """A text column: title, subtitle and whatever comes after, from [top] down."""
    sub_top = top + title_lines * 45 + sub_gap
    return (f'<h1 style="left:{left}px;top:{top}px;width:{width}px">{title}</h1>'
            f'<p class="sub" style="left:{left}px;top:{sub_top}px;width:{width}px">{sub}</p>' + after)


def legend(rows, left, top, width=None):
    items = "".join(f'<div><span class="key">{k}</span><span>{v}</span></div>' for k, v in rows)
    style = f"left:{left}px;top:{top}px" + (f";width:{width}px" if width else "")
    return f'<div class="legend" style="{style}">{items}</div>'


def caption(text, left, top):
    return f'<div class="caption" style="left:{left}px;top:{top}px">{text}</div>'


def bullets(rows, left, top, width):
    items = "".join(f"<div><b>●</b><span>{t}</span></div>" for t in rows)
    return f'<div class="bullets" style="position:absolute;left:{left}px;top:{top}px;width:{width}px">{items}</div>'


def frame_slide(name, title, sub, top=176, bottom=36):
    """The whole IDE window, centred under a centred header."""
    fw, fh = size(name)
    s = min((H - top - bottom) / fh, (W - 2 * M) / fw)
    return header_center(title, sub) + shot(name, s=s, left=(W - fw * s) / 2, top=top, lights=True)


SLIDES = []


def slide(name, **kw):
    def wrap(fn):
        SLIDES.append((name, kw, fn))
        return fn
    return wrap


@slide("01-architecture-in-seconds", center=True)
def _():
    return frame_slide("hero", "Your architecture, in seconds",
                       "Create the whole folder structure of a feature from the project view, or complete the one you started.")


@slide("02-see-it-before-it-exists", glow=(GREEN, CYAN))
def _():
    dw, dh = size("preview")
    s = (H - 2 * 32) / dh
    left = W - M - dw * s
    text_w = left - M - 56
    after = bullets(("<b>new</b> and <b>exists</b> show what will be created and what is reused.",
                     "Uncheck the folders you do not need.",
                     "Existing files are never changed, and one Undo reverts everything."), M, 392, text_w)
    return header_side("See it before<br>it exists",
                       "Every folder is shown in a tree, live, before anything is written.",
                       M, text_w, 190, after=after) + dialog("preview", "New Architecture", s, left, 32)


@slide("03-edit-every-architecture", glow=(PURPLE, CYAN))
def _():
    dw, dh = size("editor")
    s = (H - 2 * 32) / dh
    left = W - M - dw * s
    text_w = left - M - 48
    after = bullets(("The tree and the text are always in sync.",
                     "Options turn folders on and off when generating.",
                     "Go back to the original whenever you want."), M, 400, text_w)
    return header_side("Edit every<br>architecture",
                       "Built-in ones too. Drag folders in the tree, or just type them as text.",
                       M, text_w, 190, after=after) + \
        dialog("editor", "Edit Architecture: Clean Architecture (Flutter)", s, left, 32)


@slide("04-six-architectures-included", glow=(BLUE, GREEN))
def _():
    x, y, w, h = GEOM["menu"]
    s = 1.7
    left, top = W - M - w * s, (H - h * s) / 2
    text_w = left - M - 48
    after = bullets(("Clean Architecture for Flutter and Spring", "Hexagonal and Onion", "MVC and MVVM",
                     "Yours and the ones of your team"), M, 380, text_w)
    return header_side("Six architectures<br>included", "In the <b>New | Architecture</b> menu of any folder.",
                       M, text_w, 200, after=after) + shot("menu", x, y, w, h, s=s, left=left, top=top, radius=14)


@slide("05-make-it-yours", glow=(CYAN, PURPLE))
def _():
    dw, dh = size("settings")
    s = (H - 2 * 32) / dh
    left = W - M - dw * s
    text_w = left - M - 56
    after = bullets(("Create a template from a folder you already have.",
                     "Import and export them as JSON.",
                     "Choose which ones the menu shows, and in which order."), M, 392, text_w)
    return header_side("Make it yours", "Add your own templates and decide how folders are named and created.",
                       M, text_w, 220, title_lines=1, after=after) + dialog("settings", "Structura", s, left, 32)


@slide("06-share-with-your-team", glow=(GREEN, BLUE), center=True)
def _():
    x, y, w, h = GEOM["editor"]
    w, h = 600, 470
    dw, dh = size("team-dialog")
    top, gap = 190, 36
    s = min((W - 2 * M - gap) / (w + dw), (H - top - 40) / dh)
    left = (W - (w + dw) * s - gap) / 2
    return header_center("Share them with your team",
                         "Commit <b>.structura.json</b> and everyone who opens the project gets the same templates.") + \
        shot("team-file", x, y, w, h, s=s, left=left, top=top + (dh - h) * s / 2) + \
        dialog("team-dialog", "New Architecture", s, left + w * s + gap, top)


if __name__ == "__main__":
    only = set(sys.argv[1:])
    for name, kw, fn in SLIDES:
        if only and not any(o in name for o in only):
            continue
        render(name, kw, fn())
