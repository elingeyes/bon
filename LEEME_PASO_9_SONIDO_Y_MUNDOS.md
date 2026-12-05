# MasterBon - Paso 9: sonidos y mundos

## Como aplicarlo
Copia esta carpeta sobre tu proyecto (sobrescribe). No hace falta tocar ningun build.gradle ni el manifiesto.

## Sonidos (assets/sonidos/*.wav)
lanzar, impacto, cabezazo, tierra, muro, ko, boton, turno, victoria y viento (bucle).
- El viento suena de fondo, mas fuerte cuanto mas fuerte sopla.
- En la pantalla de seleccion hay un boton "Sonido: Si / No".
- Si falta algun .wav, ese sonido no suena y el juego sigue. Puedes reemplazar cualquiera por el tuyo (mismo nombre).

## Mundos (boton "Mundo: ..." en la seleccion; cada pulsacion cambia al siguiente)
| Mundo          | Dificultad | Viento (max) | Obstaculos                                  |
|----------------|-----------|--------------|---------------------------------------------|
| Pradera        | facil     | no           | ninguno                                     |
| Cañon ventoso  | medio     | 1.8          | pilar de roca en el centro                  |
| Volcan         | DIFICIL   | 2.8          | muro central + un escudo de roca por jugador |

- El viento se sortea de nuevo en cada turno. Lo ves arriba (flecha + numero) y tambien en las rayas que cruzan la pantalla.
- La linea punteada de apuntado NO incluye el viento: hay que compensarlo a ojo. Si lo prefieres facil, pon
  PREVIEW_SHOWS_WIND = true en GameConfig.
- Las rocas detienen los proyectiles (se clavan en ellas). En el Volcan casi hay que tirar en parabola alta.
- La CPU tambien juega con viento y rocas, pero estima el viento con hasta 25% de error (CPU_WIND_ERROR en GameScreen).

## Crear tu propio mundo
En core/.../world/WorldDef.java copia uno de los tres (PRADERA, CANON, VOLCAN), cambia colores, windMax y la lista de
obstaculos {x, altura_sobre_suelo, ancho, alto}, y agregalo al arreglo ALL.

## Archivos
NUEVOS
  assets/sonidos/*.wav
  core/.../Sfx.java                 sonidos (carga una vez, falla sin cerrar el juego)
  core/.../world/WorldDef.java      definicion de los mundos
REEMPLAZAN
  GameContext, MasterBonGame, ScreenFlow, GameConfig (PREVIEW_SHOWS_WIND)
  entities/Projectile.java          viento (aceleracion horizontal)
  fx/Background.java                colores por mundo, rocas, lava, brasas, rayas de viento
  screens/GameScreen.java           sonidos, viento, obstaculos, CPU con viento
  screens/CharacterSelectScreen.java  botones de mundo y sonido
  ui/ButtonInput.java               sonido de clic

## Arreglo del control por camara
- Antes solo lanzaba si la mano volvia MUY rapido (2,5 largos de brazo/s); con una camara a 10-15 fps casi nunca pasaba
  y el gesto se quedaba en "apuntando" sin lanzar. Ahora lanza si la velocidad pasa de 1,2 O si la mano recorrio ya el 55%
  del camino de vuelta en 0,3 s (no depende de los fps). Ajustes: RELEASE_SPEED y RELEASE_RETURN_FRACTION en ArmGestureTracker.
- Nuevo texto abajo a la izquierda (solo Android, control normal) que dice que pasa: sin permiso, no te veo,
  levanta la mano, mantenla quieta, apuntando, error. Si dice "error", mira Logcat con la etiqueta PoseGesture.
- Archivos: input/GestureStatus.java (nuevo), ArmGestureTracker, PoseGestureSource, AndroidLauncher, GameScreen.

## Musica (assets/musica/*.ogg, en bucle)
- menu.ogg (seleccion de personajes), pradera.ogg, canon.ogg y volcan.ogg (una por mundo; la del Volcan es la mas tensa).
- El boton de la seleccion ahora tiene 3 estados: "Sonido: Todo" -> "Sin musica" (solo efectos) -> "No" (silencio).
- Para otro mundo: pon su archivo en assets/musica/ y el nombre (sin .ogg) en el ultimo parametro de WorldDef.
- Volumen de la musica: MUSIC_VOLUME en Sfx.java (0.35). Puedes reemplazar cualquier .ogg por tu propia musica.
