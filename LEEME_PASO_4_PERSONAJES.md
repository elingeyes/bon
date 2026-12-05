# MasterBon - Sistema de personajes (incluye el paso 3)

Copia estas carpetas sobre tu proyecto (sirve sobre tu zip actual; no necesitas aplicar el paso 3 antes).
No hace falta tocar android/, lwjgl3/ ni ningun build.gradle.

NUEVOS
  core/.../characters/AnimationDef.java, ProjectileDef.java, CharacterDef.java, Characters.java
  core/.../Assets.java
  assets/*.png  (imagenes de EJEMPLO: character, giant, ninja_idle, ninja_hurt, projectile, kunai, rock)
REEMPLAZAN
  core/.../GameConfig.java, MasterBonGame.java, entities/Fighter.java, entities/Projectile.java, screens/GameScreen.java

Para anadir un personaje: ver la guia (copiar PNG a assets/ + una constante en Characters.java).
Para cambiar el duelo: MasterBonGame.create() -> Characters.ARCHER / GIANT / NINJA.
