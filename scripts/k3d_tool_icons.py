"""Hand-drawn tool icons for k3d, in Meshcraft's visual language (32x32 tile, 2.25 px round strokes).

Each entry maps an icon name (as used in assets/icons.mapping.csv) to the SVG body of one tile.
Names listed here override the Meshcraft tile of the same name; names not listed keep Meshcraft's.
Colour roles: blue = geometry, orange = the operation / handles, green = result or helper,
purple = volumes and primitives, white = neutral.
"""
B, O, G, P, W = "#85caff", "#ffb66c", "#7fe0b0", "#c9a8ff", "#e6ecf2"
FB, FO, FG, FP = "#24425e", "#684828", "#1f5a46", "#4a3a72"


def p(d, s=B, f="none", extra=""):
    return f'<path d="{d}" stroke="{s}" fill="{f}" {extra}/>'


def c(x, y, r, s=B, f="none"):
    return f'<circle cx="{x}" cy="{y}" r="{r}" stroke="{s}" fill="{f}"/>'


def dot(x, y, col=O, r=2.2):
    return f'<circle cx="{x}" cy="{y}" r="{r}" stroke="{col}" fill="{col}"/>'


def sq(x, y, col=O, r=1.7):
    return f'<rect x="{x - r}" y="{y - r}" width="{2 * r}" height="{2 * r}" stroke="{col}" fill="{col}"/>'


def arrow(x1, y1, x2, y2, col=O, h=4):
    import math
    a = math.atan2(y2 - y1, x2 - x1)
    l = (x2 - h * math.cos(a - 0.5), y2 - h * math.sin(a - 0.5))
    r = (x2 - h * math.cos(a + 0.5), y2 - h * math.sin(a + 0.5))
    return p(f"M{x1} {y1}L{x2} {y2}M{l[0]:.1f} {l[1]:.1f}L{x2} {y2}L{r[0]:.1f} {r[1]:.1f}", col)


CUBE = "M16 5L25 10.5V21.5L16 27L7 21.5V10.5Z"
CUBE_IN = "M7 10.5L16 16L25 10.5M16 16V27"


def cube(col=B, fill="none", s=1.0, cx=16, cy=16):
    def t(x, y):
        return f"{cx + (x - 16) * s:.1f} {cy + (y - 16) * s:.1f}"
    outline = f"M{t(16,5)}L{t(25,10.5)}L{t(25,21.5)}L{t(16,27)}L{t(7,21.5)}L{t(7,10.5)}Z"
    inner = f"M{t(7,10.5)}L{t(16,16)}L{t(25,10.5)}M{t(16,16)}L{t(16,27)}"
    return p(outline, col, fill) + p(inner, col)


ICONS = {}

# ---- 2D construction -------------------------------------------------------------------------
ICONS["construction_line"] = p("M3 27L29 5", G, extra='stroke-dasharray="3 3.5"') + dot(6, 24.5, G) + dot(26, 7.5, G)
ICONS["rectangle"] = p("M5 9H27V23H5Z", B) + sq(5, 9) + sq(27, 23)
ICONS["surface_rect"] = p("M5 26L11 7H28L22 26Z", B, FB) + dot(11, 7) + dot(22, 26) + p("M3 29H30", W, extra='stroke-opacity="0.5"')
ICONS["quad"] = p("M5 22L9 7L27 10L24 26Z", B, FB) + dot(5, 22) + dot(9, 7) + dot(27, 10) + dot(24, 26)
ICONS["offset"] = p("M4 24L14 8L28 24", B) + p("M9 27L17 15L28 27", O, extra='stroke-dasharray="3 2.5"')
ICONS["double_line"] = p("M4 22L28 8", B) + p("M4 28L28 14", B) + p("M4 22V28M28 8V14", O)
ICONS["face_outline"] = p("M6 22L10 8L26 10L24 25Z", O, FB, 'stroke-width="3.2"') + p("M13 14L21 15L20 21L12 20Z", B, "none", 'stroke-width="1.5" stroke-opacity="0.7"')
ICONS["vectorial-text"] = (p("M7 26L16 5L25 26", W) + p("M10.5 19H21.5", W) + dot(7, 26, O, 1.8) + dot(16, 5, O, 1.8) + dot(25, 26, O, 1.8)
                           + p("M16 5L24 3M16 5L8 3", O, extra='stroke-width="1.5"'))

