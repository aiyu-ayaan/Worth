# Worth logo concepts, round 1. 256 grid, one colour. Run: python3 gen.py
import math

def rrect(x, y, w, h, r):
    return (f"M{x+r},{y} H{x+w-r} A{r},{r} 0 0 1 {x+w},{y+r} V{y+h-r} A{r},{r} 0 0 1 {x+w-r},{y+h} "
            f"H{x+r} A{r},{r} 0 0 1 {x},{y+h-r} V{y+r} A{r},{r} 0 0 1 {x+r},{y} Z")

def circle(cx, cy, r):
    return f"M{cx-r},{cy} A{r},{r} 0 1 0 {cx+r},{cy} A{r},{r} 0 1 0 {cx-r},{cy} Z"

def offset_poly(pts, ds):
    """Move each edge i (pts[i] -> pts[i+1]) inward by ds[i]; return the new corners. Convex, clockwise on screen."""
    n = len(pts)
    lines = []
    for i in range(n):
        (x1, y1), (x2, y2) = pts[i], pts[(i + 1) % n]
        dx, dy = x2 - x1, y2 - y1
        L = math.hypot(dx, dy)
        nx, ny = -dy / L, dx / L  # inward normal for clockwise order (y down)
        lines.append(((x1 + nx * ds[i], y1 + ny * ds[i]), (dx, dy)))
    out = []
    for i in range(n):
        (p, d), (q, e) = lines[i - 1], lines[i]
        den = d[0] * e[1] - d[1] * e[0]
        t = ((q[0] - p[0]) * e[1] - (q[1] - p[1]) * e[0]) / den
        out.append((p[0] + d[0] * t, p[1] + d[1] * t))
    return out

def rounded_poly(pts, r):
    """Polygon with every corner rounded by radius r (convex, clockwise)."""
    n = len(pts)
    segs = []
    for i in range(n):
        a, b, c = pts[i - 1], pts[i], pts[(i + 1) % n]
        v1 = (a[0] - b[0], a[1] - b[1]); v2 = (c[0] - b[0], c[1] - b[1])
        l1, l2 = math.hypot(*v1), math.hypot(*v2)
        ang = math.acos((v1[0] * v2[0] + v1[1] * v2[1]) / (l1 * l2))
        t = r / math.tan(ang / 2)
        p1 = (b[0] + v1[0] / l1 * t, b[1] + v1[1] / l1 * t)
        p2 = (b[0] + v2[0] / l2 * t, b[1] + v2[1] / l2 * t)
        segs.append((p1, p2))
    d = f"M{segs[0][1][0]:.2f},{segs[0][1][1]:.2f}"
    for i in range(1, n + 1):
        p1, p2 = segs[i % n]
        d += f" L{p1[0]:.2f},{p1[1]:.2f} A{r},{r} 0 0 1 {p2[0]:.2f},{p2[1]:.2f}"
    return d + " Z"

# A - Cascade: the app's own waterfall. Salary (solid), EMIs and spend peel off (hollow), what's left lands solid.
W, G, R, T = 40, 12, 20, 11
xs = [24 + i * (W + G) for i in range(4)]
A_PARTS = {
    "income": rrect(xs[0], 32, W, 192, R),
    "emi":    rrect(xs[1], 32, W, 80, R) + " " + rrect(xs[1] + T, 32 + T, W - 2 * T, 80 - 2 * T, R - T),
    "spend":  rrect(xs[2], 112, W, 52, R) + " " + rrect(xs[2] + T, 112 + T, W - 2 * T, 52 - 2 * T, R - T),
    "left":   rrect(xs[3], 164, W, 60, R),
}

