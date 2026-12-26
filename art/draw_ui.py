"""Draws every sprite of the mod's interface, pixel by pixel, and writes them into the resources.

Run: python art/draw_ui.py      (standard library only)
"""
import json, os, struct, zlib

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "client", "resources", "assets", "spotcam", "textures", "gui", "sprites")
OUTLINE = "1d1a36"
# lip (thick bottom side), mid, light, sheen
RAMPS = {
    "blue": ("30409f", "4a7ce2", "74b0f3", "a9d8fb"),
    "green": ("1f6b55", "46a844", "7dcc56", "b9ea88"),
    "orange": ("b5472c", "ec862c", "f7b247", "fddc8a"),
    "red": ("8d2549", "d8414f", "ef736b", "f9b1a4"),
    "lavender": ("4d4672", "857fb4", "aca8d1", "d6d4ee"),
    "pink": ("822a78", "d24e93", "ec82b0", "fabbd2"),
}


def rgb(c):
    return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))


def mix(a, b, t):
    a, b = rgb(a), rgb(b)
    return "".join("%02x" % round(x + (y - x) * t) for x, y in zip(a, b))


class Canvas:
    def __init__(self, w, h):
        self.w, self.h, self.px = w, h, {}

    def set(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[x, y] = c

    def save(self, name, border=None):
        rows = b""
        for y in range(self.h):
            rows += b"\0"
            for x in range(self.w):
                c = self.px.get((x, y))
                rows += bytes(rgb(c) + (255,)) if c else b"\0\0\0\0"

        def chunk(kind, data):
            return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

        os.makedirs(OUT, exist_ok=True)
        path = os.path.join(OUT, name + ".png")
        with open(path, "wb") as f:
            f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", self.w, self.h, 8, 6, 0, 0, 0)))
            f.write(chunk(b"IDAT", zlib.compress(rows, 9)) + chunk(b"IEND", b""))
        if border:
            left, top, right, bottom = border
            scaling = {"type": "nine_slice", "width": self.w, "height": self.h, "border": {"left": left, "top": top, "right": right, "bottom": bottom}}
            with open(path + ".mcmeta", "w", newline="\n") as f:
                json.dump({"gui": {"scaling": scaling}}, f)


def inset(y, h, steps=(4, 2, 1, 1)):
    """How far the rounded corner cuts into row y."""
    d = min(y, h - 1 - y)
    return steps[d] if d < len(steps) else 0


def shape(w, h, steps=(4, 2, 1, 1)):
    return {(x, y) for y in range(h) for x in range(inset(y, h, steps), w - inset(y, h, steps))}


def edge(points):
    return {(x, y) for x, y in points if any((x + dx, y + dy) not in points for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))}


def button(name, ramp, state):
    w, h = 46, 20
    lip, mid, light, sheen = ramp
    if state == "hover":
        lip, mid, light, sheen = mix(lip, mid, 0.35), mix(mid, light, 0.65), mix(light, sheen, 0.65), mix(sheen, "ffffff", 0.55)
    c = Canvas(w, h)
    body = shape(w, h)
    rim = edge(body)
    drop = 2 if state == "pressed" else 0
    top, bottom = 1 + drop, 14 + drop      # the face; what is below it is the thick side
    for x, y in body:
        if (x, y) in rim:
            c.set(x, y, OUTLINE)
        elif y < top:
            c.set(x, y, mix(lip, OUTLINE, 0.35))
        elif y > bottom:
            c.set(x, y, lip if y < h - 2 else mix(lip, OUTLINE, 0.3))
        else:
            row = y - top
            slant = x + row
            streak = 15 <= slant < 21 or 23 <= slant < 25 or 45 <= slant < 48
            if row == 0:
                color = sheen
            elif row < 3:      # the light band ends above the text, so the text sits on one calm colour
                color = sheen if streak else light
            elif row < 13:
                color = mix(mid, light, 0.4) if streak else mid
            else:
                color = light
            c.set(x, y, color)
    if state != "pressed":
        # Two unmatched glints, top left and bottom right.
        for x, y in ((5, 3), (6, 3), (7, 3), (4, 4), (9, 3), (w - 4, 11), (w - 5, 12)):
            c.set(x, y, "ffffff")
    c.save("button_%s_%s" % (name, state), (26, 7, 14, 8))


def panel():
    w = h = 28
    c = Canvas(w, h)
    body = shape(w, h)
    rim = edge(body)
    inner = edge(body - rim)
    for x, y in body:
        if (x, y) in rim:
            c.set(x, y, OUTLINE)
        elif y >= h - 4:
            c.set(x, y, "28254d")
        elif (x, y) in inner and y < 6:
            c.set(x, y, "5b578f")
        else:
            c.set(x, y, "3a3768")
    c.save("panel", (8, 8, 8, 8))