# ---- boolean / volumes -----------------------------------------------------------------------
ICONS["solid_union"] = p("M5 5H19V13H27V27H13V19H5Z", O, FO)
ICONS["solid_intersect"] = (p("M4 4H20V20H4Z", B, "none") + p("M12 12H28V28H12Z", B, "none") + p("M12 12H20V20H12Z", O, FO))
ICONS["solid_subtract"] = (p("M4 4H20V20H4Z", B, FB) + p("M12 12H28V28H12Z", O, "none", 'stroke-dasharray="3 2.5"')
                           + p("M12 12H20V20H12Z", "#17202b", "#17202b", 'stroke-width="0"') + p("M12 12H20M12 12V20", O))
ICONS["object_cut"] = (cube(B, FB, 0.62, 12, 14) + cube(P, "none", 0.62, 20, 19) + p("M3 29L29 3", O, extra='stroke-dasharray="2 2.5"'))
ICONS["mesh_intersection"] = (p("M3 12L13 7L22 12L12 17Z", B, FB) + p("M12 5L25 12V25L12 18Z", P, FP) + p("M12.5 9.5L18 12.5", O, extra='stroke-width="3"'))
ICONS["plane_section"] = cube(B, "none", 0.85) + p("M3 18L16 11L29 18L16 25Z", O, FO, 'fill-opacity="0.75"')
ICONS["cut_with_plane"] = (p("M5 6L15 4V19L5 21Z", B, FB) + p("M18 9L28 7V22L18 24Z", B, FB) + p("M16.5 2V28", O, extra='stroke-dasharray="2.5 2"'))

# ---- surfaces / sweeps -----------------------------------------------------------------------
ICONS["swipe_surface"] = p("M6 9C14 9 20 4 27 4V18C20 18 14 23 6 23Z", B, FB) + p("M6 9V23", O, extra='stroke-width="3.2"') + p("M27 4V18", O, extra='stroke-opacity="0.55"')
ICONS["extrude_swipe_3d"] = cube(B, "none", 0.7, 12, 18) + p("M18 14C22 12 24 8 28 5", O) + p("M28 5L24 5.5M28 5L27.5 9.5", O)
ICONS["ribbon_3d"] = p("M3 24C8 24 10 12 16 12S24 22 29 14", B) + p("M3 29C8 29 10 17 16 17S24 27 29 19", B) + p("M3 24V29M29 14V19", O)
ICONS["revolve"] = p("M10 5V27", W, extra='stroke-dasharray="2 2"') + p("M10 7C20 7 22 12 18 16S20 24 10 26", B, FB) + p("M13 3C22 3 29 8 29 16S22 29 13 29", O, extra='stroke-width="1.8"') + p("M13 29L16.5 26.5M13 29L16.3 31", O)

# ---- cut / boolean-ish helpers ---------------------------------------------------------------
ICONS["cut_holes"] = p("M4 6H28V26H4Z", B, FB) + c(16, 16, 5, O, "#17202b")
ICONS["cut_holes_2"] = p("M4 6H28V26H4Z", B, FB) + p("M10 11H17V21H10Z", O, "#17202b") + c(22, 16, 3.5, O, "#17202b")
ICONS["cut_out_3"] = p("M4 6H28V26H4Z", B, FB) + p("M9 10H23V22H9Z", O, "#17202b", 'stroke-dasharray="2.5 2"') + p("M3 29L9 22", O)

# ---- transform -------------------------------------------------------------------------------
ICONS["rotate"] = p("M7 18A9 9 0 1 1 16 25", B) + p("M7 18L3.5 14.5M7 18L10.5 14.5", B) + dot(16, 16, O, 2.5) + p("M16 16L24 11", O)
ICONS["rotate_2"] = p("M25 14A9 9 0 1 0 16 25", B) + p("M25 14L28.5 10.5M25 14L21.5 10.5", B) + dot(16, 16, O, 2.5) + p("M16 16L9 11", O)
ICONS["stretch"] = p("M5 24V8H15V24Z", B, FB) + p("M15 8H26V24H15Z", B, "none", 'stroke-dasharray="2 2.5"') + arrow(15, 16, 29, 16) + sq(15, 8) + sq(15, 24)
ICONS["skew"] = p("M5 24L10 8H20L15 24Z", B, FB) + p("M10 8H26L21 24H15", B, "none", 'stroke-dasharray="2 2.5"') + arrow(14, 5, 28, 5)
ICONS["stretch_scale"] = p("M6 26V14H18V26Z", B, FB) + p("M6 26V6H26V26", B, "none", 'stroke-dasharray="2 2.5"') + arrow(14, 18, 27, 6) + dot(6, 26, O, 2)
ICONS["stretch-rotate"] = p("M5 25V13H15V25Z", B, FB) + p("M15 25A11 11 0 0 0 27 12", O) + p("M27 12L28.5 16.5M27 12L23 14", O) + dot(5, 25, O, 2)

