# Generates the adaptive launcher icon from Cabin SemiBold glyph outlines.
# Usage: python3 make_logo.py /usr/share/fonts/opentype/cabin/Cabin-SemiBold.otf
# Writes ic_launcher_{foreground,monochrome,background}.xml (copy to app/src/main/res/drawable/)
# and SVG previews; render store_512.svg with inkscape for icon_512.png.
import sys
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.boundsPen import BoundsPen

font = TTFont(sys.argv[1])
gs = font.getGlyphSet(); cmap = font.getBestCmap(); upm = font['head'].unitsPerEm
hmtx = font['hmtx']

def word_bounds(word):
    x = 0; bp = BoundsPen(gs)
    for ch in word:
        g = cmap[ord(ch)]
        gs[g].draw(TransformPen(bp, (1,0,0,1,x,0)))
        x += hmtx[g][0]
    return bp.bounds  # xmin,ymin,xmax,ymax in font units

def word_path(word, cx, baseline, height_ref):
    """Place word with ink centred on cx, baseline at y, scaled so x-height... uses cap-ish ref."""
    s = height_ref / upm
    xmin, ymin, xmax, ymax = word_bounds(word)
    ox = cx - (xmin + xmax) / 2 * s
    sp = SVGPathPen(gs, ntos=lambda v: ('%.2f' % v).rstrip('0').rstrip('.'))
    x = 0
    for ch in word:
        g = cmap[ord(ch)]
        gs[g].draw(TransformPen(sp, (s, 0, 0, -s, ox + x * s, baseline)))
        x += hmtx[g][0]
    return sp.getCommands(), ((xmin)*s+ox, baseline-ymax*s, xmax*s+ox, baseline-ymin*s)

EM = 21.0                      # font size in dp (viewport units of 108)
top, tb = word_path("halb", 48.0, 55.5, EM)
bot, bb = word_path("drei", 60.0, 72.5, EM)
print("halb ink", [round(v,1) for v in tb], "drei ink", [round(v,1) for v in bb], file=sys.stderr)

ACCENT = "#FFB74D"; BG1 = "#1E2A38"; BG2 = "#0E141B"
dots = [(48.0 + i * 6.0, 33.0) for i in range(3)]
dot_r = 1.9
def circle_path(cx, cy, r):
    return f"M{cx-r:.2f},{cy:.2f}a{r},{r} 0 1,0 {2*r},0a{r},{r} 0 1,0 {-2*r},0z"
dots_path = "".join(circle_path(x, y, dot_r) for x, y in dots)

def vector(paths):
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
           '    android:width="108dp" android:height="108dp"',
           '    android:viewportWidth="108" android:viewportHeight="108">']
    for d, color, alpha in paths:
        a = f' android:fillAlpha="{alpha}"' if alpha != 1 else ''
        out.append(f'    <path android:fillColor="{color}"{a}\n        android:pathData="{d}" />')
    out.append('</vector>\n')
    return "\n".join(out)

fg = [(dots_path, ACCENT, 1), (top, "#FFFFFF", 1), (bot, "#FFFFFF", 0.55)]
open("ic_launcher_foreground.xml", "w").write(vector(fg))
# Monochrome: one tint; keep hierarchy through alpha (launchers tint fillColor, alpha survives)
mono = [(dots_path, "#FFFFFF", 1), (top, "#FFFFFF", 1), (bot, "#FFFFFF", 0.6)]
open("ic_launcher_monochrome.xml", "w").write(vector(mono))
open("ic_launcher_background.xml", "w").write(f'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr xmlns:aapt="http://schemas.android.com/aapt" name="android:fillColor">
            <gradient android:type="linear"
                android:startX="0" android:startY="0" android:endX="108" android:endY="108"
                android:startColor="{BG1}" android:endColor="{BG2}" />
        </aapt:attr>
    </path>
</vector>
''')

def svg(clip, size, extra=""):
    body = "".join(f'<path d="{d}" fill="{c}" fill-opacity="{a}"/>' for d, c, a in fg)
    clipdef = {"circle": '<clipPath id="m"><circle cx="54" cy="54" r="36"/></clipPath>',
               "squircle": '<clipPath id="m"><rect x="18" y="18" width="72" height="72" rx="20"/></clipPath>',
               "full": '<clipPath id="m"><rect x="0" y="0" width="108" height="108"/></clipPath>'}[clip]
    vb = "0 0 108 108" if clip == "full" else "18 18 72 72"
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{vb}" width="{size}" height="{size}">'
            f'<defs>{clipdef}<linearGradient id="g" x1="0" y1="0" x2="1" y2="1">'
            f'<stop offset="0" stop-color="{BG1}"/><stop offset="1" stop-color="{BG2}"/></linearGradient></defs>'
            f'<g clip-path="url(#m)"><rect width="108" height="108" fill="url(#g)"/>{body}{extra}</g></svg>')
open("preview_circle.svg", "w").write(svg("circle", 512))
open("preview_squircle.svg", "w").write(svg("squircle", 512))
open("store_512.svg", "w").write(svg("squircle", 512))
safe = '<circle cx="54" cy="54" r="33" fill="none" stroke="red" stroke-width="0.4"/>'
open("preview_safezone.svg", "w").write(svg("full", 512, safe))