def frame(name, ramp):
    lip, mid, light, sheen = ramp
    w = h = 24
    c = Canvas(w, h)
    for y in range(h):
        for x in range(w):
            d = min(x, y, w - 1 - x, h - 1 - y)
            if d > 3 or (x, y) in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
                continue
            if d in (0, 3):
                color = OUTLINE
            elif y == 1 or (x == 1 and y < h - 2):
                color = sheen
            elif y >= h - 3 and x > 0:
                color = lip if y == h - 2 else mid
            else:
                color = light
            c.set(x, y, color)
    c.save(name, (8, 8, 8, 8))


def knob(name, ramp):
    lip, mid, light, sheen = ramp
    w = h = 11
    c = Canvas(w, h)
    body = shape(w, h, (3, 1, 1))
    rim = edge(body)
    for x, y in body:
        color = OUTLINE if (x, y) in rim else lip if y >= 8 else light if y < 5 else mid
        c.set(x, y, color)
    for x, y in ((3, 2), (4, 2), (2, 3), (3, 3)):
        c.set(x, y, "ffffff")
    c.set(8, 6, sheen)
    c.save(name)


def corners(name, ramp):
    """Chunky viewfinder corners, one sprite for each corner so the light always comes from above."""
    lip, mid, light, sheen = ramp
    n, t = 18, 5
    for key, fx, fy in (("tl", 0, 0), ("tr", 1, 0), ("bl", 0, 1), ("br", 1, 1)):
        c = Canvas(n, n)
        base = {(x, y) for y in range(n) for x in range(n) if x < t or y < t} - {(0, 0), (n - 1, 0), (0, n - 1), (n - 1, t - 1), (t - 1, n - 1)}
        points = {(n - 1 - x if fx else x, n - 1 - y if fy else y) for x, y in base}
        rim = edge(points)
        for x, y in points:
            if (x, y) in rim:
                c.set(x, y, OUTLINE)
            elif (x, y - 1) in rim:
                c.set(x, y, sheen)
            elif (x, y + 1) in rim:
                c.set(x, y, mid)
            else:
                c.set(x, y, light)
        c.save("%s_%s" % (name, key))


ICONS = {
    "aim": "....#....|..#####..|.##...##.|.#.....#.|##..#..##|.#.....#.|.##...##.|..#####..|....#....",
    "here": "...###...|..#####..|..##.##..|..#####..|...###...|....#....|....#....|.#..#..#.|..#####..",
    "eye": ".........|..#####..|.#######.|##..#..##|#..###..#|##..#..##|.#######.|..#####..|.........",
    "eye_off": ".........|.........|#.......#|##.....##|.#######.|..#.#.#..|.#..#..#.|.........|.........",
    "trash": "...###...|#########|.........|.#######.|.#.#.#.#.|.#.#.#.#.|.#.#.#.#.|.#######.|..#####..",
    "photo": "#########|#.......#|#.##....#|#.##..#.#|#....##.#|#.#.####.|#######.#|#########|.........",
    "place": ".#.......|###......|.#...###.|.#....##.|.#...#.#.|.#..#....|.#.#...#.|.########|.......#.",
    "plus": ".........|...###...|...###...|.#######.|.#######.|.#######.|...###...|...###...|.........",
    "paste": "..#####..|###...###|#..###..#|#.......#|#.#####.#|#.......#|#.###...#|#.......#|#########",
    "share": ".......##|.....####|...##..##|.##......|##.......|.##......|...##..##|.....####|.......##",
    "pin": "...####..|....##...|....##...|...####..|..######.|.########|....##...|....#....|...#.....",
    "turn": "...####.#|..#....##|.#....###|.#.......|.#.......|.#......#|..#....#.|...####..|.........",
    "shape_square": "#########|#########|##.....##|##.....##|##.....##|##.....##|##.....##|#########|#########",
    "shape_portrait": ".#######.|.#######.|.##...##.|.##...##.|.##...##.|.##...##.|.##...##.|.#######.|.#######.",
    "shape_wide": ".........|#########|#########|##.....##|##.....##|##.....##|#########|#########|.........",
    "shape_round": "...###...|.#######.|.##...##.|##.....##|##.....##|##.....##|.##...##.|.#######.|...###...",
    "shape_heart": ".........|.###.###.|##.###.##|##..#..##|##.....##|.##...##.|..##.##..|...###...|....#....",
    "check": ".........|.......##|......###|.....###.|##..###..|######...|.####....|..##.....|.........",
    "cross": ".........|##.....##|.##...##.|..##.##..|...###...|..##.##..|.##...##.|##.....##|.........",
}


def icons():
    for name, art in ICONS.items():
        rows = art.split("|")
        assert len(rows) == 9 and all(len(r) == 9 for r in rows), name
        c = Canvas(9, 9)
        for y, row in enumerate(rows):
            for x, p in enumerate(row):
                if p == "#":
                    c.set(x, y, "ffffff")
        c.save("icon_" + name)


