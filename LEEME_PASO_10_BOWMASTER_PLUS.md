# MasterBon - Paso 10: menú principal, 5 personajes, animaciones, balance y mundos dinámicos

Todo en `core/` y `assets/` (no hace falta tocar `android/`, `lwjgl3/` ni ningún `build.gradle`).
Borra `characters/Characters.java` si aún lo tienes (ya estaba obsoleto; en este zip ya no está).

## 1. Menú principal (`screens/MenuScreen.java`)
- Primera pantalla del juego. Paneles: **Principal** (JUGAR, Modos y mundos, Configuración, Salir solo en escritorio),
  **Modos y mundos** (2 jugadores / vs CPU + selector de mundo con descripción, dificultad, viento, obstáculos y clima)
  y **Configuración** (sonido: todo / sin música / no; control arrastrar / inclinar si hay acelerómetro).
- Botones "pulidos" (`Button.drawFancyShape/Label`: sombra, borde, brillo, se hunden al pulsar), entrada deslizante
  escalonada, clic con `Sfx`, título con letras ondulantes (`UiText` + `font.fnt`), fondo = el mundo elegido, vivo,
  y dos personajes que se lanzan proyectiles de adorno con sus animaciones reales.
- JUGAR -> `CharacterSelectScreen`. En la selección, "Menú" (primera elección) vuelve aquí. En combate, "Menú" también.
- Fundido a negro entre pantallas (`MasterBonGame.switchTo`). Teclado: Enter = jugar, Esc / Atrás = volver.
- `GameContext.vsCpu` y `worldIndex` guardan lo elegido; la selección de personajes lo respeta.

## 2. Personajes (5) y carga
| Personaje | Vida | Peso | Daño base | Veloc. | Masa | Habilidad |
|---|---|---|---|---|---|---|
| Arquero | 100 | 1.0 | 20 | x1.0 | 1.0 | Precisión: cabezazo +0.3 al multiplicador |
| Gigante | 150 | 2.2 | 24 | x0.85 | 2.2 | Temblor: roca al suelo cerca del rival, 8 de daño en radio 2.2 |
| Ninja | 75 | 0.7 | 8 x3 | x1.15 | 0.5 | Ráfaga: cada acierto previo del tiro +15% al siguiente |
| Mago | 85 | 0.8 | 14 | x0.95 | 0.8 | Explosión: 8 de daño en área (radio 1.7), también rompe rocas |
| Alquimista | 95 | 1.0 | 11 | x0.9 | 0.9 | Veneno: 4 al inicio de sus 3 turnos siguientes (el frasco roto cerca también envenena) |

- `CharacterDef`: ahora tiene `weight`, `ability` (`AbilityDef`/`AbilityType`) y un arreglo de animaciones por `AnimState`.
- `ProjectileDef`: `mass` (viento / rocas / sacudida) y `trail` (color de la estela).
- `CharacterLoader` lee del JSON: `peso`, `habilidad`, `apuntar`, `derrota`, `victoria`, y por animación `fps`, `bucle`, `interpolar`;
  `proyectil.masa` y `proyectil.estela`. Valida todo y sigue sin tumbar el juego si un personaje falla. Ver `_PLANTILLA/personaje.json`.
- Assets nuevos: `mago/`, `alquimista/` y las tiras de animación de los 5 (`tools/generar_sprites.py`, ver más abajo).

## 3. Animación (`Fighter`, `AnimationDef`, `AnimState`)
- Estados: IDLE, AIM, THROW, HURT, KO, WIN, cada uno un `Animation<TextureRegion>` con su FPS.
  `interpolar: true` mezcla (cross-fade) cada fotograma con el siguiente.
- Un estado sin imagen cae al de reposo (KO -> HURT -> IDLE) y se complementa con efectos: inclinación según la fuerza al apuntar,
  golpe hacia delante al lanzar, saltito de victoria. Los pesados salen menos despedidos al ser golpeados / K.O.
- `GameScreen` avisa a cada Fighter si apunta (`setAiming`), y al ganador le pone `win()`.

## 4. Balance de daño (`entities/DamageCalculator.java`, constantes en `GameConfig`)
`daño = base x zona x distancia x potencia x combo`
- Zona: cabeza x1.75 (antes x2) + bono de habilidad, cuerpo x1, piernas x0.7.
- Distancia (recorrido del proyectil): x0.90 ... x1.00 a 11.5 m ... x1.15 (parábolas altas = más difíciles = más daño).
- Potencia (fuerza del tiro): x0.85 ... x1.15, escalada por la masa: la roca depende de la fuerza, el kunai pega casi siempre igual.
- Tope por impacto: 45% de la vida máxima del rival (mínimo 3 golpes para un K.O.). Tope por turno: 60% (el veneno no cuenta).
- Resultado (`tools/BalanceCheck.java`): entre 3 y 9 aciertos para matar según el duelo.

## 5. Mundos dinámicos (`WorldDef`, `WorldState`, `Background`, `Particles`)
- `WorldState` (nuevo) guarda lo que cambia: rocas con resistencia, viento del turno y clima.
- **Viento variable**: se sortea cada turno y además sopla con **ráfagas** durante el vuelo (fórmula cerrada en `WindMath`, así el
  proyectil, la CPU y la vista previa siguen coincidiendo exactamente). Los proyectiles ligeros se desvían más que los pesados.
- **Clima**: calma -> fenómeno -> calma, con intensidad suave: Pradera = lluvia con rayos, Cañón = tormenta de arena,
  Volcán = erupción (bombas de lava). Oscurece el cielo, esconde el sol y sube el viento hasta +35%.
- **Partículas ambientales** (`Particles`, ahora con rayas y opacidad): polen y hojas, polvo, brasas; todas reaccionan al viento.
  La hierba, los pinos y las nubes se mueven con el viento en vivo.
- **Rocas destructibles**: el pilar del Cañón (3.5), el muro (6) y los escudos (2.2) del Volcán se agrietan y se rompen
  (cada impacto resta la masa del proyectil; las explosiones también). Dejan escombros. Edita la 5.ª cifra del obstáculo en `WorldDef`.
- La Pradera ahora tiene brisa suave (antes no tenía viento).
- Sobre `TiltGestureSource`: no se modificó; el viento actúa sobre la física del proyectil sea cual sea la fuente de control.

## Herramientas
- `python tools/generar_sprites.py` (Pillow): dibuja Mago/Alquimista y sus proyectiles, y crea tiras de animación PROVISIONALES
  (de recortes) para quien no las tenga. No sobrescribe nada que ya exista. Reemplaza cualquier PNG por tu arte final.
- `javac -d /tmp/bc -sourcepath core/src/main/java tools/BalanceCheck.java && java -cp /tmp/bc BalanceCheck`: tabla de balance.

## Qué se probó y qué NO
- Probado: el módulo `core` compila completo (contra una copia mínima de la API de libGDX), las fórmulas de viento y de daño con un
  banco de pruebas, y los JSON / imágenes de los 5 personajes contra las reglas del cargador.
- NO probado: ejecución real con libGDX (render, sonido, toques). Falta ajustar jugando: tiempos del clima, resistencia de las
  rocas, daños, y el aspecto de las animaciones provisionales.
