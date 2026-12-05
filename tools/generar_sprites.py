#!/usr/bin/env python3
"""
Genera los sprites de MasterBon (requiere Pillow:  pip install pillow).  Uso:  python tools/generar_sprites.py

 - Dibuja a los personajes nuevos (mago, alquimista) y sus proyectiles (bola de fuego, frasco).
 - Para TODOS los personajes crea las tiras de animación que falten (apuntar, lanzar, golpeado, derrota, victoria)
   a partir de su "quieto.png", moviendo la parte de arriba del cuerpo alrededor de la cadera (animación "de recortes").
   Nunca sobrescribe una imagen que ya exista y no sea generada (por eso tu arte propio se respeta): para regenerar
   una tira, bórrala primero.  Son imágenes PROVISIONALES: puedes reemplazar cualquiera por tu propio arte
   (misma carpeta, mismo nombre, el mismo tamaño de fotograma).
"""
import os
from PIL import Image, ImageDraw, ImageEnhance

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "assets", "personajes")
FW, FH = 256, 512          # tamaño de un fotograma
CUT, OVERLAP = 300, 26     # altura de la cadera (corte) y solape para disimular la unión
SS = 2                     # supermuestreo al dibujar (bordes suaves)
SKIN, OUTLINE = (247, 207, 170, 255), (34, 36, 44, 255)


def s(v):
    return int(round(v * SS))


def new_canvas(w=FW, h=FH):
    return Image.new("RGBA", (w * SS, h * SS), (0, 0, 0, 0))


def finish(img, w=FW, h=FH):
    return img.resize((w, h), Image.LANCZOS)


def rrect(d, box, r, fill, outline=OUTLINE, width=4):
    d.rounded_rectangle([s(box[0]), s(box[1]), s(box[2]), s(box[3])], radius=s(r), fill=fill, outline=outline, width=s(width))


def circle(d, c, r, fill, outline=OUTLINE, width=4):
    d.ellipse([s(c[0] - r), s(c[1] - r), s(c[0] + r), s(c[1] + r)], fill=fill, outline=outline, width=s(width) if outline else 0)


def poly(d, pts, fill, outline=OUTLINE, width=4):
    P = [(s(x), s(y)) for x, y in pts]
    d.polygon(P, fill=fill)
    if outline:
        d.line(P + [P[0]], fill=outline, width=s(width), joint="curve")


def thick(d, a, b, w, fill):
    d.line([(s(a[0]), s(a[1])), (s(b[0]), s(b[1]))], fill=fill, width=s(w))
    for p in (a, b):
        d.ellipse([s(p[0] - w / 2), s(p[1] - w / 2), s(p[0] + w / 2), s(p[1] + w / 2)], fill=fill)


def arms(d, sleeve):
    thick(d, (85, 200), (68, 272), 24, SKIN)      # brazo de atrás
    thick(d, (150, 192), (226, 164), 28, sleeve)  # brazo adelantado (manga)
    thick(d, (196, 172), (226, 164), 26, SKIN)
    circle(d, (228, 163), 17, SKIN, None)


# ----------------------------------------------------------------------------- personajes nuevos

def draw_mago():
    im = new_canvas()
    d = ImageDraw.Draw(im)
    robe, robe_dark, gold = (122, 78, 184, 255), (84, 52, 138, 255), (255, 210, 80, 255)
    poly(d, [(72, 296), (184, 296), (200, 492), (56, 492)], robe_dark)                     # túnica (falda)
    rrect(d, (58, 478, 198, 505), 8, (60, 36, 100, 255))                                  # dobladillo
    rrect(d, (65, 170, 190, 320), 22, robe)                                               # torso
    rrect(d, (65, 290, 190, 314), 4, gold)                                                # cinturón
    circle(d, (128, 302), 10, (255, 240, 170, 255), OUTLINE, 3)
    for sx, sy in ((100, 215), (150, 250), (118, 262)):                                   # estrellitas
        circle(d, (sx, sy), 6, gold, None)
    arms(d, robe)
    # bastón con orbe
    thick(d, (228, 70), (232, 330), 11, (120, 82, 50, 255))
    circle(d, (228, 58), 20, (255, 140, 50, 255), OUTLINE, 4)
    circle(d, (222, 51), 7, (255, 230, 160, 255), None)
    # cabeza, barba y sombrero
    circle(d, (130, 128), 50, SKIN)
    poly(d, [(92, 150), (168, 150), (150, 212), (130, 232), (110, 212)], (238, 238, 245, 255))
    circle(d, (150, 124), 6, OUTLINE, None)
    poly(d, [(62, 100), (200, 100), (160, 30), (146, 4)], (66, 48, 150, 255))             # cono
    rrect(d, (52, 90, 210, 112), 10, (50, 36, 120, 255))                                  # ala
    rrect(d, (84, 84, 178, 98), 3, gold, None)                                            # cinta
    return finish(im)


