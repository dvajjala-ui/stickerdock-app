"""Design options for StickerDock, as SVG files. Run: python gen.py"""
import math, os
from xml.sax.saxutils import escape

OUT = os.path.dirname(os.path.abspath(__file__))
FONT = "DM Sans, Segoe UI, sans-serif"
CHECKS = []   # (frame, what, ratio, need)
FRAME = ["?"]

# ---------------------------------------------------------------- colour
def _lum(h):
    h = h.lstrip('#')
    def f(c):
        c = int(h[c:c+2], 16) / 255
        return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4
    return 0.2126 * f(0) + 0.7152 * f(2) + 0.0722 * f(4)

def ratio(a, b):
    x, y = sorted((_lum(a), _lum(b)), reverse=True)
    return (x + 0.05) / (y + 0.05)

def check(what, fg, bg, need):
    CHECKS.append((FRAME[0], what, ratio(fg, bg), need, fg, bg))

def pal(name, tab_shape, mode, bg, surface, primary, on_primary, tab, on_tab, tile, text, text2, card, line, plus_bg, plus_fg):
    return dict(name=name, shape=tab_shape, mode=mode, bg=bg, surface=surface, primary=primary, on_primary=on_primary,
                tab=tab, on_tab=on_tab, tiles=tile if isinstance(tile, list) else [tile], text=text, text2=text2,
                card=card, line=line, plus_bg=plus_bg, plus_fg=plus_fg)

PALETTES = {
 "Today": {
  "light": pal("Today", "pill", "light", "#F7F6F1", "#F7F6F1", "#12130F", "#FFFFFF", "#D9FF6A", "#12130F",
               ["#EEFFC2", "#E9E4FF", "#FFEBC7", "#D5F5E3"], "#1D1E19", "#63655A", "#EFEEE7", "#E2E1D8", "#12130F", "#D9FF6A"),
  "dark": pal("Today", "pill", "dark", "#0E0F0B", "#0E0F0B", "#D9FF6A", "#12130F", "#D9FF6A", "#12130F",
              ["#3C4A12", "#2D2263", "#4A3410", "#173B2A"], "#F2F2EA", "#A3A598", "#1C1D18", "#25261F", "#F2F2EA", "#0E0F0B")},
 "1 Ink & Lime": {
  "light": pal("1 Ink & Lime", "squircle", "light", "#F6F5F1", "#FFFFFF", "#15160F", "#FFFFFF", "#DDF58C", "#15160F",
               "#ECEBE4", "#15160F", "#5E6056", "#ECEBE4", "#E2E1D8", "#15160F", "#DDF58C"),
  "dark": pal("1 Ink & Lime", "squircle", "dark", "#101110", "#181A18", "#CBEF5E", "#15160F", "#2B331A", "#D4F56E",
              "#1F211F", "#F1F2EC", "#A0A398", "#222422", "#2C2F2B", "#CBEF5E", "#15160F")},
 "2 Grape Soda": {
  "light": pal("2 Grape Soda", "wide", "light", "#F8F7FC", "#FFFFFF", "#5B3DF5", "#FFFFFF", "#E8E2FF", "#3A21B8",
               "#EFEDF7", "#17132B", "#605B78", "#EFEDF7", "#E3E0EF", "#5B3DF5", "#FFFFFF"),
  "dark": pal("2 Grape Soda", "wide", "dark", "#0F0D17", "#191625", "#A996FF", "#17132B", "#332870", "#E4DDFF",
              "#1E1B2B", "#F3F1FB", "#A7A2BD", "#232032", "#2E2A40", "#A996FF", "#17132B")},
 "3 Mirchi Mango": {
  "light": pal("3 Mirchi Mango", "full", "light", "#FBF7F0", "#FFFFFF", "#C7361B", "#FFFFFF", "#FFD166", "#2A1606",
               "#F3EDE2", "#231712", "#6E5D53", "#F3EDE2", "#E8DFD2", "#C7361B", "#FFFFFF"),
  "dark": pal("3 Mirchi Mango", "full", "dark", "#130F0D", "#1D1816", "#FF7A59", "#2A1006", "#43231A", "#FFB49E",
              "#241E1B", "#FBF2EC", "#B3A29A", "#2A231F", "#362D28", "#FF7A59", "#2A1006")},
}
MODES = ("light", "dark")

# ---------------------------------------------------------------- primitives
def nid(s):
    return escape(s, {'"': '&quot;'})

def g(name, body, x=None, y=None):
    t = '' if x is None else f' transform="translate({x},{y})"'
    return f'<g id="{nid(name)}"{t}>{body}</g>'

def rect(x, y, w, h, fill, r=0, extra=""):
    return f'<rect x="{x:g}" y="{y:g}" width="{w:g}" height="{h:g}" rx="{r:g}" fill="{fill}" {extra}/>'

def circ(x, y, r, fill, extra=""):
    return f'<circle cx="{x:g}" cy="{y:g}" r="{r:g}" fill="{fill}" {extra}/>'

def path(d, fill="none", stroke=None, sw=2, extra=""):
    s = f' stroke="{stroke}" stroke-width="{sw:g}" stroke-linecap="round" stroke-linejoin="round"' if stroke else ''
    return f'<path d="{d}" fill="{fill}"{s} {extra}/>'

