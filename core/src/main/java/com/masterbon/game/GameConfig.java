package com.masterbon.game;

/** Constantes globales del juego. Unidades del mundo = metros (viewport virtual de 16 x 9). */
public final class GameConfig {
    private GameConfig() {}

    /** Título que aparece en la pantalla de bienvenida. */
    public static final String GAME_TITLE = "MasterBon";

    public static final float WORLD_WIDTH = 16f;   // lo que se ve en pantalla (el "viewport")
    public static final float WORLD_HEIGHT = 9f;
    public static final float GROUND_Y = 1.5f;

    /**
     * Ancho TOTAL del campo de duelo (en el combate la pantalla solo muestra WORLD_WIDTH de golpe y la cámara se mueve).
     * Los dos combatientes quedan a LEVEL_WIDTH - 2 x FIGHTER_MARGIN de distancia: no se ve al rival desde tu lado.
     */
    public static final float LEVEL_WIDTH = 30f;
    /** Distancia de cada combatiente al borde de su lado del campo. */
    public static final float FIGHTER_MARGIN = 3f;

    /** Gravedad en m/s^2 (negativa = hacia abajo). Cada proyectil la multiplica por su gravityScale. */
    public static final float GRAVITY = -9.8f;

    /** Velocidad de salida del proyectil cuando force = 1 (y speedMultiplier = 1). */
    public static final float MAX_LAUNCH_SPEED = 24f;

    /** Vida por defecto de un personaje (cada CharacterDef puede definir la suya). */
    public static final int MAX_HP = 100;

    /** Daño por defecto de un proyectil (cada ProjectileDef puede definir el suyo). */
    public static final int HIT_DAMAGE = 20;

    /** Máximo de proyectiles simultáneos por lanzamiento (tamaño del pool en GameScreen). */
    public static final int MAX_PROJECTILES = 5;

    /** Zonas de impacto (fracción de la altura del personaje). La cabeza ocupa la parte alta, las piernas la baja. */
    public static final float HEAD_FRACTION = 0.28f;
    public static final float LEGS_FRACTION = 0.30f;
    /** Multiplicadores de daño según la zona golpeada. */
    public static final float HEADSHOT_MULTIPLIER = 1.75f;
    public static final float LEGSHOT_MULTIPLIER = 0.7f;

    // ---- Modelo de daño (ver DamageCalculator) ----
    // daño = base x zona x distancia x potencia, con un tope por impacto y otro por turno.

    /** Recorrido (m) de un tiro "normal" (los combatientes están a 24 m; el camino curvo mide ~27 m). Más lejos = más daño, más cerca = menos. */
    public static final float RANGE_REFERENCE = 27f;
    public static final float RANGE_PER_METER = 0.012f;
    public static final float RANGE_MIN = 0.90f;
    public static final float RANGE_MAX = 1.15f;

    /** Un tiro flojo pega POWER_MIN y uno a tope POWER_MAX (se atenúa en proyectiles ligeros, se acentúa en pesados). */
    public static final float POWER_MIN = 0.85f;
    public static final float POWER_MAX = 1.15f;
    /** Fuerza (0..1) que se toma como "tiro normal" al medir la potencia. */
    public static final float POWER_REFERENCE_FORCE = 0.8f;

    /** Un solo impacto nunca quita más de esta fracción de la vida MÁXIMA del rival (mínimo 3 golpes para un K.O.). */
    public static final float MAX_HIT_FRACTION = 0.45f;
    /** Entre todos los proyectiles / explosiones de UN turno tampoco se pasa de esta fracción (el veneno no cuenta). */
    public static final float MAX_TURN_FRACTION = 0.60f;

    /** Límites de cuánto empuja el viento a un proyectil ligero / pesado (ver ProjectileDef.windSusceptibility). */
    public static final float WIND_SUSCEPTIBILITY_MIN = 0.6f;
    public static final float WIND_SUSCEPTIBILITY_MAX = 1.5f;

    /** Cuánto sube el viento máximo (y las ráfagas) cuando el clima del mundo está en su punto álgido (+35%). */
    public static final float WEATHER_WIND_BOOST = 0.35f;

    /** Cámara lenta (escala de tiempo) y su duración, en segundos reales. */
    public static final float SLOWMO_SCALE = 0.3f;
    public static final float SLOWMO_HEADSHOT_SECONDS = 0.45f;
    public static final float SLOWMO_KO_SECONDS = 1.6f;

    /** Muestra la línea punteada de trayectoria mientras se apunta. */
    public static final boolean SHOW_AIM_PREVIEW = true;

    /** La línea punteada también tiene en cuenta el viento (false = hay que compensarlo a ojo; más difícil). */
    public static final boolean PREVIEW_SHOWS_WIND = false;
}
