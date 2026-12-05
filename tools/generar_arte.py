#!/usr/bin/env python3
"""
Genera con Pillow los assets del rediseño oscuro en assets/ui/ (y los retratos de cada personaje).

Uso (desde la raíz del proyecto):
    pip install pillow numpy
    python tools/generar_arte.py                    # todo
    python tools/generar_arte.py --font Fuente.ttf  # fuente para el título

Salida (assets/ui/):
    vineta.png  glow.png  niebla.png  btn_piedra.png  btn_piedra_pulsado.png  btn_sangre.png
    btn_runa.png  panel_piedra.png  barra_marco.png  titulo.png  retrato_<id>.png
"""
import argparse
import json
import os
import random

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "assets", "ui")
PERSONAJES = os.path.join(ROOT, "assets", "personajes")

NEGRO = (14, 11, 10)
PIZARRA = (58, 64, 74)
SANGRE = (112, 38, 42)
ORO = (176, 138, 62)
CENIZA = (138, 131, 120)

BORDE = 26  # px de esquina que usa el NinePatch en Java (new NinePatch(region, 26, 26, 26, 26))


def save(img, name):
    os.makedirs(OUT, exist_ok=True)
    path = os.path.join(OUT, name)
    img.save(path)
    print("  ", os.path.relpath(path, ROOT), img.size)


def grano(size, amount, seed):
    """Ruido de grano en escala de grises centrado en 0 (para sumar a la textura)."""
    rng = np.random.default_rng(seed)
    n = rng.normal(0, amount, (size[1], size[0]))
    return n


