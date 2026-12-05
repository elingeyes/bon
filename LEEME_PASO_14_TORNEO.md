# Paso 14 — Torneo contra la CPU

**Menú principal -> "Torneo vs CPU"**: eliges tu personaje y enfrentas una escalera de rivales con eliminación directa (un combate por ronda).

- **Rivales:** todos los demás personajes, mezclados y de menos a más vida (el más duro, al final). Entre 3 y 5 rondas; si hay pocos personajes se repiten.
- **Mundo:** cambia en cada ronda (Pradera -> Cañón -> Volcán), empezando por el que tengas elegido.
- **Dificultad:** la CPU empieza más certera en cada ronda y aprende más rápido tras fallar.
- **Fin de combate:** ganas -> "Siguiente ronda"; pierdes -> "Reintentar torneo"; en la final -> "¡CAMPEÓN DEL TORNEO!" y "Nuevo torneo". "Menú" abandona.
- El HUD muestra "Torneo - Ronda X de N" en lugar del marcador.

Código: `Tournament.java` (lógica sin OpenGL), `GameContext.tournamentMode`, `ScreenFlow.startTournamentMatch`, y cambios en `MenuScreen`, `CharacterSelectScreen` y `GameScreen`. Sin compilar aquí: si Gradle da un error, mándalo.