def draw_alquimista():
    im = new_canvas()
    d = ImageDraw.Draw(im)
    coat, apron = (236, 238, 244, 255), (70, 150, 96, 255)
    rrect(d, (78, 314, 112, 480), 6, (52, 66, 60, 255))                                   # piernas
    rrect(d, (144, 314, 178, 480), 6, (52, 66, 60, 255))
    rrect(d, (68, 476, 124, 508), 10, (96, 62, 38, 255))                                  # botas
    rrect(d, (136, 476, 192, 508), 10, (96, 62, 38, 255))
    rrect(d, (65, 170, 190, 320), 22, coat)                                               # bata
    rrect(d, (92, 200, 162, 318), 10, apron)                                              # delantal
    rrect(d, (65, 288, 190, 312), 4, (96, 62, 38, 255))                                   # cinturón
    for fx, col in ((84, (120, 220, 90, 255)), (172, (255, 110, 110, 255))):              # frasquitos en el cinturón
        circle(d, (fx, 304), 11, col, OUTLINE, 3)
    arms(d, coat)
    # frasco en la mano
    rrect(d, (214, 118, 236, 150), 4, (190, 225, 235, 255))
    circle(d, (225, 168), 20, (120, 230, 90, 235), OUTLINE, 4)
    circle(d, (219, 162), 6, (220, 255, 200, 255), None)
    rrect(d, (218, 108, 232, 122), 3, (140, 96, 60, 255))
    # cabeza con pelo y gafas
    circle(d, (130, 108), 58, SKIN)
    for tx in (80, 104, 130, 156, 180):
        poly(d, [(tx - 16, 78), (tx + 16, 78), (tx, 26 + (tx % 3) * 6)], (230, 120, 50, 255), OUTLINE, 3)
    rrect(d, (74, 70, 186, 92), 8, (60, 70, 86, 255))                                     # banda
    circle(d, (110, 81), 16, (140, 230, 240, 255), OUTLINE, 5)                            # gafas
    circle(d, (152, 81), 16, (140, 230, 240, 255), OUTLINE, 5)
    circle(d, (155, 118), 6, OUTLINE, None)
    d.arc([s(112), s(122), s(150), s(150)], 10, 170, fill=OUTLINE, width=s(4))            # sonrisa
    return finish(im)


def draw_fireball():
    W, H = 128, 64
    im = new_canvas(W, H)
    d = ImageDraw.Draw(im)
    poly(d, [(6, 32), (70, 14), (70, 50)], (255, 110, 30, 220), None)
    poly(d, [(26, 32), (74, 20), (74, 44)], (255, 170, 40, 235), None)
    circle(d, (86, 32), 27, (255, 120, 30, 255), (140, 40, 10, 255), 3)
    circle(d, (90, 32), 19, (255, 200, 60, 255), None)
    circle(d, (94, 31), 10, (255, 250, 200, 255), None)
    return finish(im, W, H)


def draw_flask():
    W, H = 64, 64
    im = new_canvas(W, H)
    d = ImageDraw.Draw(im)
    rrect(d, (36, 25, 58, 39), 3, (190, 225, 235, 255), OUTLINE, 3)
    circle(d, (26, 32), 21, (110, 225, 90, 235), OUTLINE, 3)
    circle(d, (19, 25), 6, (225, 255, 210, 255), None)
    rrect(d, (56, 27, 63, 37), 2, (140, 96, 60, 255), OUTLINE, 2)
    return finish(im, W, H)


# ----------------------------------------------------------------------------- animación "de recortes"