def text(x, y, s, size=14, fill="#000000", bg=None, weight=400, anchor="start", need=4.5):
    if bg:
        check(f'text "{s}"', fill, bg, need)
    return (f'<text x="{x:g}" y="{y:g}" font-family="{FONT}" font-size="{size:g}" font-weight="{weight}" '
            f'fill="{fill}" text-anchor="{anchor}">{escape(s)}</text>')

# ---------------------------------------------------------------- icons (drawn here, 24 box, centred on x,y)
def icon(kind, x, y, col, bg=None, s=22):
    if bg:
        check(f'icon {kind}', col, bg, 3.0)
    d = {
     "home": path("M4 11 L12 4 L20 11 V20 H14 V14 H10 V20 H4 Z", stroke=col),
     "discover": circ(12, 12, 9, "none", f'stroke="{col}" stroke-width="2"') + path("M15.5 8.5 L13.5 13.5 L8.5 15.5 L10.5 10.5 Z", col),
     "mine": rect(4, 4, 16, 16, "none", 4, f'stroke="{col}" stroke-width="2"') + path("M13 20 C13 15 15 13 20 13", stroke=col),
     "profile": circ(12, 8, 4, "none", f'stroke="{col}" stroke-width="2"') + path("M4 20 C5 12 19 12 20 20", stroke=col),
     "plus": path("M12 5 V19 M5 12 H19", stroke=col, sw=2.6),
     "search": circ(10.5, 10.5, 6, "none", f'stroke="{col}" stroke-width="2"') + path("M15 15 L20 20", stroke=col),
     "send": path("M4 11 L20 4 L14 20 L11 13 Z", stroke=col),
     "save": path("M6 4 H18 V20 L12 15 L6 20 Z", stroke=col),
     "like": path("M12 20 C3 14 2 8 6 5.5 C9 4 11 6 12 8 C13 6 15 4 18 5.5 C22 8 21 14 12 20 Z", stroke=col),
     "more": circ(12, 5, 2, col) + circ(12, 12, 2, col) + circ(12, 19, 2, col),
     "back": path("M15 5 L8 12 L15 19", stroke=col, sw=2.4),
     "close": path("M6 6 L18 18 M18 6 L6 18", stroke=col),
     "photo": path("M4 7 H8 L10 4.5 H14 L16 7 H20 V19 H4 Z", stroke=col) + circ(12, 13, 3.5, "none", f'stroke="{col}" stroke-width="2"'),
     "video": rect(3, 6, 12, 12, "none", 2, f'stroke="{col}" stroke-width="2"') + path("M15 10 L21 7 V17 L15 14", stroke=col),
     "text": path("M5 7 V5 H19 V7 M12 5 V19 M9 19 H15", stroke=col),
     "chat": path("M4 5 H20 V16 H10 L5 20 V16 H4 Z", stroke=col),
     "pic": rect(4, 4, 16, 16, "none", 3, f'stroke="{col}" stroke-width="2"') + path("M4 17 L10 11 L15 16 L17 14 L20 17", stroke=col) + circ(15.5, 8.5, 1.5, col),
     "zip": path("M4 7 H20 V20 H4 Z M3 4 H21 V7 H3 Z M10 11 H14", stroke=col),
     "edit": path("M5 19 L6 15 L16 5 L19 8 L9 18 Z", stroke=col),
    }[kind]
    k = s / 24
    return f'<g id="{nid(FRAME[0] + " / icon " + kind + " " + str(round(x)) + " " + str(round(y)))}" transform="translate({x - s/2:g},{y - s/2:g}) scale({k:.4f})">{d}</g>'

# ---------------------------------------------------------------- stickers (own shapes and faces)
def _poly(pts):
    return "M" + " L".join(f"{x:.1f} {y:.1f}" for x, y in pts) + " Z"

def shape_path(kind):  # in a 100 box
    if kind == "circle": return "M50 6 C75 6 94 25 94 50 C94 75 75 94 50 94 C25 94 6 75 6 50 C6 25 25 6 50 6 Z"
    if kind == "blob":   return "M30 10 C55 0 92 14 92 44 C92 62 100 88 70 92 C48 96 18 96 10 74 C2 52 8 20 30 10 Z"
    if kind == "square": return "M28 10 H72 C86 10 90 16 90 30 V72 C90 86 84 90 72 90 H28 C14 90 10 84 10 72 V30 C10 16 16 10 28 10 Z"
    if kind == "heart":  return "M50 92 C20 74 5 55 7 34 C9 12 38 4 50 24 C62 4 91 12 93 34 C95 55 80 74 50 92 Z"
    if kind == "cloud":  return "M24 82 C2 80 2 48 22 46 C18 18 52 8 64 28 C86 18 100 42 88 56 C102 68 92 84 76 82 Z"
    if kind == "drop":   return "M50 5 C62 28 86 46 86 64 C86 82 70 94 50 94 C30 94 14 82 14 64 C14 46 38 28 50 5 Z"
    if kind == "hex":    return _poly([(50, 5), (90, 28), (90, 72), (50, 95), (10, 72), (10, 28)])
    if kind == "star":
        return _poly([(50 + (48 if i % 2 == 0 else 31) * math.sin(i * math.pi / 8), 50 - (48 if i % 2 == 0 else 31) * math.cos(i * math.pi / 8)) for i in range(16)])

