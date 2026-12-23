from pathlib import Path

from PIL import Image, ImageDraw

root = Path(__file__).resolve().parent.parent
res = root / "app/src/main/res"


def mark(size, color, scale):
    s = size * 4
    layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    unit = s * scale
    c = s / 2
    horizon = c - unit * .055
    r = unit * .32
    draw.pieslice((c - r, horizon - r, c + r, horizon + r), 180, 360, fill=color)
    h = unit * .085
    for i, width in enumerate((.94, .62, .3)):
        y = horizon + unit * .06 + i * unit * .145
        w = unit * width / 2
        draw.rounded_rectangle((c - w, y, c + w, y + h), h / 2, fill=color)
    return layer.resize((size, size), Image.LANCZOS)


def tile(size, radius, scale=.66):
    s = size * 4
    shape = Image.new("L", (s, s), 0)
    ImageDraw.Draw(shape).rounded_rectangle((0, 0, s - 1, s - 1), s * radius, fill=255)
    base = Image.new("RGBA", (size, size), (212, 18, 28, 255))
    base.putalpha(shape.resize((size, size), Image.LANCZOS))
    base.alpha_composite(mark(size, (255, 255, 255, 255), scale))
    return base


densities = {"ldpi": 36, "mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
for name, size in densities.items():
    folder = res / f"mipmap-{name}"
    tile(size, .22).save(folder / "sahur.png")
    tile(size, .5, .58).save(folder / "sahur_round.png")
    if name != "ldpi":
        full = size * 9 // 4
        mark(full, (255, 255, 255, 255), .46).save(folder / "sahur_foreground.png")
        mark(full, (255, 255, 255, 255), .46).save(folder / "sahur_monochrome.png")

tile(512, 0).save(res / "playstore-icon.png")
tile(512, 0).save(res / "ic_launcher-web.png")
big = tile(1024, .22)
for path in ("desktopApp/icons/sahur.png", "desktopApp/src/jvmMain/resources/sahur.png"):
    tile(256, .22).save(root / path)
big.save(root / "desktopApp/icons/sahur.icns")
tile(256, .22).save(root / "desktopApp/icons/sahur.ico", sizes=[(n, n) for n in (16, 32, 48, 64, 128, 256)])
tile(1024, 0).convert("RGB").save(root / "iosApp/Sources/Assets.xcassets/AppIcon.appiconset/AppIcon.png")
for size in (192, 512):
    tile(size, 0).save(root / f"sharedUi/src/wasmJsMain/resources/icon-{size}.png")