def pose(base, angle=0.0, dx=0, dy=0, shift_all=(0, 0), tint=None, grey=0.0, squash=1.0):
    """Mueve la parte de arriba (rotación alrededor de la cadera + desplazamiento) sobre la de abajo."""
    base = base.convert("RGBA")
    upper = base.copy()
    upper.paste((0, 0, 0, 0), (0, CUT, FW, FH))
    lower = base.copy()
    lower.paste((0, 0, 0, 0), (0, 0, FW, CUT - OVERLAP))
    upper = upper.rotate(angle, center=(FW / 2, CUT), resample=Image.BICUBIC)
    canvas = Image.new("RGBA", (FW, FH), (0, 0, 0, 0))
    canvas.alpha_composite(lower)
    shifted = Image.new("RGBA", (FW, FH), (0, 0, 0, 0))
    shifted.paste(upper, (dx, dy))
    canvas.alpha_composite(shifted)
    if squash != 1.0:                                   # aplastar / estirar apoyado en los pies
        h = int(FH * squash)
        scaled = canvas.resize((FW, h), Image.BICUBIC)
        canvas = Image.new("RGBA", (FW, FH), (0, 0, 0, 0))
        canvas.paste(scaled, (0, FH - h))
    if shift_all != (0, 0):
        moved = Image.new("RGBA", (FW, FH), (0, 0, 0, 0))
        moved.paste(canvas, shift_all)
        canvas = moved
    if grey > 0:
        a = canvas.getchannel("A")
        canvas = ImageEnhance.Color(canvas.convert("RGB")).enhance(1 - grey).convert("RGBA")
        canvas.putalpha(a)
    if tint:
        a = canvas.getchannel("A")
        r, g, b = canvas.convert("RGB").split()
        r = r.point(lambda v: min(255, int(v * tint[0])))
        g = g.point(lambda v: min(255, int(v * tint[1])))
        b = b.point(lambda v: min(255, int(v * tint[2])))
        canvas = Image.merge("RGBA", (r, g, b, a))
    return canvas


def strip(frames):
    out = Image.new("RGBA", (FW * len(frames), FH), (0, 0, 0, 0))
    for i, f in enumerate(frames):
        out.paste(f, (i * FW, 0))
    return out


def animations(base):
    """Todas las tiras derivadas de un fotograma de reposo."""
    return {
        # cargando: se echa hacia atrás y se agacha un poco, y se queda en el último fotograma
        "apuntar": strip([pose(base, 4, -2, 1), pose(base, 9, -5, 3), pose(base, 14, -8, 5)]),
        # disparo: latigazo hacia delante y recuperación
        "lanzar": strip([pose(base, -3, 4, 0), pose(base, -13, 14, 2), pose(base, -7, 8, 1), pose(base, -2, 2, 0)]),
        # golpeado: sacudida hacia atrás con destello rojo que se apaga
        "golpeado": strip([pose(base, 10, -7, 0, tint=(1.0, 0.55, 0.55)), pose(base, 6, -4, 0, tint=(1.0, 0.8, 0.8)),
                           pose(base, 2, -1, 0)]),
        # derrota: aturdido, cada vez más gris
        "derrota": strip([pose(base, 6, -2, 3, grey=0.2), pose(base, 11, -3, 8, grey=0.45),
                          pose(base, 15, -5, 14, grey=0.65), pose(base, 18, -6, 18, grey=0.75)]),
        # victoria: saltito con brazo arriba (la parte de arriba se inclina hacia delante al caer)
        "victoria": strip([pose(base, -2, 2, 0, squash=0.96), pose(base, 3, 0, -2, shift_all=(0, -26)),
                           pose(base, 5, 0, -4, shift_all=(0, -44)), pose(base, 1, 0, -2, shift_all=(0, -22))]),
    }


def idle_strip(base):
    """Reposo de 4 fotogramas (respiración suave) para los personajes dibujados aquí."""
    return strip([pose(base, 0, 0, 0), pose(base, 1.5, 0, -3), pose(base, 0, 0, -5), pose(base, -1.5, 0, -2)])



# ----------------------------------------------------------------------------- rediseño llamativo (Arquero, Gigante, Ninja)
# Se activa con:  python tools/generar_sprites.py --redibujar   (sobrescribe quieto + todas las tiras de estos 3 personajes)