def face(mood, ink):
    eye = lambda x: circ(x, 42, 5, ink)
    if mood == "happy": return eye(36) + eye(64) + path("M34 56 Q50 76 66 56 Z", ink)
    if mood == "angry": return path("M28 32 L44 40 M72 32 L56 40", stroke=ink, sw=5) + circ(37, 46, 4, ink) + circ(63, 46, 4, ink) + path("M36 66 Q50 54 64 66", stroke=ink, sw=5)
    if mood == "sad":   return eye(36) + eye(64) + path("M36 68 Q50 56 64 68", stroke=ink, sw=5) + path("M68 48 Q76 60 68 62 Q60 60 68 48 Z", "#3E9BFF")
    if mood == "love":
        h = lambda x: path(f"M{x} 50 C{x-12} 42 {x-9} 31 {x} 38 C{x+9} 31 {x+12} 42 {x} 50 Z", "#D6246E")
        return h(36) + h(64) + path("M38 60 Q50 72 62 60", stroke=ink, sw=5)
    if mood == "wink":  return eye(36) + path("M57 42 Q64 36 71 42", stroke=ink, sw=5) + path("M38 60 Q52 74 66 58", stroke=ink, sw=5)
    if mood == "sleep": return path("M29 44 Q36 50 43 44 M57 44 Q64 50 71 44", stroke=ink, sw=5) + circ(50, 63, 6, ink)

STICKERS = [  # shape, fill, ink, mood, caption
    ("blob", "#FFD23F", "#201800", "happy", "arre!"),
    ("circle", "#FF6B5E", "#2A0500", "angry", "hatt"),
    ("cloud", "#7EC8FF", "#062238", "sad", "yaar"),
    ("heart", "#FF9CC7", "#3A0620", "love", "uff"),
    ("square", "#8BE3A5", "#06301A", "wink", "chill"),
    ("drop", "#B9A6FF", "#1B0B55", "sleep", "so ja"),
    ("star", "#FFA53B", "#2E1400", "happy", "party!"),
    ("hex", "#5FE0D0", "#04302B", "wink", "chai?"),
    ("blob", "#FF8A65", "#2C0D00", "sleep", "kal"),
    ("square", "#F2E36B", "#262200", "sad", "bas kar"),
    ("circle", "#C7F36B", "#1B2600", "love", "sahi"),
    ("cloud", "#FFC1A1", "#3A1300", "happy", "lol"),
]
DARK_ONE = ("circle", "#15160F", "#E8E8E0", "wink", "raat")
WHITE_ONE = ("square", "#FFFFFF", "#1D1E19", "happy", "doodh")

def sticker(i, x, y, size, caption=True, edge=True, spec=None, name=None):
    shape, fill, ink, mood, cap = spec or STICKERS[i % len(STICKERS)]
    k = size / 100
    d = shape_path(shape)
    b = ''
    if edge:
        b += path(d, "#FFFFFF", "#FFFFFF", 10) + path(d, "none", "#00000022", 1)
    b += path(d, fill) + face(mood, ink)
    if caption and size >= 60:
        w = len(cap) * 9 + 14
        b += rect(50 - w / 2, 78, w, 20, "#FFFFFF" if edge else fill, 10)
        b += text(50, 93, cap, 15, "#12130F" if edge else ink, "#FFFFFF" if edge else fill, 700, "middle")
    nm = name or f"{FRAME[0]} / sticker {cap} {round(x)} {round(y)}"
    return f'<g id="{nid(nm)}" transform="translate({x:g},{y:g}) scale({k:.4f})">{b}</g>'

# ---------------------------------------------------------------- shared parts
def N(part):
    return f"{FRAME[0]} / {part}"

def statusbar(p, w=360):
    return g(N("status bar"), text(20, 20, "9:41", 12, p["text"], p["bg"], 700)
             + rect(w - 44, 10, 22, 11, p["text"], 3) + rect(w - 64, 12, 12, 9, p["text"], 2))

def search(p, y, hint, x=16, w=328, avatar=False):
    sw = w - (56 if avatar else 0)
    b = rect(x, y, sw, 48, p["card"], 24) + icon("search", x + 24, y + 24, p["text2"], p["card"], 20)
    b += text(x + 44, y + 29, hint, 14, p["text2"], p["card"])
    if avatar:
        b += circ(x + w - 24, y + 24, 24, p["card"]) + sticker(4, x + w - 44, y + 4, 40, False)
        b += circ(x + w - 9, y + 39, 9, p["primary"]) + icon("edit", x + w - 9, y + 39, p["on_primary"], p["primary"], 12)
    return g(N("search"), b)

TABS = [("home", "Home"), ("discover", "Discover"), ("plus", ""), ("mine", "Mine"), ("profile", "Profile")]

