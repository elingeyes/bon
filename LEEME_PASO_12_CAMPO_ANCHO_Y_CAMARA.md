# MasterBon - Paso 12: campo ancho y cámara que sigue el tiro (estilo Bowmasters)

## Cómo se juega ahora
- El campo de duelo mide **30 m** (la pantalla muestra 16 m). Los combatientes están a **24 m**: desde tu lado **no ves al rival**.
- Al apuntar, la cámara te muestra a ti en un lado y el campo hacia donde apuntas. Tú calculas ángulo y fuerza.
- Al lanzar, la cámara **sigue al proyectil** por el campo (si el tiro sube mucho, la cámara sube con él). Ves si das o fallas.
- Tras el impacto la cámara se queda ahí ~1.4 s y luego **viaja hasta el otro jugador**. Mientras viaja no se puede lanzar.
  Lo mismo para el otro personaje (y para la CPU).
- Como el rival no se ve, arriba hay **barras de vida fijas** (J1 a la izquierda, J2/CPU a la derecha, con número) y, al apuntar,
  una **flecha dorada con "Rival a 24 m"** en el borde de la pantalla hacia donde está.
- En el K.O. la cámara sigue yendo al cuerpo que sale volando (como antes).

## Cambios técnicos
| Archivo | Cambio |
|---|---|
| GameConfig | LEVEL_WIDTH = 30, FIGHTER_MARGIN = 3, MAX_LAUNCH_SPEED 14 -> 24 (para alcanzar 24 m), RANGE_REFERENCE 11.5 -> 27 y RANGE_PER_METER 0.035 -> 0.012 (el bono por distancia sigue igual de suave) |
| GameScreen | cámara con 4 modos (apuntar / seguir proyectil / quedarse en el impacto / viajar), barras de vida y flecha del rival, límite del campo = 30 m, la CPU simula hasta 6 s de vuelo, pausa de turno 1.4 s, vista previa hasta 3.5 s |
| Background | acepta un ancho de nivel; nubes, hierba, pinos y colinas se reparten por todo el campo; lluvia, polen, polvo, brasas y rayas de viento se generan solo donde mira la cámara; el sol queda fijo en pantalla; el volcán está en el centro del campo |
| WorldDef | obstáculos recolocados para 30 m (Pradera 5, Cañón 5, Volcán 7; todos rompibles) |
| MenuScreen | ya no dibuja las rocas de fondo (el campo del combate es más ancho que el menú) |

El viento no se tocó: como los tiros son más largos y más rápidos, su efecto relativo queda casi igual que antes.
Ajustes rápidos en GameConfig / GameScreen: LEVEL_WIDTH (distancia), CAM_SHOOTER_OFFSET, CAM_LEAD, CAM_FOLLOW_SPEED, TURN_PAUSE_SECONDS.
Si quieres menos distancia, baja LEVEL_WIDTH a 26 y revisa las x de los obstáculos en WorldDef (el centro del campo es LEVEL_WIDTH / 2).