def draw_arquero():
    """Arquero tipo Robin Hood: capucha verde con pluma roja, túnica, aljaba a la espalda y un arco en la mano."""
    im = new_canvas()
    d = ImageDraw.Draw(im)
    green, green_dark, brown = (58, 160, 84, 255), (36, 110, 60, 255), (122, 80, 44, 255)
    # aljaba con flechas (detrás del cuerpo)
    poly(d, [(40, 150), (70, 140), (96, 270), (66, 284)], (140, 92, 52, 255))
    for fx, col in ((52, (230, 60, 60, 255)), (64, (255, 210, 70, 255)), (76, (230, 60, 60, 255))):
        thick(d, (fx, 128), (fx + 14, 150), 8, col)
    # piernas (pantalón claro) y botas altas
    rrect(d, (78, 314, 112, 478), 6, (196, 160, 104, 255))
    rrect(d, (144, 314, 178, 478), 6, (196, 160, 104, 255))
    rrect(d, (70, 440, 120, 508), 10, brown)
    rrect(d, (136, 440, 188, 508), 10, brown)
    rrect(d, (66, 440, 124, 458), 5, (160, 110, 64, 255))
    rrect(d, (132, 440, 192, 458), 5, (160, 110, 64, 255))
    # túnica verde con cuello y cinturón dorado
    rrect(d, (65, 170, 190, 330), 22, green)
    poly(d, [(65, 300), (190, 300), (196, 345), (60, 345)], green_dark)                   # faldón
    rrect(d, (65, 290, 190, 314), 4, brown)
    rrect(d, (112, 286, 146, 318), 5, (255, 210, 70, 255))                                # hebilla
    poly(d, [(96, 172), (160, 172), (128, 214)], (240, 240, 232, 255))                    # cuello de camisa
    arms(d, green)
    # arco en la mano delantera
    d.arc([s(196), s(52), s(250), s(276)], 270, 90, fill=(120, 76, 40, 255), width=s(9))
    d.line([s(223), s(54), s(223), s(274)], fill=(240, 240, 230, 255), width=s(3))
    # cabeza + capucha + pluma
    circle(d, (130, 130), 50, SKIN)
    circle(d, (150, 124), 6, OUTLINE, None)
    d.arc([s(114), s(136), s(152), s(160)], 10, 170, fill=OUTLINE, width=s(4))
    poly(d, [(72, 132), (84, 70), (130, 44), (178, 70), (190, 124), (170, 96), (130, 84), (92, 96)], green_dark)
    poly(d, [(66, 142), (80, 84), (96, 94), (84, 150)], green)                            # capucha caída por detrás
    poly(d, [(150, 62), (214, 18), (200, 58), (176, 76)], (230, 60, 60, 255))             # pluma roja
    return finish(im)


def draw_gigante():
    """Gigante ogro: piel verde, casco vikingo con cuernos, colmillos, barba roja y chaleco de piel. Muy ancho."""
    im = new_canvas()
    d = ImageDraw.Draw(im)
    skin, skin_dark, fur = (126, 190, 92, 255), (92, 152, 66, 255), (150, 100, 56, 255)
    # piernas gruesas y botas
    rrect(d, (58, 318, 120, 480), 10, (112, 82, 56, 255))
    rrect(d, (136, 318, 198, 480), 10, (112, 82, 56, 255))
    rrect(d, (44, 468, 126, 508), 12, (70, 50, 40, 255))
    rrect(d, (130, 468, 212, 508), 12, (70, 50, 40, 255))
    # torso enorme + chaleco de piel + cinturón con pinchos
    rrect(d, (30, 172, 208, 334), 34, skin)
    rrect(d, (30, 180, 208, 334), 30, fur)
    poly(d, [(30, 180), (50, 232), (74, 188), (96, 244), (120, 192), (142, 246), (166, 190), (190, 238), (208, 180)], skin_dark)
    rrect(d, (30, 296, 208, 326), 6, (60, 44, 36, 255))
    for bx in range(48, 206, 34):
        poly(d, [(bx - 8, 298), (bx + 8, 298), (bx, 278)], (210, 210, 220, 255), OUTLINE, 3)
    # brazos gruesos (el delantero llega a la mano de lanzar)
    thick(d, (50, 206), (30, 292), 44, skin)
    thick(d, (160, 200), (228, 166), 46, skin)
    rrect(d, (150, 176, 196, 222), 14, fur)                                               # hombrera de piel
    circle(d, (232, 163), 26, skin, OUTLINE, 4)
    # cabeza: mandíbula grande con colmillos, barba y casco con cuernos
    circle(d, (126, 120), 52, skin)
    rrect(d, (80, 128, 176, 176), 18, skin_dark, None)
    poly(d, [(90, 168), (164, 168), (154, 214), (126, 234), (100, 214)], (214, 70, 40, 255))   # barba roja
    poly(d, [(100, 168), (112, 168), (106, 146)], (250, 250, 240, 255), OUTLINE, 2)          # colmillos
    poly(d, [(142, 168), (154, 168), (148, 146)], (250, 250, 240, 255), OUTLINE, 2)
    circle(d, (150, 124), 8, (255, 240, 120, 255), OUTLINE, 3)                           # ojo amarillo
    circle(d, (152, 124), 3, OUTLINE, None)
    d.line([s(130), s(108), s(170), s(116)], fill=OUTLINE, width=s(7))                      # ceja furiosa
    poly(d, [(72, 92), (180, 92), (172, 56), (126, 36), (80, 56)], (150, 154, 168, 255))   # casco
    rrect(d, (68, 84, 184, 102), 8, (110, 114, 128, 255))
    poly(d, [(78, 66), (40, 56), (24, 16), (56, 30), (80, 50)], (245, 240, 220, 255))     # cuerno izq
    poly(d, [(176, 66), (204, 58), (216, 22), (194, 32), (174, 50)], (245, 240, 220, 255))  # cuerno der
    return finish(im)