def dock(p, sel, y, w=360, shape=None, h=68, label="tabs"):
    shape = shape or p["shape"]
    cell = w / 5
    b = rect(0, y, w, h, p["surface"]) + rect(0, y, w, 1, p["line"])
    cy = y + h / 2
    for i, (key, lab) in enumerate(TABS):
        cx = cell * i + cell / 2
        if key == "plus":
            b += circ(cx, cy - 6, 25, p["plus_bg"]) + icon("plus", cx, cy - 6, p["plus_fg"], p["plus_bg"], 28)
            continue
        on = key == sel
        ic, lc, under = p["text2"], p["text2"], p["surface"]
        t = ''
        if on:
            ic, lc, under = p["on_tab"], p["on_tab"], p["tab"]
            if shape == "pill":     # today: only the icon sits on the pill
                t += rect(cx - 24, cy - 24, 48, 28, p["tab"], 14)
                lc = p["text"]
            elif shape == "wide":
                t += rect(cx - 33, cy - 25, 66, 50, p["tab"], 25)
            elif shape == "squircle":
                t += rect(cx - 27, cy - 27, 54, 54, p["tab"], 17)
            elif shape == "full":
                t += rect(cell * i, y + 1, cell, h - 1, p["tab"])
        t += icon(key, cx, cy - 10, ic, under, 22)
        t += text(cx, cy + 18, lab, 11, lc, p["surface"] if (on and shape == "pill") else under, 700 if on else 600, "middle")
        b += g(N(f"{label} / {lab}"), t)
    return g(N(label), b)

def tile(p, i):
    return p["tiles"][i % len(p["tiles"])]