# ---- arrays ----------------------------------------------------------------------------------
def tiles(points, size=5, col=B):
    return "".join(f'<rect x="{x - size/2}" y="{y - size/2}" width="{size}" height="{size}" rx="1" stroke="{col}" fill="{FB}"/>' for x, y in points)

ICONS["multiple-copy-translate"] = tiles([(6, 16), (14, 16), (22, 16)]) + arrow(5, 25, 28, 25)
ICONS["multiple-copy-translate-planar"] = tiles([(7 + 8 * i, 7 + 8 * j) for i in range(3) for j in range(3)], 5) + arrow(4, 29, 28, 29)
ICONS["multiple-copy-translate-volumetric"] = cube(B, FB, 0.45, 10, 10) + cube(B, FB, 0.45, 22, 10) + cube(B, FB, 0.45, 10, 22) + cube(B, FB, 0.45, 22, 22) + arrow(4, 29, 28, 29)
import math
def ring(n, r=10, cx=16, cy=16):
    return [(cx + r * math.cos(2 * math.pi * k / n - math.pi / 2), cy + r * math.sin(2 * math.pi * k / n - math.pi / 2)) for k in range(n)]
ICONS["multiple-copy-planar-rotate"] = tiles(ring(6), 5) + dot(16, 16, O, 2.2)
ICONS["multiple-copy-helicoidal-rotate"] = tiles([(16 + 9 * math.cos(k * 1.3), 26 - k * 4.0) for k in range(6)], 4.5) + p("M16 3V29", O, extra='stroke-dasharray="2 2"')
ICONS["rotational_array"] = ICONS["multiple-copy-planar-rotate"]
ICONS["rotational_array_equalized"] = tiles(ring(8, 10), 4) + c(16, 16, 10, O) .replace('fill="none"', 'fill="none" stroke-dasharray="1.5 2.5"') + dot(16, 16, O, 2)
ICONS["helical_array"] = ICONS["multiple-copy-helicoidal-rotate"]
ICONS["helical_array_equalized"] = tiles([(16 + 9 * math.cos(k * 1.3), 26 - k * 4.0) for k in range(6)], 4.5) + p("M16 3V29", O, extra='stroke-dasharray="2 2"') + p("M3 6H6M3 14H6M3 22H6", O)
ICONS["fuzzy_offset"] = p("M4 24L11 12L18 22L28 8", B) + p("M4 20L11 9L18 17L28 5", O, extra='stroke-dasharray="2 2.5"') + dot(4, 20, O, 1.8) + dot(11, 9, O, 1.8) + dot(18, 17, O, 1.8) + dot(28, 5, O, 1.8)
ICONS["fuzzy_cover"] = p("M3 25L9 15H29L23 25Z", B, FB) + cube(P, FP, 0.3, 11, 10) + cube(P, FP, 0.3, 20, 8) + cube(P, FP, 0.3, 24, 13)
ICONS["mesh_regularize"] = p("M4 8L14 5L28 9L25 25L8 27Z", B) + p("M4 8L25 25M14 5L8 27M28 9L8 27", B, extra='stroke-opacity="0.6"') + arrow(14, 16, 28, 16, O) 
ICONS["surface_remesh"] = p("M4 6H28V26H4Z", G) + p("M4 16H28M16 6V26M10 6V26M22 6V26M4 11H28M4 21H28", G, extra='stroke-width="1.5"')

# ---- voxel -----------------------------------------------------------------------------------
ICONS["voxel"] = cube(P, FP, 0.55, 10, 22) + p("M16 4H27V13H16Z", P, FP) + dot(21.5, 8.5, O, 2)
ICONS["voxel_volume"] = cube(P, FP, 0.95) + p("M7 10.5L16 16L25 10.5M16 16V27M11.5 8L20.5 13.5M11.5 24.5L20.5 19.5", P, extra='stroke-width="1.2"')
ICONS["voxel_frame"] = cube(P, "none", 0.95) + cube(P, "none", 0.45) .replace("stroke-width", "stroke-width")
ICONS["voxelize"] = p("M4 22L16 28L28 22L16 16Z", B, FB) + cube(P, FP, 0.45, 16, 12) + arrow(16, 17, 16, 21, O, 3)