def draw_ninja():
    """Ninja: traje azul noche, bufanda roja larga ondeando, katana a la espalda y ojos brillantes."""
    im = new_canvas()
    d = ImageDraw.Draw(im)
    suit, suit_dark, red = (38, 42, 78, 255), (24, 26, 52, 255), (226, 40, 52, 255)
    # katana a la espalda (empuñadura asoma sobre el hombro)
    thick(d, (60, 330), (118, 130), 10, (30, 30, 36, 255))
    thick(d, (118, 130), (132, 92), 14, (150, 40, 50, 255))
    rrect(d, (104, 120, 142, 134), 3, (240, 200, 80, 255))
    # bufanda ondeante (dos colas)
    poly(d, [(60, 150), (8, 170), (0, 196), (66, 186)], red)
    poly(d, [(60, 170), (14, 214), (10, 240), (70, 200)], (170, 24, 38, 255))
    # piernas, calzado con vendas
    rrect(d, (78, 314, 112, 482), 6, suit_dark)
    rrect(d, (144, 314, 178, 482), 6, suit_dark)
    rrect(d, (70, 478, 124, 508), 9, (20, 20, 28, 255))
    rrect(d, (136, 478, 190, 508), 9, (20, 20, 28, 255))
    for ly in (400, 416, 432):
        rrect(d, (76, ly, 114, ly + 8), 3, (210, 210, 225, 255), None)
        rrect(d, (142, ly, 180, ly + 8), 3, (210, 210, 225, 255), None)
    # torso con cruz de correas y fajín rojo
    rrect(d, (65, 170, 190, 320), 22, suit)
    thick(d, (80, 182), (176, 300), 11, (150, 154, 170, 255))
    thick(d, (176, 182), (80, 300), 11, suit_dark)
    rrect(d, (65, 290, 190, 316), 4, red)
    arms(d, suit)
    thick(d, (196, 172), (226, 164), 28, (80, 84, 100, 255))                              # guante
    circle(d, (228, 163), 17, (80, 84, 100, 255), None)
    # cabeza: capucha + antifaz con ojos brillantes + diadema metálica
    circle(d, (130, 124), 52, suit_dark)
    rrect(d, (90, 100, 172, 140), 14, SKIN, None)                                         # franja de los ojos
    poly(d, [(98, 108), (130, 116), (130, 132), (100, 130)], (255, 255, 255, 255), OUTLINE, 3)
    poly(d, [(162, 108), (136, 116), (136, 132), (164, 130)], (255, 255, 255, 255), OUTLINE, 3)
    circle(d, (122, 122), 5, red, None)
    circle(d, (148, 122), 5, red, None)
    rrect(d, (78, 78, 182, 100), 8, red)                                                  # cinta
    rrect(d, (110, 76, 150, 102), 5, (200, 204, 216, 255))                                # placa metálica
    poly(d, [(122, 82), (138, 82), (130, 98)], (60, 64, 80, 255), None)
    poly(d, [(76, 88), (46, 106), (50, 128), (80, 108)], red)                             # nudo de la cinta
    return finish(im)