def piedra(size, base, seed, grain=7.0, hundido=False):
    """Bloque de piedra tallada: degradado, grano, bisel, borde oxidado, filete dorado y remaches."""
    w, h = size
    yy = np.linspace(0, 1, h)[:, None]
    shade = 1.12 - 0.34 * yy                         # más claro arriba
    if hundido:
        shade = 0.82 - 0.20 * yy
    arr = np.zeros((h, w, 3), dtype=np.float32)
    for c in range(3):
        arr[:, :, c] = base[c] * shade
    n = grano(size, grain, seed)
    # grano grueso + fino
    coarse = np.array(Image.fromarray(((grano((w // 6 + 1, h // 6 + 1), 1, seed + 1) * 40 + 128)
                                       .clip(0, 255)).astype(np.uint8)).resize((w, h), Image.BICUBIC),
                      dtype=np.float32) - 128
    arr += (n + coarse * 0.18)[:, :, None]
    img = Image.fromarray(arr.clip(0, 255).astype(np.uint8), "RGB").convert("RGBA")

    # máscara con esquinas cortadas (piedra desgastada)
    mask = Image.new("L", size, 0)
    md = ImageDraw.Draw(mask)
    cut = 9
    md.polygon([(cut, 0), (w - cut, 0), (w, cut), (w, h - cut), (w - cut, h), (cut, h), (0, h - cut), (0, cut)], fill=255)
    img.putalpha(mask)

    d = ImageDraw.Draw(img)
    # bisel: luz arriba/izquierda, sombra abajo/derecha
    for i in range(3):
        a = 90 - i * 25
        d.line([(cut + i, 2 + i), (w - cut - i, 2 + i)], fill=(255, 245, 225, a), width=1)
        d.line([(2 + i, cut + i), (2 + i, h - cut - i)], fill=(255, 245, 225, a // 2), width=1)
        d.line([(cut + i, h - 3 - i), (w - cut - i, h - 3 - i)], fill=(0, 0, 0, a + 40), width=1)
        d.line([(w - 3 - i, cut + i), (w - 3 - i, h - cut - i)], fill=(0, 0, 0, a + 20), width=1)
    # filete dorado interior
    m = 12
    d.rounded_rectangle([m, m, w - m - 1, h - m - 1], radius=4, outline=ORO + (210,), width=2)
    d.rounded_rectangle([m + 2, m + 2, w - m - 3, h - m - 3], radius=3, outline=(0, 0, 0, 90), width=1)
    # remaches en las esquinas
    for cx, cy in [(m + 7, m + 7), (w - m - 8, m + 7), (m + 7, h - m - 8), (w - m - 8, h - m - 8)]:
        d.ellipse([cx - 4, cy - 4, cx + 4, cy + 4], fill=(30, 26, 22, 255))
        d.ellipse([cx - 3, cy - 3, cx + 3, cy + 3], fill=ORO + (255,))
        d.ellipse([cx - 2, cy - 3, cx, cy - 1], fill=(255, 240, 190, 220))
    # borde exterior oscuro y óxido en los bordes
    edge = ImageChops.subtract(mask, mask.filter(ImageFilter.MinFilter(5)))
    dark = Image.new("RGBA", size, NEGRO + (255,))
    img = Image.composite(dark, img, edge)
    rng = random.Random(seed)
    ox = Image.new("RGBA", size, (0, 0, 0, 0))
    od = ImageDraw.Draw(ox)
    for _ in range(26):
        x = rng.randint(cut, w - cut)
        y = rng.choice([rng.randint(3, 8), rng.randint(h - 9, h - 4)])
        r = rng.randint(3, 9)
        od.ellipse([x - r, y - r // 2, x + r, y + r // 2], fill=(120, 70, 30, rng.randint(40, 90)))
    ox = ox.filter(ImageFilter.GaussianBlur(2))
    img = Image.alpha_composite(img, ImageChops.multiply(ox, Image.merge("RGBA", (mask, mask, mask, mask))))
    img.putalpha(mask)
    return img


def vineta():
    w, h = 512, 288
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    dx = (xx / w - 0.5) * 2 * (w / h) * 0.78      # óvalo ajustado al formato 16:9
    dy = (yy / h - 0.5) * 2
    d = np.sqrt(dx * dx + dy * dy)
    t = np.clip((d - 0.55) / (1.25 - 0.55), 0, 1)
    a = (t * t * (3 - 2 * t)) * 235
    img = np.zeros((h, w, 4), dtype=np.uint8)
    img[:, :, 0], img[:, :, 1], img[:, :, 2] = 6, 4, 4
    img[:, :, 3] = a.astype(np.uint8)
    save(Image.fromarray(img, "RGBA"), "vineta.png")


def glow():
    s = 128
    yy, xx = np.mgrid[0:s, 0:s].astype(np.float32)
    d = np.sqrt((xx - s / 2) ** 2 + (yy - s / 2) ** 2) / (s / 2)
    a = np.clip(1 - d, 0, 1) ** 2.2
    img = np.zeros((s, s, 4), dtype=np.uint8)
    img[:, :, 0], img[:, :, 1], img[:, :, 2] = 255, 255, 255
    img[:, :, 3] = (a * 255).astype(np.uint8)
    save(Image.fromarray(img, "RGBA"), "glow.png")


def niebla():
    """Niebla tileable 1024x256: suma de ruido periódico (se repite sin costura en horizontal)."""
    w, h = 1024, 256
    rng = np.random.default_rng(7)
    acc = np.zeros((h, w), dtype=np.float32)
    for octave, (nx, ny, amp) in enumerate([(4, 3, 1.0), (8, 5, 0.6), (16, 9, 0.35)]):
        small = rng.random((ny, nx)).astype(np.float32)
        small = np.concatenate([small, small[:, :1]], axis=1)       # cierra el bucle horizontal
        im = Image.fromarray((small * 255).astype(np.uint8)).resize((w + w // nx, h), Image.BICUBIC)
        a = np.array(im, dtype=np.float32)[:, :w] / 255.0
        acc += a * amp
    acc /= acc.max()
    # se desvanece arriba y abajo: es una banda de bruma
    yy = np.linspace(0, 1, h)[:, None]
    band = np.sin(np.pi * yy) ** 1.4
    a = np.clip((acc - 0.35) * 1.8, 0, 1) * band
    img = np.zeros((h, w, 4), dtype=np.uint8)
    img[:, :, 0], img[:, :, 1], img[:, :, 2] = 208, 202, 190
    img[:, :, 3] = (a * 210).astype(np.uint8)
    save(Image.fromarray(img, "RGBA"), "niebla.png")


def botones():
    size = (256, 128)
    save(piedra(size, PIZARRA, 1), "btn_piedra.png")
    save(piedra(size, (40, 44, 52), 2, hundido=True), "btn_piedra_pulsado.png")
    save(piedra(size, SANGRE, 3, grain=6.0), "btn_sangre.png")
    # halo rúnico aditivo: borde brillante con padding de 28 px en cada lado a escala 256
    pad = 28
    runa = Image.new("RGBA", (size[0] + 2 * pad, size[1] + 2 * pad), (0, 0, 0, 0))
    d = ImageDraw.Draw(runa)
    d.rounded_rectangle([pad - 2, pad - 2, size[0] + pad + 1, size[1] + pad + 1], radius=12,
                        outline=(255, 190, 90, 255), width=5)
    glowl = runa.filter(ImageFilter.GaussianBlur(9))
    runa = Image.alpha_composite(glowl, runa.filter(ImageFilter.GaussianBlur(1.5)))
    save(runa, "btn_runa.png")
    save(piedra((256, 256), (50, 55, 64), 4, grain=6.0), "panel_piedra.png")
    # marco de barra de vida (hueco transparente en el centro; NinePatch con borde 12)
    w, h = 192, 40
    m = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(m)
    d.rounded_rectangle([0, 0, w - 1, h - 1], radius=10, outline=NEGRO + (255,), width=4)
    d.rounded_rectangle([3, 3, w - 4, h - 4], radius=8, outline=ORO + (255,), width=3)
    d.rounded_rectangle([6, 6, w - 7, h - 7], radius=6, outline=(0, 0, 0, 160), width=2)
    d.line([(14, 4), (w - 14, 4)], fill=(255, 235, 170, 120), width=1)
    save(m, "barra_marco.png")


def buscar_fuente(arg):
    candidatos = [arg] if arg else []
    candidatos += [
        "/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf",
        "C:/Windows/Fonts/georgiab.ttf",
        "/Library/Fonts/Georgia Bold.ttf",
        "/System/Library/Fonts/Supplemental/Georgia Bold.ttf",
    ]
    for c in candidatos:
        if c and os.path.exists(c):
            return c
    return None


def titulo(fuente, texto="MasterBon"):
    w, h = 1024, 256
    path = buscar_fuente(fuente)
    size = 190
    font = ImageFont.truetype(path, size) if path else ImageFont.load_default()
    # ajusta el tamaño al ancho útil
    while path and font.getbbox(texto)[2] - font.getbbox(texto)[0] > w - 120 and size > 60:
        size -= 6
        font = ImageFont.truetype(path, size)
    bb = font.getbbox(texto)
    tw, th = bb[2] - bb[0], bb[3] - bb[1]
    pos = ((w - tw) // 2 - bb[0], (h - th) // 2 - bb[1] - 6)

    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).text(pos, texto, font=font, fill=255)

    # sombra profunda
    sombra = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    sombra.putalpha(ImageChops.offset(mask, 6, 10).filter(ImageFilter.GaussianBlur(5)).point(lambda v: int(v * 0.85)))
    # contorno de 6 px
    contorno = mask.filter(ImageFilter.MaxFilter(13))
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    out = Image.alpha_composite(out, sombra)
    borde = Image.new("RGBA", (w, h), NEGRO + (255,))
    borde.putalpha(contorno)
    out = Image.alpha_composite(out, borde)

    # degradado de oro metálico con "reflejo de horizonte"
    ys = np.arange(h, dtype=np.float32)
    top, bot = pos[1] + bb[1], pos[1] + bb[3]
    t = np.clip((ys - top) / max(1, bot - top), 0, 1)
    cols = np.zeros((h, 3), dtype=np.float32)
    stops = [(0.0, (250, 226, 150)), (0.46, (214, 168, 76)), (0.5, (70, 48, 22)),
             (0.58, (190, 140, 58)), (1.0, (120, 82, 34))]
    for i in range(h):
        for (t0, c0), (t1, c1) in zip(stops, stops[1:]):
            if t0 <= t[i] <= t1:
                k = (t[i] - t0) / (t1 - t0)
                cols[i] = [c0[j] * (1 - k) + c1[j] * k for j in range(3)]
                break
    grad = np.repeat(cols[:, None, :], w, axis=1)
    grad += grano((w, h), 5, 11)[:, :, None]
    oro = Image.fromarray(grad.clip(0, 255).astype(np.uint8), "RGB").convert("RGBA")
    oro.putalpha(mask)
    out = Image.alpha_composite(out, oro)
    # bisel: filo claro arriba-izquierda
    luz = ImageChops.subtract(mask, ImageChops.offset(mask, 2, 3))
    hi = Image.new("RGBA", (w, h), (255, 244, 205, 255))
    hi.putalpha(luz.point(lambda v: int(v * 0.8)))
    out = Image.alpha_composite(out, hi)
    save(out, "titulo.png")


# recortes (x0, y0, x1, y1) de la cabeza en el primer fotograma de "quieto" (256 x 512)
CABEZAS = {
    "arquero": (45, 25, 215, 195),
    "gigante": (30, 10, 230, 210),
    "ninja": (30, 25, 230, 225),
    "mago": (55, 25, 245, 215),
    "alquimista": (50, 10, 242, 202),
}


def retratos():
    s = 160
    for cid in sorted(os.listdir(PERSONAJES)):
        quieto = os.path.join(PERSONAJES, cid, "quieto.png")
        if cid.startswith("_") or not os.path.exists(quieto):
            continue
        cfg_path = os.path.join(PERSONAJES, cid, "personaje.json")
        frames = 4
        if os.path.exists(cfg_path):
            with open(cfg_path, encoding="utf-8") as f:
                frames = json.load(f).get("quieto", {}).get("fotogramas", 4)
        sheet = Image.open(quieto).convert("RGBA")
        fw = sheet.width // frames
        frame = sheet.crop((0, 0, fw, sheet.height))
        box = CABEZAS.get(cid)
        if box is None:                                   # personaje nuevo: la parte alta, cuadrada
            bb = frame.getbbox() or (0, 0, fw, sheet.height)
            side = min(bb[2] - bb[0], (bb[3] - bb[1]) // 2)
            cx = (bb[0] + bb[2]) // 2
            box = (cx - side // 2, bb[1], cx + side // 2, bb[1] + side)
        face = frame.crop(box).resize((s - 20, s - 20), Image.LANCZOS)
        # sombreado dos tonos: oscurece y enfría
        arr = np.array(face, dtype=np.float32)
        arr[:, :, :3] *= np.array([0.82, 0.86, 0.95])
        face = Image.fromarray(arr.clip(0, 255).astype(np.uint8), "RGBA")

        img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        d.ellipse([2, 2, s - 3, s - 3], fill=(24, 22, 26, 255))
        fondo = Image.new("RGBA", (s, s), (0, 0, 0, 0))
        fondo.alpha_composite(face, (10, 10))
        circ = Image.new("L", (s, s), 0)
        ImageDraw.Draw(circ).ellipse([8, 8, s - 9, s - 9], fill=255)
        fondo.putalpha(ImageChops.multiply(fondo.getchannel("A"), circ))
        img = Image.alpha_composite(img, fondo)
        d = ImageDraw.Draw(img)
        d.ellipse([2, 2, s - 3, s - 3], outline=NEGRO + (255,), width=4)
        d.ellipse([5, 5, s - 6, s - 6], outline=ORO + (255,), width=5)
        d.ellipse([10, 10, s - 11, s - 11], outline=(0, 0, 0, 150), width=2)
        save(img, "retrato_%s.png" % cid)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--font", help="fuente .ttf para el título (p. ej. PirataOne-Regular.ttf)")
    args = ap.parse_args()
    print("Generando arte en", os.path.relpath(OUT, ROOT))
    vineta()
    glow()
    niebla()
    botones()
    titulo(args.font)
    retratos()
    print("Listo.")


if __name__ == "__main__":
    main()
