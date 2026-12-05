# MasterBon - Paso 6: estilo Bowmasters

Cambios (todo en core/, no hace falta tocar android/ ni gradle):
- Zonas de impacto: cabeza x2 (¡CABEZAZO!), cuerpo x1, piernas x0.7 (ver GameConfig).
- Flechas que se clavan en el cuerpo y en el suelo.
- Sangre, polvo, estela, numeros de dano, sacudida de camara, parada de impacto, camara lenta.
- K.O.: el cuerpo sale volando (ragdoll), camara lenta y zoom.
- Modo vs CPU (boton "Modo" en la seleccion). La CPU falla al principio y afina la punteria.
- Fondo con paisaje, sombras, marcador de victorias, indicador de turno, barra de vida con estela.

Ajustes rapidos: GameConfig (multiplicadores, camara lenta) y GameScreen (CPU_*_ERROR).
Nuevos archivos: core/.../fx/Background.java, Particles.java, FloatingTexts.java