def grid(p, y, cols, count, gap=8, pad=6, tiled=True, x=12, w=336, start=0, r=14, name="grid"):
    c = (w - gap * (cols - 1)) / cols
    b = ''
    for n in range(count):
        cx, cy = x + (n % cols) * (c + gap), y + (n // cols) * (c + gap)
        if tiled:
            b += rect(cx, cy, c, c, tile(p, n + start), r)
        b += sticker(start + n, cx + pad, cy + pad, c - 2 * pad)
    return g(N(name), b)

def frame(name, p, body, w=360, h=800):
    FRAME[0] = name
    inner = body()
    cid = "clip_" + "".join(ch if ch.isalnum() else "_" for ch in name)
    clip = f'<defs><clipPath id="{cid}">{rect(0, 0, w, h, "#FFFFFF")}</clipPath></defs>'
    return (name, w, h, g(name, clip + f'<g clip-path="url(#{cid})">' + rect(0, 0, w, h, p["bg"], 0) + inner + '</g>'))

def moods(p, y, w=360):
    names = ["LOL", "Gussa", "Sad", "Love", "Chai"]
    ids = [0, 1, 2, 3, 7]
    cell = (w - 24) / 5
    b = ''
    for n, (lab, i) in enumerate(zip(names, ids)):
        cx = 12 + cell * n + cell / 2
        b += circ(cx, y + 30, 30, tile(p, n)) + sticker(i, cx - 24, y + 6, 48, False)
        b += text(cx, y + 78, lab, 12, p["text"], p["bg"], 600, "middle")
    return g(N("mood circles"), b)

def heading(p, y, s, x=16):
    return text(x, y, s, 18, p["text"], p["bg"], 700)

def pill(p, x, y, w, label, ic=None, filled=True, name=None, h=48):
    bg, fg = (p["primary"], p["on_primary"]) if filled else (p["card"], p["text"])
    b = rect(x, y, w, h, bg, h / 2)
    if ic:
        tw = len(label) * 7.6 + 26
        sx = x + (w - tw) / 2
        b += icon(ic, sx + 10, y + h / 2, fg, bg, 20) + text(sx + 26, y + h / 2 + 5, label, 14, fg, bg, 700)
    else:
        b += text(x + w / 2, y + h / 2 + 5, label, 14, fg, bg, 700, "middle")
    return g(N(name or f"button {label}"), b)

# ---------------------------------------------------------------- screens
def home(p, shape=None, joined=False):
    def body():
        b = statusbar(p) + search(p, 34, "Search stickers", avatar=True) + moods(p, 96)
        b += heading(p, 214, "Ready to send")
        b += grid(p, 228, 3, 12, name="ready to send")
        return b + dock(p, "home", 732, shape=shape)
    return body

def chips(p, y, labels=("For you", "Moving", "Chai", "Office", "Yaari")):
    x, b = 16, ''
    for n, lab in enumerate(labels):
        w = len(lab) * 7.4 + 24
        if x + w > 348: break
        bg, fg = (p["primary"], p["on_primary"]) if n == 0 else (p["card"], p["text"])
        b += rect(x, y, w, 32, bg, 16) + text(x + w / 2, y + 21, lab, 13, fg, bg, 600, "middle")
        x += w + 8
    return g(N("chips"), b)

def pack_strip(p, y, title="Monday mood", x=12, w=336):
    b = rect(x + 12, y, w - 24, 12, p["line"], 6) + rect(x + 6, y + 5, w - 12, 12, p["text2"], 8, 'opacity="0.35"')
    b += rect(x, y + 10, w, 100, p["card"], 16)
    b += text(x + 12, y + 32, title, 14, p["text"], p["card"], 700)
    b += text(x + w - 12, y + 32, "12 stickers", 12, p["text2"], p["card"], 600, "end")
    for n in range(5):
        b += sticker(n + 6, x + 12 + n * 63, y + 42, 56, False)
    return g(N("pack strip " + title), b)

def discover(p):
    def body():
        b = statusbar(p) + search(p, 34, "Search stickers and packs") + chips(p, 94)
        b += grid(p, 138, 3, 6, name="stickers")
        b += pack_strip(p, 372)
        b += grid(p, 492, 3, 6, start=6, name="more stickers")
        return b + dock(p, "discover", 732)
    return body

def actions_bar(p, y, w=360, label="action bar", h=76):
    b = rect(0, y, w, h, p["surface"]) + rect(0, y, w, 1, p["line"])
    cw = (w - 48) / 4
    b += pill(p, 12, y + (h - 48) / 2, cw, "Like", "like", False)
    b += pill(p, 24 + cw, y + (h - 48) / 2, cw, "Save", "save", False)
    b += pill(p, 36 + 2 * cw, y + (h - 48) / 2, w - 48 - 2 * cw, "Send", "send", True)
    return g(N(label), b)

def sticker_top(p, art_y, art, w=360, pack=True):
    b = icon("back", 28, 46, p["text"], p["bg"], 24) + icon("more", w - 28, 46, p["text"], p["bg"], 22)
    b += rect((w - art) / 2 - 10, art_y, art + 20, art + 20, tile(p, 0), 24)
    b += sticker(0, (w - art) / 2, art_y + 10, art, name=N("big sticker"))
    return g(N("sticker"), b)

def pack_row(p, y, w=360):
    b = rect(12, y, w - 24, 56, p["card"], 16)
    narrow = w < 360
    if not narrow:
        b += sticker(6, 20, y + 8, 40, False)
    b += text(24 if narrow else 68, y + 33, "Monday mood", 14, p["text"], p["card"], 700)
    b += pill(p, w - 160 if narrow else w - 176, y + 4, 142 if narrow else 158, "Add to WhatsApp", name="add pack", h=48)
    return g(N("pack row"), b)

def open_sticker(p):
    def body():
        b = statusbar(p) + sticker_top(p, 72, 230) + pack_row(p, 334)
        b += heading(p, 418, "More like this") + grid(p, 432, 3, 9, gap=6, name="more like this")
        return b + rect(0, 724, 360, 76, p["bg"]) + actions_bar(p, 724)
    return body

def create_menu(p):
    def body():
        b = statusbar(p) + search(p, 34, "Search stickers") + grid(p, 96, 3, 3)
        b += rect(0, 0, 360, 800, "#000000", 0, 'opacity="0.55"')
        sheet = p["surface"]
        s = rect(0, 210, 360, 610, sheet, 28) + rect(160, 220, 40, 4, p["text2"], 2)
        s += text(16, 256, "Make a sticker", 20, p["text"], sheet, 700)
        dark = p["mode"] == "dark"
        # two tiles: solid colours, full-strength text, a folded corner that stands out on the tile and on the sheet
        for x, title, sub, ic, fill, on in (
                (16, "Photo", "Cut out + caption", "photo", p["tab"] if p["name"] != "1 Ink & Lime" or not dark else p["primary"],
                 p["on_tab"] if p["name"] != "1 Ink & Lime" or not dark else p["on_primary"]),
                (184, "Video / GIF", "A moving sticker", "video", p["primary"], p["on_primary"])):
            t = path(f"M{x+14} 272 H{x+146} Q{x+160} 272 {x+160} 286 V378 L{x+136} 402 H{x+14} Q{x} 402 {x} 388 V286 Q{x} 272 {x+14} 272 Z", fill)
            flap = on
            check(f"fold on {title} tile", flap, fill, 3.0)
            t += path(f"M{x+160} 378 L{x+136} 402 V386 Q{x+136} 378 {x+144} 378 Z", flap)
            t += icon(ic, x + 30, 302, on, fill, 32)
            t += text(x + 14, 356, title, 18, on, fill, 700) + text(x + 14, 376, sub, 12, on, fill, 600)
            s += g(N(f"card {title}"), t)
        rows = [("text", "Text sticker", "Type a line and pick a look"), ("chat", "Reply to a chat", "Find a sticker from a screenshot"),
                ("pic", "Use pictures as they are", "Photos and memes from this phone"), ("zip", "Open a sticker file", "A sticker pack or ZIP"),
                ("save", "Bring in WhatsApp stickers", "Pack names come along")]
        for n, (ic, title, sub) in enumerate(rows):
            y = 414 + n * 72
            t = rect(16, y, 328, 64, p["card"], 14) + rect(28, y + 10, 44, 44, p["bg"], 10) + icon(ic, 50, y + 32, p["text"], p["bg"], 24)
            t += text(84, y + 28, title, 15, p["text"], p["card"], 700) + text(84, y + 47, sub, 12, p["text2"], p["card"])
            s += g(N(f"row {title}"), t)
        return b + g(N("menu sheet"), s)
    return body

def grid_screen(p, variant):
    def body():
        b = statusbar(p) + search(p, 34, "Search stickers")
        specs = [0, 1, "D", 2, "W", 3, 4, 5, 6, 7, 8, 9, 10, 11, 0, 1, 2, 3]
        def put(s, x, y, size):
            if s == "D": return sticker(0, x, y, size, edge=False, spec=DARK_ONE)
            if s == "W": return sticker(0, x, y, size, edge=False, spec=WHITE_ONE)
            return sticker(s, x, y, size)
        t = ''
        top = 94
        if variant == "today":
            c = (336 - 16) / 3
            for n, s in enumerate(specs[:15]):
                x, y = 12 + (n % 3) * (c + 8), top + (n // 3) * (c + 8)
                t += rect(x, y, c, c, tile(p, n), 14) + put(s, x + 6, y + 6, c - 12)
        elif variant in ("bare", "soft"):
            c = (360 - 4) / 3
            for n, s in enumerate(specs[:15]):
                x, y = (n % 3) * (c + 2), top + (n // 3) * (c + 2)
                if variant == "soft":
                    soft = p["tiles"][0] if len(p["tiles"]) == 1 else p["card"]
                    t += rect(x, y, c, c, soft, 4)
                t += put(s, x + 5, y + 5, c - 10)
        else:  # mixed sizes, 2 dp
            c = (360 - 4) / 3
            big = 2 * c + 2
            cells = [(0, 0, 2), (2, 0, 1), (2, 1, 1), (0, 2, 1), (1, 2, 1), (2, 2, 1), (0, 3, 1), (1, 3, 2), (0, 4, 1), (0, 5, 1), (1, 5, 1), (2, 5, 1)]
            order = [0, "D", "W", 1, 2, 3, 4, 6, 5, 7, 8, 9]
            soft = p["tiles"][0] if len(p["tiles"]) == 1 else p["card"]
            for (col, row, span), s in zip(cells, order):
                x, y = col * (c + 2), top + row * (c + 2)
                size = big if span == 2 else c
                t += rect(x, y, size, size, soft, 4) + put(s, x + 6, y + 6, size - 12)
        b += g(N("grid"), t)
        return b + dock(p, "mine", 732)
    return body

def tabs_screen(p, shape, mode):
    return home(p, shape=shape)

# ---- question 4: where the actions go on an open sticker
def sticker_nav(p, variant, w=360, h=800, note=False):
    def body():
        b = statusbar(p, w)
        short = h < 700
        art = 150 if short else 230
        art_y = 66 if short else 72
        b += sticker_top(p, art_y, art, w)
        y = art_y + art + 30
        if variant == "attached":
            cw = 72
            x0 = (w - (3 * cw + 16)) / 2
            t = ''
            for n, (ic, lab) in enumerate((("like", "Like"), ("save", "Save"), ("send", "Send"))):
                bg, fg = (p["primary"], p["on_primary"]) if lab == "Send" else (p["card"], p["text"])
                x = x0 + n * (cw + 8)
                t += rect(x, y - 6, cw, 52, bg, 18) + icon(ic, x + cw / 2, y + 10, fg, bg, 20) + text(x + cw / 2, y + 36, lab, 12, fg, bg, 700, "middle")
            b += g(N("actions on the sticker"), t)
            y += 60
        b += pack_row(p, y, w)
        y += 72
        bottom = {"bar": 76, "tabs+row": 128, "attached": 64}[variant]
        limit = h - bottom
        t = heading(p, y + 14, "More like this")
        cols = 3
        c = (w - 24 - 12) / cols
        rows = max(0, math.ceil((limit - (y + 24)) / (c + 6)))
        t += grid(p, y + 24, cols, cols * rows, gap=6, w=w - 24, name="more like this")
        b += t
        b += rect(0, limit, w, bottom, p["bg"])
        if variant == "bar":
            b += actions_bar(p, h - 76, w)
        elif variant == "tabs+row":
            b += actions_bar(p, h - 128, w, h=64) + dock(p, "discover", h - 64, w, h=64)
        else:
            b += dock(p, "discover", h - 64, w, h=64)
        if note:
            lab = {"bar": "Bottom uses 76 of 568", "tabs+row": "Bottom uses 128 of 568", "attached": "Bottom uses 64 of 568"}[variant]
            b += g(N("note"), rect(w / 2 - 89, 34, 178, 24, p["text"], 12) + text(w / 2, 50, lab, 12, p["bg"], p["text"], 700, "middle"))
        return b
    return body

# ---- question 5: which screen opens first
def ready_row(p, y):
    b = heading(p, y + 14, "Ready to send")
    for n in range(4):
        x = 12 + n * 86
        b += rect(x, y + 24, 78, 78, tile(p, n), 14) + sticker(n, x + 5, y + 29, 68)
    return g(N("ready to send row"), b)

def first_a(p):
    def body():
        b = statusbar(p) + search(p, 34, "Search stickers and packs") + ready_row(p, 94) + chips(p, 212)
        b += grid(p, 256, 3, 6, start=4, name="stickers") + pack_strip(p, 490) + grid(p, 610, 3, 3, start=2, name="more")
        return b + dock(p, "discover", 732)
    return body

def first_joined(p):
    def body():
        b = statusbar(p) + search(p, 34, "Search stickers", avatar=True) + moods(p, 96) + ready_row(p, 190)
        b += heading(p, 328, "New today") + grid(p, 342, 3, 6, start=4, name="new stickers") + pack_strip(p, 576)
        b += grid(p, 694, 3, 3, start=1, name="more")
        # three tabs plus create: Home and Discover are one
        items = [("home", "Home", 45), ("plus", "", 135), ("mine", "Mine", 225), ("profile", "Profile", 315)]
        d = rect(0, 732, 360, 68, p["surface"]) + rect(0, 732, 360, 1, p["line"])
        for key, lab, cx in items:
            if key == "plus":
                d += circ(cx, 760, 25, p["plus_bg"]) + icon("plus", cx, 760, p["plus_fg"], p["plus_bg"], 28)
                continue
            fg, bg = (p["on_tab"], p["tab"]) if key == "home" else (p["text2"], p["surface"])
            if key == "home":
                d += rect(cx - 30, 739, 60, 54, p["tab"], 18)
            d += icon(key, cx, 756, fg, bg) + text(cx, 784, lab, 11, fg, bg, 700, "middle")
        return b + g(N("tabs"), d)
    return body

# ---- question 6: the profile card
def profile(p, idea):
    def body():
        card = p["card"]
        b = statusbar(p)
        bg_for_text = card
        t = rect(12, 40, 336, 132, card, 22)
        if idea == "picture":
            t += path("M12 152 C70 134 120 158 180 144 C240 128 290 146 348 116 V150 Q348 172 326 172 H34 Q12 172 12 150 Z", p["tab"])
            t += circ(312, 66, 16, "#FFD23F")
            t += sticker(7, 284, 100, 48, False) + sticker(3, 236, 118, 40, False)
        t += circ(58, 100, 34, p["bg"]) + sticker(4, 30, 72, 56, False)
        t += circ(82, 124, 12, p["primary"]) + icon("edit", 82, 124, p["on_primary"], p["primary"], 14)
        t += text(108, 95, "Riya", 20, p["text"], bg_for_text, 700) + text(108, 116, "Tap photo to edit", 12, p["text2"], bg_for_text)
        if idea == "count":
            t += text(330, 104, "248", 36, p["text"], card, 700, "end") + text(330, 126, "stickers saved", 12, p["text2"], card, 600, "end")
        elif idea == "gullak":
            t += path("M266 98 C250 112 252 148 274 150 H314 C336 148 338 112 322 98 Z", "#B4572C")
            t += rect(276, 88, 36, 12, "#8F411F", 5) + rect(282, 111, 24, 5, "#3A1505", 2)
            t += circ(294, 70, 11, "#FFD23F", 'stroke="#8A6500" stroke-width="2"')
            t += text(294, 138, "62", 16, "#FFFFFF", "#B4572C", 700, "middle") + text(294, 166, "62 of 100", 12, p["text"], card, 700, "middle")
        elif idea == "pet":
            c = "#FFB55C"
            t += path("M262 96 L258 66 L282 80 Z M326 96 L330 66 L306 80 Z", c)
            t += circ(294, 108, 34, c) + circ(282, 102, 4.5, "#2A1500") + circ(306, 102, 4.5, "#2A1500")
            t += path("M289 114 L294 119 L299 114 Z", "#2A1500") + path("M294 119 Q288 128 282 122 M294 119 Q300 128 306 122", stroke="#2A1500", sw=2)
            t += text(294, 162, "Momo is happy", 12, p["text"], card, 700, "middle")
        b += g(N("profile card " + idea), t)
        stats = [("248", "Stickers"), ("9", "Packs"), ("31", "Likes")]
        if idea == "count": stats = [("12", "Made by you"), ("9", "Packs"), ("31", "Likes")]
        s = ''
        for n, (num, lab) in enumerate(stats):
            x = 12 + n * 114
            s += rect(x, 184, 108, 64, card, 16) + text(x + 54, 212, num, 20, p["text"], card, 700, "middle") + text(x + 54, 233, lab, 12, p["text2"], card, 600, "middle")
        b += g(N("numbers"), s)
        rows = [("save", "Back up your stickers"), ("chat", "Reply to a chat"), ("edit", "Settings"), ("more", "Help")]
        r = ''
        for n, (ic, lab) in enumerate(rows):
            y = 264 + n * 64
            r += rect(12, y, 336, 56, card, 14) + icon(ic, 40, y + 28, p["text"], card) + text(68, y + 33, lab, 15, p["text"], card, 600)
        b += g(N("rows"), r)
        return b + dock(p, "profile", 732)
    return body

# ---------------------------------------------------------------- rows (one per question)
def short(n):
    return n

def build_rows():
    rows = []
    # 1 palettes
    lines = []
    for key in PALETTES:
        frames = []
        for mode in MODES:
            p = PALETTES[key][mode]
            label = "Today" if key == "Today" else f"Palette {key}"
            for screen, fn in (("Home", home), ("Discover", discover), ("Open sticker", open_sticker), ("Plus menu", create_menu)):
                frames.append(frame(f"{label} / {screen} / {mode}", p, fn(p)))
        lines.append(frames)
    rows.append(("1 Palettes", "1. Choose the colours (task 35): today, Ink & Lime, Grape Soda or Mirchi Mango",
                 "Each line is one palette: light screens first, then dark. The + menu has solid cards so it reads in every palette.", lines))
    base = PALETTES["1 Ink & Lime"]
    # 2 grid
    lines = []
    for mode in MODES:
        p = base[mode]
        lines.append([frame(f"Grid {lab} / {mode}", p, grid_screen(p, v)) for v, lab in
                      (("today", "A today 8dp boxed"), ("bare", "B 2dp no border"), ("soft", "C 2dp soft tile"), ("mixed", "D mixed sizes"))])
    rows.append(("2 Grid", "2. Choose the grid (task 34): A today, B 2 dp bare, C 2 dp soft tile, D mixed sizes",
                 "One dark and one white sticker without a cut-out edge show where edges vanish.", lines))
    # 3 active tab
    lines = []
    for mode in MODES:
        p = base[mode]
        lines.append([frame(f"Tab {lab} / {mode}", p, tabs_screen(p, s, mode)) for s, lab in
                      (("pill", "A today pill"), ("wide", "B rounder pill"), ("squircle", "C rounded square"), ("full", "D whole tab filled"))])
    rows.append(("3 Active tab", "3. Choose the shape of the selected tab: A today, B rounder pill, C rounded square, D whole tab",
                 "Same palette (Ink & Lime) so only the shape changes.", lines))
    # 4 open sticker bottom
    lines = []
    variants = (("bar", "A today action bar"), ("tabs+row", "B tabs and action row"), ("attached", "C tabs, actions on sticker"))
    for mode in MODES:
        p = base[mode]
        lines.append([frame(f"Sticker bottom {lab} / {mode}", p, sticker_nav(p, v)) for v, lab in variants])
    p = base["light"]
    lines.append([frame(f"Sticker bottom {lab} / short 320x568", p, sticker_nav(p, v, 320, 568, True), 320, 568) for v, lab in variants])
    rows.append(("4 Sticker bottom", "4. Open sticker: A actions replace tabs, B tabs plus action row, C tabs with actions on the sticker",
                 "Third line: a short 320 x 568 phone. B spends 128 dp at the bottom, A 76, C 64.", lines))
    # 5 first screen
    lines = []
    for mode in MODES:
        p = base[mode]
        lines.append([frame(f"First screen A Discover with Ready to send / {mode}", p, first_a(p)),
                      frame(f"First screen B new person sees Discover / {mode}", p, discover(p)),
                      frame(f"First screen B with stickers sees Home / {mode}", p, home(p)),
                      frame(f"First screen C joined / {mode}", p, first_joined(p))])
    rows.append(("5 First screen", "5. Choose what opens first (task 29): A, B (two screens) or C",
                 "A: Discover starts with Ready to send. B: Discover for a new person, Home for one with stickers. C: one joined screen.", lines))
    # 6 profile card
    lines = []
    for mode in MODES:
        p = base[mode]
        lines.append([frame(f"Profile {lab} / {mode}", p, profile(p, v)) for v, lab in
                      (("count", "A saved count"), ("gullak", "B gullak"), ("pet", "C drawn pet"), ("picture", "D background picture"))])
    rows.append(("6 Profile card", "6. Choose what fills the right side of the profile card: A count, B gullak, C pet, D picture",
                 "All can be worked out on the phone, without a network.", lines))
    return rows

def sheet(title, sub, lines):
    FRAME[0] = "sheet"
    gapx, y, body, maxw = 48, 110, '', 0
    for line in lines:
        x = 40
        hh = 0
        for name, w, h, svg in line:
            body += text(x, y - 12, name, 11 if w < 360 else 12, "#33342E", "#E5E5E5", 700)
            body += f'<g transform="translate({x},{y})">{svg}</g>'
            x += w + gapx
            hh = max(hh, h)
        maxw = max(maxw, x)
        y += hh + 64
    width, height = max(maxw, 1500), y
    head = text(40, 44, title, 28, "#15160F", "#E5E5E5", 700) + text(40, 72, sub, 16, "#33342E", "#E5E5E5")
    return width, height, rect(0, 0, width, height, "#E5E5E5") + g(f"{title[:2]} heading", head) + body

def svg_doc(w, h, body):
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{w:g}" height="{h:g}" viewBox="0 0 {w:g} {h:g}">{body}</svg>\n'

def fname(s):
    return s.replace(" / ", " - ").replace("/", "-").replace("&", "and")

def main():
    rows = build_rows()
    fdir = os.path.join(OUT, "frames")
    os.makedirs(fdir, exist_ok=True)
    allbody, ty, tw, count = '', 0, 0, 0
    for key, title, sub, lines in rows:
        for line in lines:
            for name, w, h, svg in line:
                count += 1
                open(os.path.join(fdir, fname(name) + ".svg"), "w", encoding="utf-8").write(svg_doc(w, h, svg))
        w, h, body = sheet(title, sub, lines)
        open(os.path.join(OUT, f"row {key}.svg"), "w", encoding="utf-8").write(svg_doc(w, h, body))
        allbody += g(f"Row {key}", body, 0, ty)
        ty += h + 120
        tw = max(tw, w)
    open(os.path.join(OUT, "all-rows.svg"), "w", encoding="utf-8").write(svg_doc(tw, ty, allbody))
    bad = [c for c in CHECKS if c[2] < c[3]]
    print("frames", count, "contrast checks", len(CHECKS), "failed", len(bad))
    seen = set()
    for f, what, r, need, fg, bg in bad:
        k = (what.split(' "')[0], fg, bg)
        if k not in seen:
            seen.add(k)
            print(f"  {r:.2f} < {need} {fg} on {bg}: {what} in {f}")
    print("lowest passing text", min(c[2] for c in CHECKS if c[3] == 4.5 and c[2] >= 4.5))

if __name__ == "__main__":
    main()
