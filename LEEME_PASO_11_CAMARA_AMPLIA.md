# MasterBon - Paso 11: mundo ancho y camara estilo Bowmasters

El nivel mide 30 m y la pantalla ensena 16 m, asi que NO se ve al rival. Hay que calcular angulo y fuerza a ojo.

## Como funciona
1. APUNTAR: la camara se queda con el tirador (el queda al 25% de la pantalla, mirando hacia donde dispara).
   La linea punteada es corta a proposito: solo enseña el comienzo de la trayectoria.
2. LANZAR: la camara sigue al proyectil por el nivel (un poco por delante). Si el tiro sube mucho, la camara sube.
3. IMPACTO: la camara se queda en el resultado (acierto, suelo, roca) y, al cambiar el turno, viaja hasta el otro jugador.
   Mientras viaja no se puede apuntar ni lanzar (el toque se descarta; la CPU tampoco "piensa").
4. K.O.: zoom al cuerpo, como antes.
La vida de los dos se ve ahora en las esquinas de arriba (el rival esta fuera de la pantalla).

## Que cambio
- GameConfig: LEVEL_WIDTH (30), FIGHTER_MARGIN (4), constantes CAMERA_*, PREVIEW_SECONDS.
  MAX_LAUNCH_SPEED 14 -> 19.8 y RANGE_REFERENCE/RANGE_PER_METER escalados: las distancias se duplicaron y la velocidad
  sube x1.41, asi que las parabolas y el dano son los de siempre (BalanceCheck da exactamente los mismos numeros).
- GameScreen: camara por estados, foco en el proyectil lider, barras de vida de la interfaz, limites del nivel.
- Background: paisaje, nubes, arboles, lluvia, polvo y brasas repartidos por los 30 m.
- WorldDef: rocas movidas al centro del nivel (muro en x = 15; escudos del Volcan en x = 6.1 y 23.35).
- MenuScreen: el fondo ensena la parte central del nivel. tools/BalanceCheck.java usa GameConfig.

## Ajustes (en GameConfig)
- Mas facil de apuntar: sube PREVIEW_SECONDS (1.1) para ver mas trayectoria; o baja LEVEL_WIDTH y FIGHTER_MARGIN.
  Si cambias LEVEL_WIDTH, los combatientes quedan a LEVEL_WIDTH - 2*FIGHTER_MARGIN. Para conservar el equilibrio:
  MAX_LAUNCH_SPEED ~ 4.2 x raiz(distancia), RANGE_REFERENCE ~ distancia + 1 y RANGE_PER_METER ~ 0.385 / distancia.
  Mueve tambien las rocas de WorldDef al nuevo centro.
- El rival aparece un poco en pantalla al apuntar: sube CAMERA_AIM_AHEAD (4). Mas alto = el tirador queda mas cerca del centro.
- Camara mas viva o mas lenta: CAMERA_FOLLOW_RATE (7, sigue al proyectil) y CAMERA_PAN_RATE (3.2, viaja entre jugadores).
