#!/usr/bin/env python3
"""Visual-direction mockups: game screen, portrait/landscape x light/dark.

Run: python3 design/directions/gen.py  (needs rsvg-convert, Poppins font)
Outputs <n>-<name>.svg/.png next to this file.
"""
import pathlib
import subprocess

OUT = pathlib.Path(__file__).parent

SHAPES = {
    "I": [(0, 0), (1, 0), (2, 0), (3, 0)],
    "O": [(0, 0), (1, 0), (0, 1), (1, 1)],
    "T": [(1, 0), (0, 1), (1, 1), (2, 1)],
    "S": [(1, 0), (2, 0), (0, 1), (1, 1)],
    "Z": [(0, 0), (1, 0), (1, 1), (2, 1)],
    "J": [(0, 0), (0, 1), (1, 1), (2, 1)],
    "L": [(2, 0), (0, 1), (1, 1), (2, 1)],
}

GRID = ["." * 10] * 15 + [
    ".SS.......",
    "SS...OO.L.",
    "JZZ..OO.L.",
    "JJZZ.TLLL.",
    "IIIIZTTJJ.",
]
ACTIVE = ("T", [(4, 6), (3, 7), (4, 7), (5, 7)])
HOLD, NEXT = "I", ["L", "S", "J"]
SCORE, LEVEL, LINES = "12,480", "7", "52"


def drop(cells):
    d = 0
    while all(r + d + 1 < 20 and GRID[r + d + 1][c] == "." for c, r in cells):
        d += 1
    return [(c, r + d) for c, r in cells]


def shade(hex_, f):
    h = hex_.lstrip("#")
    rgb = [int(h[i:i + 2], 16) for i in (0, 2, 4)]
    rgb = [round(v + (255 - v) * f) if f > 0 else round(v * (1 + f)) for v in rgb]
    return "#" + "".join(f"{max(0, min(255, v)):02x}" for v in rgb)