# B - Facet: worth as a cut stone; four facets = income, EMIs, spend, left. Gaps are real holes.
GAP, RB = 9, 7
T1, T2, RR, BT, LL = (84, 40), (172, 40), (224, 100), (128, 220), (32, 100)
M1, M2 = (106, 100), (150, 100)
OUTER_EDGES = {(T1, T2), (T2, RR), (RR, BT), (BT, LL), (LL, T1)}
def facet(pts):
    # Outer edges stay put, inner edges move in by half the gap; then round every corner.
    ds = [0 if (pts[i], pts[(i + 1) % len(pts)]) in OUTER_EDGES else GAP / 2 for i in range(len(pts))]
    return rounded_poly(offset_poly(pts, ds), RB)
B_PARTS = {
    "table": facet([T1, T2, M2, M1]),
    "left":  facet([LL, T1, M1]),
    "right": facet([T2, RR, M2]),
    "pav":   facet([RR, BT, LL]),
}

# C - Keep: sibling of Clavis's Sleeve. A coin settles into a pocket's notch: what you keep.
C_PARTS = {
    # Pocket x32..224 y104..204; notch r54 and coin r42 share the centre (128,104), so the gap is an even 12.
    "pocket": ("M44,104 H74 A54,54 0 0 0 182,104 H212 A12,12 0 0 1 224,116 V172 A32,32 0 0 1 192,204 "
               "H64 A32,32 0 0 1 32,172 V116 A12,12 0 0 1 44,104 Z"),
    "coin": circle(128, 104, 42) + " " + circle(128, 104, 15),
}

def svg(parts, title):
    d = " ".join(parts.values())
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256"><title>{title}</title>'
            f'<path fill="#000" fill-rule="evenodd" d="{d}"/></svg>\n')

if __name__ == "__main__":
    for name, parts in (("a-cascade", A_PARTS), ("b-facet", B_PARTS), ("c-keep", C_PARTS)):
        open(f"{name}.svg", "w").write(svg(parts, name))

# ---- Round 1b: replaces A (read as letters) and B (too close to an existing gem logo); C reworked ----
def scallop(cx, cy, R, a, n, start=0, end=360, steps=360):
    pts = []
    for i in range(steps + 1):
        t = math.radians(start + (end - start) * i / steps)
        r = R + a * math.cos(n * t)
        pts.append((cx + r * math.cos(t), cy + r * math.sin(t)))
    return pts

def poly(pts, close=True):
    return "M" + " L".join(f"{x:.2f},{y:.2f}" for x, y in pts) + (" Z" if close else "")

# D - Stack: three stones balanced, also a side-on coin stack. Built up, steady, calm.
D_PARTS = {
    "base": rrect(36, 168, 184, 48, 24),
    "mid":  rrect(58, 112, 124, 48, 24),
    "top":  circle(150, 76, 28),
}

# E - Share: the scalloped coin (MaterialShapes cookie, as today's icon) with your slice lifted out.
def share():
    cx, cy, R, a, n, gap, lift = 122, 138, 86, 4, 12, 9, 24
    # body: 270 deg of scalloped rim from 0 deg (east) clockwise to 270 (north), wedge NE removed
    body = [(cx, cy)] + scallop(cx, cy, R, a, n, 0, 270, 270)
    # wedge: rim from 270 to 360, moved out along the 315 deg bisector
    dx, dy = lift * math.cos(math.radians(315)), lift * math.sin(math.radians(315))
    wedge = [(cx + dx, cy + dy)] + [(x + dx, y + dy) for x, y in scallop(cx, cy, R, a, n, 270, 360, 90)]
    return {"body": poly(body), "slice": poly(wedge)}
E_PARTS = share()

# C2 - Keep: coin settles into a bowl-shaped pocket; solid coin, no hole, so it can't read as a lens.
C2_PARTS = {
    "pocket": "M40,112 H70 A58,58 0 0 0 186,112 H216 A88,88 0 0 1 40,112 Z",
    "coin": circle(128, 112, 46),
}

if __name__ == "__main__":
    for name, parts in (("d-stack", D_PARTS), ("e-share", E_PARTS), ("c-keep", C2_PARTS)):
        open(f"{name}.svg", "w").write(svg(parts, name))