def draw_arrow():
    W, H = 128, 32
    im = new_canvas(W, H)
    d = ImageDraw.Draw(im)
    d.line([s(18), s(16), s(100), s(16)], fill=(150, 96, 50, 255), width=s(5))
    poly(d, [(98, 6), (126, 16), (98, 26)], (235, 238, 245, 255), OUTLINE, 2)             # punta metálica
    poly(d, [(2, 4), (26, 4), (34, 16), (26, 28), (2, 28), (10, 16)], (232, 50, 56, 255), OUTLINE, 2)  # plumas
    poly(d, [(14, 6), (30, 6), (36, 16), (30, 26), (14, 26), (20, 16)], (255, 210, 70, 255), None)
    return finish(im, W, H)


def draw_boulder():
    W, H = 96, 96
    im = new_canvas(W, H)
    d = ImageDraw.Draw(im)
    circle(d, (48, 48), 42, (128, 124, 130, 255), OUTLINE, 4)
    circle(d, (38, 38), 18, (160, 156, 162, 255), None)
    for pts in (((30, 56), (46, 50), (54, 66), (70, 70)), ((52, 22), (58, 38), (50, 46)), ((24, 40), (34, 48), (30, 62))):
        P = [(s(x), s(y)) for x, y in pts]
        d.line(P, fill=(255, 140, 40, 255), width=s(5), joint="curve")                    # grietas de lava
        d.line(P, fill=(255, 230, 120, 255), width=s(2), joint="curve")
    return finish(im, W, H)


def draw_kunai():
    W, H = 64, 24
    im = new_canvas(W, H)
    d = ImageDraw.Draw(im)
    circle(d, (8, 12), 7, (0, 0, 0, 0), (226, 40, 52, 255), 3)                            # anilla roja
    d.line([s(14), s(12), s(24), s(12)], fill=(226, 40, 52, 255), width=s(5))             # cordón
    poly(d, [(24, 7), (46, 7), (62, 12), (46, 17), (24, 17)], (205, 215, 235, 255), OUTLINE, 2)
    poly(d, [(26, 10), (50, 10), (58, 12), (50, 12), (26, 12)], (255, 255, 255, 255), None)
    return finish(im, W, H)


REDESIGN = {"arquero": (draw_arquero, draw_arrow), "gigante": (draw_gigante, draw_boulder), "ninja": (draw_ninja, draw_kunai)}


def redibujar():
    """Dibuja de nuevo a Arquero, Gigante y Ninja (y sus proyectiles) y regenera TODAS sus tiras de animación."""
    for name, (body, proj) in REDESIGN.items():
        folder = os.path.join(ROOT, name)
        base = body()
        save(idle_strip(base), os.path.join(folder, "quieto.png"), overwrite=True)
        save(proj(), os.path.join(folder, "proyectil.png"), overwrite=True)
        for state, img in animations(base).items():
            save(img, os.path.join(folder, state + ".png"), overwrite=True)


# ----------------------------------------------------------------------------- orquestación

def save(img, path, overwrite=False):
    if os.path.exists(path) and not overwrite:
        return False
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    print("  +", os.path.relpath(path, ROOT))
    return True


def first_frame(path):
    im = Image.open(path).convert("RGBA")
    return im.crop((0, 0, FW, FH)) if im.width >= FW else im


def main():
    import sys
    if "--redibujar" in sys.argv:
        redibujar()
        return
    # Personajes nuevos (se dibujan solo si no existen).
    new = {"mago": (draw_mago, draw_fireball), "alquimista": (draw_alquimista, draw_flask)}
    for name, (body, proj) in new.items():
        base_path = os.path.join(ROOT, name, "quieto.png")
        if not os.path.exists(base_path):
            base = body()
            save(idle_strip(base), base_path)
        save(proj(), os.path.join(ROOT, name, "proyectil.png"))

    # Animaciones que falten, para todos los personajes de la carpeta.
    for name in sorted(os.listdir(ROOT)):
        folder = os.path.join(ROOT, name)
        idle = os.path.join(folder, "quieto.png")
        if name.startswith("_") or not os.path.isfile(idle):
            continue
        base = first_frame(idle)
        for state, img in animations(base).items():
            save(img, os.path.join(folder, state + ".png"))


if __name__ == "__main__":
    main()
