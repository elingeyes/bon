# Paso 13 — Rediseño oscuro (arte + UI + efectos)

Todo está aplicado en el proyecto. **No pude compilar aquí** (sin acceso a las librerías de libGDX): si Gradle da un error, mándalo y se corrige.

## Qué cambió
- **Paletas** de Pradera, Cañón y Volcán (`WorldDef.java`, helper `h(0xRRGGBB)`) y colores de la interfaz (`Palette.java`; nuevos `BLOOD` y `CRIT`).
- **Gradación de personajes** (`GameScreen`, constructor): frío en pradera, cálido en cañón y volcán. Si el duelo es espejo, el J2 se tiñe de rojo.
- **Viñeta** (`vineta.png`) sobre el mundo; se refuerza y late cuando alguien tiene < 30 % de vida. Destello blanco de 1 frame en el cabezazo.
- **Botones de piedra** (`StoneSkin` + `Button.drawStone`): NinePatch, hover/pulsado suavizado, halo rúnico y destello al soltar. JUGAR y Revancha en piedra roja. Se usan en menú, selección de personajes y combate.
- **Logo como imagen** (`titulo.png`): entra con `swingOut`, flota y brilla cada 5 s. Si falta el PNG, vuelve al título de letras.
- **Parallax + niebla** (`fx/Parallax.java`): montañas, colinas y riscos o pinos de fondo generados con Pixmap, tintados por perspectiva atmosférica; 3 capas de niebla que derivan con el viento. `Background` se partió en `drawSky()` y `drawLand()` (el menú sigue usando `draw()`).
- **Partículas** (`Particles`): chispas, esquirlas que giran, onda expansiva (pool de 8) y la receta de impacto `impact(...)`. Destellos aditivos y brillo bajo cada proyectil (`glow.png`); resplandor de lava a ras de suelo.
- **Sacudida por trauma** (cuadrática, con inclinación y empujón de zoom) en lugar de `shake()`. Valores: golpe 0.25, cabezazo 0.55, explosión 0.45, derrumbe 0.35, K.O. 0.9.
- **Números de daño** (`FloatingTexts`): pop, temblor, contorno de 8 copias, tamaño según daño, críticos dorados ×1.3, fallos grises sin pop.
- **HUD**: barras en píldora con retrato circular, color por tramo, estela clara, marco dorado y halo rojo pulsante con poca vida. **Manga de viento** en lugar de la flecha.

## Regenerar el arte
```
pip install pillow numpy
python tools/generar_arte.py --font TuFuente.ttf   # --font es opcional (por defecto DejaVu Serif Bold)
```
Los retratos se recortan de `quieto.png` de cada personaje. Para un personaje nuevo, añade su recorte en `CABEZAS` (si no, se usa la parte alta del sprite).

## Pendiente (no incluido)
- Shader de post-proceso (FrameBuffer): la viñeta y la gradación ya se logran sin él.
- Redibujar los sprites de personajes en un estilo más oscuro (sin caras sonrientes).
- Diagonal del destello del logo recortada a la silueta: ahora es un destello aditivo de toda la imagen.
