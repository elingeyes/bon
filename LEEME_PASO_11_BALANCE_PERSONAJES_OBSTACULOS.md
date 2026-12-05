# MasterBon - Paso 11: balance, personajes nuevos y obstaculos

## 1. Balance de vida y daño
El Gigante (150 de vida, 24 de daño, 2.8 de alto) necesitaba 6-9 aciertos para caer y mataba en ~4: demasiada ventaja.

| Personaje  | Vida (antes -> ahora) | Daño base (antes -> ahora) | Otros cambios |
|------------|----------------------|----------------------------|---------------|
| Gigante    | 150 -> 115           | 24 -> 19                   | altura 2.8 -> 2.5, peso 2.2 -> 1.8, masa 2.2 -> 1.8, velocidad x0.85 -> x0.9, temblor 8 -> 6 |
| Ninja      | 75 -> 88             | 8 -> 9 (x3 dardos)         | |
| Mago       | 85 -> 90             | 14 -> 15                   | |
| Alquimista | 95                   | 11 -> 12                   | |
| Arquero    | 100                  | 20                         | sin cambios |

Aciertos esperados para matar (tools/BalanceCheck.java): antes entre 3.1 y 8.8, ahora entre 3.6 y 5.9.
El Gigante sigue siendo el mas resistente, pero ya no gana casi todos los duelos.
Para ajustar mas: personaje.json (vida, proyectil.dano). Para comprobar: ver el comentario al inicio de BalanceCheck.java.

## 2. Personajes mas llamativos (Arquero, Gigante, Ninja)
- Arquero: Robin Hood (capucha verde con pluma, aljaba, arco). Flecha con plumas rojas/doradas.
- Gigante: ogro verde con casco vikingo, colmillos, barba roja y chaleco de piel. Roca con grietas de lava.
- Ninja: traje azul noche, bufanda roja ondeando, katana a la espalda, ojos brillantes. Kunai con anilla roja.
- Se regeneraron quieto, apuntar, lanzar, golpeado, derrota y victoria (animacion "de recortes").
  Arquero y Gigante ahora tienen reposo animado de 4 cuadros; el Ninja tiene golpeado de 3 cuadros (antes 2).
- Para volver a dibujarlos: python tools/generar_sprites.py --redibujar  (requiere Pillow).
  Tus propios PNG se pueden poner encima con el mismo nombre y tamaño de cuadro.

## 3. Obstaculos en los mundos (WorldDef.java) - todos rompibles
| Mundo   | Antes            | Ahora |
|---------|------------------|-------|
| Pradera | ninguno          | 3 rocas bajas (alturas 1.0 / 1.4 / 1.0) |
| Cañon   | 1 pilar          | pilar central + 2 agujas de roca (1.7 de alto) |
| Volcan  | muro + 2 escudos | muro + 2 escudos + 2 islas de basalto FLOTANTES (la zona de tiro medio-alto queda tapada: hay que lanzar muy alto, o rasante, o romperlas) |
- Las islas flotantes no dibujan sombra en el suelo (Background.drawObstacles).
- Cada obstaculo es {x, altura_sobre_suelo, ancho, alto, resistencia}; edita las cifras en WorldDef.java.

## Archivos modificados
assets/personajes/{arquero,gigante,ninja,mago,alquimista}/personaje.json
assets/personajes/{arquero,gigante,ninja}/*.png
core/.../world/WorldDef.java, core/.../fx/Background.java
tools/BalanceCheck.java, tools/generar_sprites.py