# ---- architecture / mechanical / hvac --------------------------------------------------------
ICONS["arch_stair"] = p("M4 27V22H10V17H16V12H22V7H28V27Z", B, FB)
ICONS["arch_window"] = p("M5 5H27V27H5Z", B, FB) + p("M16 5V27M5 16H27", B) + p("M5 27L27 5", W, extra='stroke-opacity="0.0"')
ICONS["arch_door"] = p("M7 4H25V28H7Z", B, FB) + p("M25 4L15 8V26L25 28", O) + dot(20, 17.5, O, 1.4)
ICONS["arch_hole"] = p("M3 5H29V27H3Z", B, FB) + p("M11 10H21V22H11Z", "#17202b", "#17202b") + p("M11 10H21V22H11Z", O, extra='stroke-dasharray="2.5 2"')
ICONS["hvac_ventilation"] = p("M3 11H22V21H3Z", G, FG) + p("M22 8L27 8V24L22 24", G) + arrow(7, 16, 17, 16, O)
ICONS["mech_round_hole"] = p("M3 8H29V24H3Z", W, FB) + c(16, 16, 5, O, "#17202b") + p("M11 16H21M16 11V21", O, extra='stroke-width="1" stroke-opacity="0.8"')
ICONS["mech_screw_surface"] = p("M9 4H23V9H9Z", W, FB) + p("M12 9V28H20V9", W, FB) + p("M12 13H20M12 17H20M12 21H20M12 25H20", O)
ICONS["mech_washer_round"] = c(16, 16, 11, W, FB) + c(16, 16, 4.5, O, "#17202b")
ICONS["mech_hex_nut"] = p("M16 4L26 10V22L16 28L6 22V10Z", W, FB) + c(16, 16, 4.5, O, "#17202b")
ICONS["object_explode"] = cube(B, FB, 0.5, 8, 8) + cube(B, FB, 0.5, 24, 9) + cube(B, FB, 0.5, 9, 24) + cube(B, FB, 0.5, 24, 24) + dot(16, 16, O, 2.2)
ICONS["object_place"] = cube(B, FB, 0.8, 14, 15) + dot(25, 25, O, 2.5) + p("M25 25L19 19", O)

# ---- rendering / camera ----------------------------------------------------------------------
ICONS["rendering_raytrace"] = c(7, 16, 3, O, O) + p("M10 16L22 8M10 16L22 24M10 16H25", B) + p("M24 4V28", W)
ICONS["rendering_global_illumination"] = c(16, 16, 11, B, "none") + p("M5 16H27M16 5V27M8 8L24 24M24 8L8 24", O, extra='stroke-width="1.5"') + dot(16, 16, O, 2.5)
ICONS["camera_perspective"] = p("M5 6H27L22 12H10Z", B, "none") + p("M5 6L9 26H23L27 6", B) + p("M10 12V26M22 12V26M10 12H22", B, extra='stroke-opacity="0.6"')
ICONS["camera_first_person"] = p("M3 16C8 8 24 8 29 16C24 24 8 24 3 16Z", B) + c(16, 16, 4.5, O, O)
ICONS["camera_orthographic"] = p("M6 8H20V22H6Z", B, "none") + p("M6 8L12 3H26V17L20 22M20 8L26 3", B)
ICONS["camera_rotating_operation"] = p("M4 16A12 6 0 1 0 28 16", B) + p("M28 16L28.5 11.5M28 16L24 14", B) + cube(O, "none", 0.4)

# ---- primitives / misc where Meshcraft's tile is generic or duplicated -----------------------
ICONS["pill"] = p("M4 12A5 5 0 0 1 9 7H23A5 5 0 0 1 23 17H9A5 5 0 0 1 4 12Z", P, FP) + p("M4 22H28", P, extra='stroke-opacity="0.0"') + p("M9 12H23", P, extra='stroke-opacity="0.45"') + p("M6 24A5 5 0 0 0 11 29H21A5 5 0 0 0 26 24V19", P, extra='stroke-opacity="0.0"')
ICONS["eraser"] = p("M5 20L16 7L27 14L18 26H9Z", O, FO) + p("M10 14L21 22", O, extra='stroke-opacity="0.7"') + p("M16 28H29", W)
ICONS["color"] = c(16, 16, 11, W, FB) + dot(11, 12, O, 2.4) + dot(17, 9, G, 2.4) + dot(22, 15, B, 2.4) + dot(16, 21, P, 2.4)