DIRECTIONS = [
    {
        "id": "candy", "name": "Candy Pop",
        "tag": "Rounded jelly blocks, warm cream / plum, soft shadows. Playful, casual, kid-friendly.",
        "font": "Poppins",
        "light": dict(bg="#FFF4E8", board="#FFFFFF", grid="#EFE2D3", panel="#FFFFFF", text="#3A2E4A",
                      muted="#A796B4", accent="#FF6B81", deco=["#FFC93C", "#4CC9F0", "#B388FF"]),
        "dark": dict(bg="#1F1A2E", board="#2B2540", grid="#3B3456", panel="#2B2540", text="#F6EEFF",
                     muted="#8E83A8", accent="#FF8FA0", deco=["#FFC93C", "#4CC9F0", "#B388FF"]),
        "colors": dict(I="#4CC9F0", O="#FFC93C", T="#B388FF", S="#5FD38D", Z="#FF6B81", J="#5B7CFA", L="#FF9F43"),
    },
    {
        "id": "neon", "name": "Neon Minimal",
        "tag": "Flat geometric cells, thin grid, glow in dark mode. Focused, arcade, 'pro' feel.",
        "font": "Poppins",
        "light": dict(bg="#F3F5FA", board="#FFFFFF", grid="#E7EBF3", panel="#FFFFFF", text="#0F172A",
                      muted="#8A94A8", accent="#2F6BFF",
                      colors=dict(I="#00B8D9", O="#F5B800", T="#A23BEB", S="#10C26B", Z="#F0386B", J="#2F6BFF", L="#FF7A00")),
        "dark": dict(bg="#070B14", board="#0C1220", grid="#172036", panel="#0C1220", text="#E8F0FF",
                     muted="#5E6B88", accent="#00E5FF",
                     colors=dict(I="#00E5FF", O="#FFE14D", T="#D65CFF", S="#3DFF8F", Z="#FF3D7F", J="#4D8DFF", L="#FF9F1C")),
    },
    {
        "id": "paper", "name": "Paper Craft",
        "tag": "Matte cut-paper tiles with offset shadows, earthy muted palette. Calm, cozy, relaxing.",
        "font": "Poppins",
        "light": dict(bg="#EFE9DD", board="#FAF6EE", grid="#E3DCCD", panel="#FAF6EE", text="#3B342C",
                      muted="#9A8F7E", accent="#DB7B69"),
        "dark": dict(bg="#1E1C1A", board="#2A2724", grid="#38332E", panel="#2A2724", text="#EDE6DA",
                     muted="#8A8174", accent="#E08B7C"),
        "colors": dict(I="#6FAFC2", O="#E8B957", T="#A88BC4", S="#8CB77F", Z="#DB7B69", J="#5E7FAE", L="#E0975A"),
    },
    {
        "id": "lcd", "name": "Pocket LCD",
        "tag": "Monochrome handheld LCD, pieces told apart by pixel glyphs. Retro, nostalgic, colorblind-safe.",
        "font": "DejaVu Sans Mono",
        "light": dict(bg="#D8DCC6", board="#C2CE9C", grid="#1F2A14", panel="#C2CE9C", text="#1F2A14",
                      muted="#56653A", accent="#1F2A14",
                      colors=dict(I="#1F2A14", O="#3C4A28", T="#1F2A14", S="#56653A", Z="#3C4A28", J="#56653A", L="#1F2A14")),
        "dark": dict(bg="#0B0906", board="#191207", grid="#FFB547", panel="#191207", text="#FFB547",
                     muted="#9C6E26", accent="#FFB547",
                     colors=dict(I="#FFB547", O="#D98E1F", T="#FFB547", S="#A86A12", Z="#D98E1F", J="#A86A12", L="#FFB547")),
    },
    {
        "id": "glass", "name": "Aurora Glass",
        "tag": "Frosted translucent blocks over drifting color blobs. Modern, airy, premium.",
        "font": "Poppins",
        "light": dict(bg="#F6F0FF", board="#FFFFFF", grid="#FFFFFF", panel="#FFFFFF", text="#2A2440",
                      muted="#7D7596", accent="#8B6CFF", deco=["#FFB4C8", "#A8D8FF", "#C8B6FF"]),
        "dark": dict(bg="#0E0B1C", board="#FFFFFF", grid="#FFFFFF", panel="#FFFFFF", text="#F1EEFF",
                     muted="#8C86A8", accent="#A78BFA", deco=["#6D28D9", "#0EA5E9", "#DB2777"]),
        "colors": dict(I="#38BDF8", O="#FBBF24", T="#A78BFA", S="#34D399", Z="#FB7185", J="#6366F1", L="#FB923C"),
    },
]

LCD_GLYPH = dict(I="ring", O="solid", T="dot", S="ring", Z="dot", J="solid", L="cross")


def rect(x, y, w, h, fill, rx=0, extra=""):
    return f'<rect x="{x:.1f}" y="{y:.1f}" width="{w:.1f}" height="{h:.1f}" rx="{rx:.1f}" fill="{fill}" {extra}/>'