def card(name, ramp):
    lip, mid, light, sheen = ramp
    n = 30
    c = Canvas(n, n)
    for y in range(n):
        for x in range(n):
            d = min(x, y, n - 1 - x, n - 1 - y)
            if d > 2 or (x, y) in ((0, 0), (n - 1, 0), (0, n - 1), (n - 1, n - 1)):
                if d > 2:
                    c.set(x, y, "28254d")
                continue
            c.set(x, y, OUTLINE if d != 1 else sheen if y == 1 else lip if y == n - 2 else light)
    c.save(name)


def track(name, colors):
    top, mid, low = colors
    w, h = 16, 7
    c = Canvas(w, h)
    body = shape(w, h, (2, 1))
    rim = edge(body)
    for x, y in body:
        c.set(x, y, OUTLINE if (x, y) in rim else top if y == 1 else low if y == h - 2 else mid)
    c.save(name, (4, 3, 4, 3))


def icon():
    """The mod's own picture: a heart of blocks caught in a viewfinder, with one block still on its way in."""
    n = 64
    c = Canvas(n, n)
    tile = shape(n, n, (6, 4, 3, 2, 1, 1))
    rim = edge(tile)
    inner = edge(tile - rim)
    for x, y in tile:
        # Sky in flat bands, then a strip of grass whose edge steps like blocks do.
        grass = 47 + (x // 8 % 3 == 1)
        sky = "4a7ce2" if y < 13 else "5b93eb" if y < 25 else "74b0f3" if y < 38 else "a9d8fb"
        ground = "b9ea88" if y == grass else "7dcc56" if y < grass + 5 else "46a844"
        c.set(x, y, OUTLINE if (x, y) in rim else "a9d8fb" if (x, y) in inner and y < 8 else "1f6b55" if y >= n - 5 else ground if y >= grass else sky)

    def block(x0, y0, size, ramp):
        lip, mid, light, sheen = ramp
        for y in range(size):
            for x in range(size):
                edge_top, edge_low = y == 0 or x == 0, y == size - 1 or x == size - 1
                c.set(x0 + x, y0 + y, light if edge_top and not edge_low else lip if edge_low else mid)
        c.set(x0 + 1, y0 + 1, sheen)

    heart = (".oo.oo.", "oRRoRRo", "oRPRRRo", "oRRRRRo", ".oRRRo.", "..oRo..", "...o...")
    dark = ("120f26", "2a2650", "4a4580", "857fb4")
    pink = (RAMPS["pink"][1], RAMPS["pink"][3], "ffffff", "ffffff")
    for row, line in enumerate(heart):
        for column, piece in enumerate(line):
            if piece != "." and (row, column) != (4, 5):
                block(11 + column * 6, 11 + row * 6, 6, dark if piece == "o" else pink if piece == "P" else RAMPS["red"])
    block(44, 42, 8, dark)

    # Orange viewfinder corners, lit from above like every other sprite.
    lip, mid, light, sheen = RAMPS["orange"]
    arm, thick, low, high = 15, 5, 6, 57
    for fx in (0, 1):
        for fy in (0, 1):
            points = set()
            for a in range(arm):
                for t in range(thick):
                    for x, y in ((a, t), (t, a)):
                        points.add((high - x if fx else low + x, high - y if fy else low + y))
            line = edge(points)
            for x, y in points:
                c.set(x, y, OUTLINE if (x, y) in line else sheen if (x, y - 1) in line else lip if (x, y + 1) in line else light if y < 32 else mid)

    big = Canvas(n * 4, n * 4)
    for (x, y), color in c.px.items():
        for i in range(16):
            big.set(x * 4 + i % 4, y * 4 + i // 4, color)
    big.save("../../../icon")


for color, ramp in RAMPS.items():
    for state in ("normal", "hover", "pressed"):
        button(color, ramp, state)
panel()
frame("frame", RAMPS["lavender"])
frame("frame_active", RAMPS["orange"])
knob("knob", RAMPS["orange"])
corners("corner", RAMPS["lavender"])
corners("corner_active", RAMPS["orange"])
card("card", RAMPS["lavender"])
card("card_hover", ("857fb4", "aca8d1", "d6d4ee", "ffffff"))
card("card_active", RAMPS["orange"])
track("track", ("221f42", "28254d", "4d4672"))
track("track_fill", (RAMPS["orange"][2], RAMPS["orange"][1], RAMPS["orange"][0]))
plate = Canvas(16, 14)
body = shape(16, 14, (2, 1))
rim = edge(body)
for x, y in body:
    plate.set(x, y, OUTLINE if (x, y) in rim else "5b578f" if y == 1 else "28254d" if y == 12 else "3a3768")
plate.save("plate", (4, 4, 4, 4))
for name, line in (("field", "4d4672"), ("field_active", RAMPS["orange"][2])):
    c = Canvas(16, 18)
    body = shape(16, 18, (2, 1))
    rim = edge(body)
    for x, y in body:
        c.set(x, y, line if (x, y) in rim else "221f42" if y > 1 else OUTLINE)
    c.save(name, (4, 4, 4, 4))
icons()
icon()
print(len(os.listdir(OUT)), "files in", os.path.normpath(OUT).split("Spotcam")[-1])