class Frame:
    def __init__(self, d, mode, pid):
        self.d, self.mode, self.p = d, mode, pid
        self.t = d[mode]
        self.dark = mode == "dark"
        self.colors = self.t.get("colors") or d["colors"]
        self.style = d["id"]

    # ---- primitives -------------------------------------------------------
    def block(self, x, y, s, piece, ghost=False):
        c, st, dk = self.colors[piece], self.style, self.dark
        if st == "candy":
            g = max(1.0, s * 0.06); w = s - 2 * g; r = w * 0.3
            if ghost:
                return rect(x + g, y + g, w, w, c, r, f'opacity="{0.28 if dk else 0.22}"')
            return "".join([
                rect(x + g, y + g, w, w, c, r),
                rect(x + g, y + g + w * 0.55, w, w * 0.45, "#000", r, 'opacity="0.10"'),
                rect(x + g + w * 0.12, y + g + w * 0.1, w * 0.76, w * 0.36, "#fff", r * 0.8, 'opacity="0.30"'),
                f'<circle cx="{x + g + w * 0.28:.1f}" cy="{y + g + w * 0.27:.1f}" r="{w * 0.09:.1f}" fill="#fff" opacity="0.8"/>',
            ])
        if st == "neon":
            g = max(0.8, s * 0.05); w = s - 2 * g
            if ghost:
                return rect(x + g + 0.7, y + g + 0.7, w - 1.4, w - 1.4, "none", 2,
                            f'stroke="{c}" stroke-width="1.3" stroke-dasharray="3 2" opacity="0.6"')
            if dk:
                return (f'<g filter="url(#{self.p}glow)">'
                        + rect(x + g + 0.8, y + g + 0.8, w - 1.6, w - 1.6, c, 2.5, f'fill-opacity="0.22" stroke="{c}" stroke-width="1.6"')
                        + rect(x + g + w * 0.32, y + g + w * 0.32, w * 0.36, w * 0.36, c, 1)
                        + "</g>")
            return rect(x + g, y + g, w, w, c, 2.5) + rect(x + g + w * 0.3, y + g + w * 0.3, w * 0.4, w * 0.4, "#fff", 1, 'opacity="0.28"')
        if st == "paper":
            g = max(1.0, s * 0.06); w = s - 2 * g
            if ghost:
                return rect(x + g + 0.6, y + g + 0.6, w - 1.2, w - 1.2, "none", 2.5, f'stroke="{c}" stroke-width="1.3" opacity="0.55"')
            return "".join([
                rect(x + g + s * 0.07, y + g + s * 0.09, w, w, shade(c, -0.45), 2.5, f'opacity="{0.6 if dk else 0.45}"'),
                rect(x + g, y + g, w, w, c, 2.5),
                rect(x + g + 1, y + g + 1, w - 2, max(1.2, s * 0.08), "#fff", 1, 'opacity="0.28"'),
            ])
        if st == "lcd":
            g = max(0.7, s * 0.05); w = s - 2 * g
            if ghost:
                return rect(x + g, y + g, w, w, c, 0, 'opacity="0.18"')
            out = rect(x + g, y + g, w, w, c)
            glyph, bg = LCD_GLYPH[piece], self.t["board"]
            i1 = w * 0.2
            if glyph == "ring":
                out += rect(x + g + i1, y + g + i1, w - 2 * i1, w - 2 * i1, bg)
            elif glyph == "dot":
                out += rect(x + g + i1, y + g + i1, w - 2 * i1, w - 2 * i1, bg)
                out += rect(x + g + w * 0.38, y + g + w * 0.38, w * 0.24, w * 0.24, c)
            elif glyph == "cross":
                out += rect(x + g + w * 0.42, y + g + i1, w * 0.16, w - 2 * i1, bg)
                out += rect(x + g + i1, y + g + w * 0.42, w - 2 * i1, w * 0.16, bg)
            else:  # solid with highlight corner
                out += rect(x + g + i1, y + g + i1, w * 0.18, w * 0.18, bg)
            return out
        # glass
        g = max(1.0, s * 0.06); w = s - 2 * g; r = w * 0.26
        if ghost:
            return rect(x + g, y + g, w, w, c, r, f'fill-opacity="0.16" stroke="{c}" stroke-opacity="0.55" stroke-width="1"')
        return "".join([
            rect(x + g, y + g, w, w, c, r, f'fill-opacity="{0.72 if dk else 0.80}" stroke="#fff" stroke-opacity="{0.35 if dk else 0.7}" stroke-width="1"'),
            rect(x + g + w * 0.1, y + g + w * 0.08, w * 0.8, w * 0.34, "#fff", r * 0.7, f'opacity="{0.28 if dk else 0.42}"'),
        ])

    def surface(self, x, y, w, h, kind="panel", rx=None):
        st, t, dk = self.style, self.t, self.dark
        R = lambda default: default if rx is None else rx
        if st == "candy":
            return rect(x, y, w, h, t[kind], R(18 if kind == "board" else 16), f'filter="url(#{self.p}sh)"')
        if st == "neon":
            return rect(x, y, w, h, t[kind], R(10), f'stroke="{t["accent"] if kind == "board" else t["grid"]}" stroke-opacity="{0.45 if kind == "board" else 1}" stroke-width="1"')
        if st == "paper":
            return (rect(x + 3, y + 4, w, h, "#000", R(6), f'opacity="{0.35 if dk else 0.07}"')
                    + rect(x, y, w, h, t[kind], R(6), f'stroke="{t["grid"]}" stroke-width="1"'))
        if st == "lcd":
            return rect(x, y, w, h, t[kind], R(3), f'stroke="{t["text"]}" stroke-width="2"')
        return rect(x, y, w, h, "#fff", R(18 if kind == "board" else 16),
                    f'fill-opacity="{0.07 if dk else 0.45}" stroke="#fff" stroke-opacity="{0.16 if dk else 0.8}" stroke-width="1.2"')

    def button(self, icon, cx, cy, sz):
        """Round thumb button with a stroked icon: left, right, down, drop, cw, ccw."""
        k = sz / 44
        st = f'fill="none" stroke="{self.t["text"]}" stroke-width="{2.4 * k:.1f}" stroke-linecap="round" stroke-linejoin="round"'
        pts = lambda *p: " ".join(f"{cx + a * k:.1f},{cy + b * k:.1f}" for a, b in p)
        paths = {
            "left": f'<polyline points="{pts((4, -8), (-4, 0), (4, 8))}" {st}/>',
            "right": f'<polyline points="{pts((-4, -8), (4, 0), (-4, 8))}" {st}/>',
            "down": f'<polyline points="{pts((-8, -4), (0, 4), (8, -4))}" {st}/>',
            "drop": f'<polyline points="{pts((-8, -7), (0, 1), (8, -7))}" {st}/><line x1="{cx - 8 * k:.1f}" y1="{cy + 8 * k:.1f}" x2="{cx + 8 * k:.1f}" y2="{cy + 8 * k:.1f}" {st}/>',
            "cw": f'<path d="M{cx + 6.1 * k:.1f},{cy - 5.1 * k:.1f} A{8 * k:.1f},{8 * k:.1f} 0 1 1 {cx - 1.4 * k:.1f},{cy - 7.9 * k:.1f}" {st}/>'
                  f'<polyline points="{pts((-1.8, -12), (2.4, -8), (-1.8, -4))}" {st}/>',
        }
        paths["ccw"] = f'<g transform="translate({2 * cx:.1f},0) scale(-1,1)">{paths["cw"]}</g>'
        return self.surface(cx - sz / 2, cy - sz / 2, sz, sz, rx=sz / 2) + paths[icon]

    def label(self, x, y, txt, size=8.5, anchor="start"):
        t = self.t
        txt = txt.upper()
        return (f'<text x="{x:.1f}" y="{y:.1f}" font-family="{self.d["font"]}" font-size="{size}" font-weight="600" '
                f'letter-spacing="1.3" fill="{t["muted"]}" text-anchor="{anchor}">{txt}</text>')

    def value(self, x, y, txt, size=20, anchor="start", weight=700):
        return (f'<text x="{x:.1f}" y="{y:.1f}" font-family="{self.d["font"]}" font-size="{size}" font-weight="{weight}" '
                f'fill="{self.t["text"]}" text-anchor="{anchor}">{txt}</text>')

    def mini(self, piece, cx, cy, s):
        cells = SHAPES[piece]
        w = (max(c for c, _ in cells) + 1) * s
        h = (max(r for _, r in cells) + 1) * s
        return "".join(self.block(cx - w / 2 + c * s, cy - h / 2 + r * s, s, piece) for c, r in cells)

    def pause(self, x, y, sz=36):
        bars = rect(x + sz * 0.36, y + sz * 0.3, sz * 0.1, sz * 0.4, self.t["text"], 1.5) + \
               rect(x + sz * 0.54, y + sz * 0.3, sz * 0.1, sz * 0.4, self.t["text"], 1.5)
        return self.surface(x, y, sz, sz) + bars

    def board(self, x, y, s):
        st, t = self.style, self.t
        W, H = 10 * s, 20 * s
        pad = {"candy": 8, "neon": 5, "paper": 6, "lcd": 6, "glass": 8}[st]
        out = [self.surface(x - pad, y - pad, W + 2 * pad, H + 2 * pad, "board")]
        if st == "candy":
            out += [f'<circle cx="{x + (c + .5) * s:.1f}" cy="{y + (r + .5) * s:.1f}" r="{max(.8, s * .05):.1f}" fill="{t["grid"]}"/>'
                    for r in range(20) for c in range(10)]
        elif st == "neon":
            out += [f'<line x1="{x + c * s}" y1="{y}" x2="{x + c * s}" y2="{y + H}" stroke="{t["grid"]}" stroke-width="0.7"/>' for c in range(1, 10)]
            out += [f'<line x1="{x}" y1="{y + r * s}" x2="{x + W}" y2="{y + r * s}" stroke="{t["grid"]}" stroke-width="0.7"/>' for r in range(1, 20)]
        elif st == "lcd":
            out += [rect(x + c * s + s * .05, y + r * s + s * .05, s * .9, s * .9, t["grid"], 0, 'opacity="0.06"')
                    for r in range(20) for c in range(10)]
        elif st == "glass":
            out += [rect(x + c * s, y, s, H, "#fff", 0, f'opacity="{0.025 if self.dark else 0.18}"') for c in range(0, 10, 2)]
        piece, cells = ACTIVE
        out += [self.block(x + c * s, y + r * s, s, piece, ghost=True) for c, r in drop(cells)]
        out += [self.block(x + c * s, y + r * s, s, ch) for r, row in enumerate(GRID) for c, ch in enumerate(row) if ch != "."]
        out += [self.block(x + c * s, y + r * s, s, piece) for c, r in cells]
        return "".join(out)

    def background(self, w, h):
        t = self.t
        out = [rect(0, 0, w, h, t["bg"])]
        if self.style == "glass":
            for (fx, fy, fr), col in zip([(0.15, 0.2, 0.55), (0.9, 0.55, 0.5), (0.35, 0.95, 0.5)], t["deco"]):
                r = fr * min(w, h)
                out.append(f'<circle cx="{fx * w:.0f}" cy="{fy * h:.0f}" r="{r:.0f}" fill="{col}" opacity="{0.55 if self.dark else 0.75}" filter="url(#{self.p}blur)"/>')
        if self.style == "candy" and h > w:  # landscape sides are thumb zones
            for i, (fx, fy) in enumerate([(0.08, 0.95), (0.92, 0.9), (0.06, 0.45), (0.95, 0.35)]):
                col = t["deco"][i % 3]
                out.append(f'<circle cx="{fx * w:.0f}" cy="{fy * h:.0f}" r="{6 + 3 * (i % 3)}" fill="{col}" opacity="{0.35 if self.dark else 0.45}"/>')
        return "".join(out)

    def defs(self, sw, sh):
        p = self.p
        return f"""<defs>
<clipPath id="{p}clip"><rect width="{sw}" height="{sh}" rx="30"/></clipPath>
<filter id="{p}sh" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur in="SourceAlpha" stdDeviation="6"/><feOffset dy="4"/>
<feComponentTransfer><feFuncA type="linear" slope="{0.45 if self.dark else 0.14}"/></feComponentTransfer><feMerge><feMergeNode/><feMergeNode in="SourceGraphic"/></feMerge></filter>
<filter id="{p}glow" x="-60%" y="-60%" width="220%" height="220%"><feGaussianBlur stdDeviation="2.2" result="b"/><feMerge><feMergeNode in="b"/><feMergeNode in="SourceGraphic"/></feMerge></filter>
<filter id="{p}blur" x="-50%" y="-50%" width="200%" height="200%"><feGaussianBlur stdDeviation="38"/></filter>
</defs>"""

    # ---- screens -----------------------------------------------------------
    def portrait(self):
        sw, sh = 304, 674
        t = self.t
        o = [self.background(sw, sh)]
        o.append(self.value(22, 19, "9:41", 11.5, weight=600))
        o.append(rect(sw - 40, 9, 20, 10, "none", 2.5, f'stroke="{t["text"]}" stroke-width="1.2"') + rect(sw - 38, 11, 13, 6, t["text"], 1))
        o.append(rect(sw - 58, 11, 3, 7, t["text"], 1) + rect(sw - 53, 9, 3, 9, t["text"], 1))
        # top bar
        o.append(self.pause(14, 34))
        o.append(self.label(sw / 2, 45, "Score", anchor="middle"))
        o.append(self.value(sw / 2, 68, SCORE, 22, "middle"))
        o.append(self.label(sw - 14, 47, f"Level {LEVEL}", 9, "end"))
        o.append(self.label(sw - 14, 63, f"Lines {LINES}", 9, "end"))
        # hold / next
        o.append(self.surface(14, 84, 72, 52))
        o.append(self.label(24, 98, "Hold", 7.5))
        o.append(self.mini(HOLD, 50, 117, 10))
        o.append(self.surface(96, 84, 194, 52))
        o.append(self.label(106, 98, "Next", 7.5))
        for i, pc in enumerate(NEXT):
            o.append(self.mini(pc, 140 + i * 52, 117, 10 if i == 0 else 8.5))
        o.append(self.board(32, 152, 24))
        o.append(rect(sw / 2 - 54, sh - 12, 108, 4, t["text"], 2, 'opacity="0.35"'))
        return sw, sh, "".join(o)

    def landscape(self):
        sw, sh = 674, 304
        o = [self.background(sw, sh)]
        o.append(self.pause(20, 18))
        o.append(self.surface(152, 16, 92, 64))
        o.append(self.label(162, 31, "Hold", 7.5))
        o.append(self.mini(HOLD, 198, 55, 10))
        o.append(self.label(244, 110, "Score", anchor="end"))
        o.append(self.value(244, 132, SCORE, 20, "end"))
        o.append(self.label(244, 160, "Level", anchor="end"))
        o.append(self.value(244, 178, LEVEL, 15, "end"))
        o.append(self.label(244, 204, "Lines", anchor="end"))
        o.append(self.value(244, 222, LINES, 15, "end"))
        o.append(self.surface(430, 16, 92, 176))
        o.append(self.label(440, 31, "Next", 7.5))
        for i, pc in enumerate(NEXT):
            o.append(self.mini(pc, 476, 64 + i * 48, 10 if i == 0 else 8.5))
        o.append(self.board(267, 12, 14))
        # thumb zones: move/soft-drop left, rotate/hard-drop right (hold = tap the Hold card)
        o.append(self.button("left", 40, 228, 44) + self.button("right", 100, 228, 44) + self.button("down", 70, 276, 40))
        o.append(self.button("drop", 634, 172, 40) + self.button("cw", 628, 236, 54) + self.button("ccw", 566, 262, 44))
        return sw, sh, "".join(o)

    def phone(self, orient, ox, oy):
        sw, sh, body = self.portrait() if orient == "portrait" else self.landscape()
        b = 8
        return (f'<g transform="translate({ox},{oy})">'
                f'{rect(0, 0, sw + 2 * b, sh + 2 * b, "#141416", 38)}'
                f'{rect(1.5, 1.5, sw + 2 * b - 3, sh + 2 * b - 3, "none", 37, "stroke=\"#3a3a40\" stroke-width=\"1.5\"")}'
                f'<g transform="translate({b},{b})">{self.defs(sw, sh)}<g clip-path="url(#{self.p}clip)">{body}</g></g></g>')


def sheet(n, d):
    W, H = 1490, 880
    parts = [rect(0, 0, W, H, "#E6E6EC")]
    parts.append(f'<text x="40" y="54" font-family="Poppins" font-size="28" font-weight="700" fill="#18181C">{n} · {d["name"]}</text>')
    parts.append(f'<text x="40" y="84" font-family="Poppins" font-size="15" fill="#55555E">{d["tag"]}</text>')
    places = [("portrait", "light", 40, 120), ("portrait", "dark", 400, 120),
              ("landscape", "light", 760, 120), ("landscape", "dark", 760, 490)]
    for orient, mode, x, y in places:
        f = Frame(d, mode, f"{d['id']}{orient[0]}{mode}")
        parts.append(f.phone(orient, x, y))
        ly = y + (706 if orient == "portrait" else 340) - 2
        parts.append(f'<text x="{x + 4}" y="{ly + 22}" font-family="Poppins" font-size="13" font-weight="600" fill="#55555E">'
                     f'{orient.title()} · {mode.title()}</text>')
    svg = f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">{"".join(parts)}</svg>'
    stem = OUT / f"{n}-{d['id']}"
    stem.with_suffix(".svg").write_text(svg)
    subprocess.run(["rsvg-convert", "-z", "1.5", str(stem.with_suffix(".svg")), "-o", str(stem.with_suffix(".png"))], check=True)
    return stem.with_suffix(".png")


if __name__ == "__main__":
    for i, d in enumerate(DIRECTIONS, 1):
        print(sheet(i, d))
