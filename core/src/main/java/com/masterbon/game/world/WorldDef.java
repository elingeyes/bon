package com.masterbon.game.world;

import com.masterbon.game.GameConfig;

/**
 * Un "mundo" de combate: aspecto (colores) + reglas que lo hacen dinámico. Es solo DATOS inmutables; lo que cambia
 * durante la partida (rocas rotas, viento del turno, clima) vive en {@link WorldState}.
 * <ul>
 *   <li><b>viento</b>: empuja los proyectiles en horizontal. Se sortea de nuevo en cada turno (entre -windMax y +windMax)
 *       y además sopla con <b>ráfagas</b> ({@code gustiness}) durante el vuelo. La línea punteada NO lo incluye:
 *       hay que compensarlo a ojo con la flecha del HUD. Los proyectiles ligeros se desvían más que los pesados.</li>
 *   <li><b>obstáculos</b>: bloques de roca que detienen los proyectiles: {x, yBase, ancho, alto, resistencia}.
 *       yBase se mide desde el suelo. Con resistencia &gt; 0 se pueden DESTRUIR a golpes (cada impacto resta la masa
 *       del proyectil; las explosiones también); con 0 son indestructibles.</li>
 *   <li><b>clima</b>: periodos de calma que se alternan con un fenómeno (lluvia, tormenta de arena, erupción) que sube
 *       poco a poco, oscurece el cielo y aumenta el viento hasta un 35%.</li>
 *   <li><b>partículas ambientales</b>: polen, polvo o brasas que se mueven con el viento.</li>
 * </ul>
 * Para añadir un mundo nuevo: crea otro con {@link #named} y agrégalo a {@link #ALL}. Colores = {r, g, b} de 0 a 1.
 */
public final class WorldDef {
    /** Fenómeno climático que se alterna con la calma. */
    public enum Weather {
        NONE("Despejado"), RAIN("Lluvia"), SANDSTORM("Tormenta de arena"), ERUPTION("Erupción");

        public final String label;
        Weather(String label) { this.label = label; }
    }

    /** Partículas ambientales permanentes. */
    public enum Ambient { NONE, POLLEN, DUST, EMBERS }

    public final String name;
    public final String description;
    /** Resumen para el menú: viento, obstáculos y clima. */
    public final String info;
    /** Aceleración máxima del viento en m/s^2 (0 = sin viento). */
    public final float windMax;
    /** Intensidad de las ráfagas (0 = viento constante; 0.3 = oscila ±30% durante el vuelo). */
    public final float gustiness;
    /** Cada obstáculo: {x, yBaseSobreElSuelo, ancho, alto, resistencia (opcional; 0 o ausente = indestructible)}. */
    public final float[][] obstacles;
    /** Valoración para el menú (1 = fácil ... 3 = muy difícil). */
    public final int difficulty;

    public final float[] skyLow, skyHigh, farHill, nearHill, tree, groundTop, ground, groundDark, tuft, rock, rockLight;
    public final boolean sun;
    public final boolean lava;
    public final int trees;
    /** Música de fondo: assets/musica/{music}.ogg */
    public final String music;

    public final Weather weather;
    public final Ambient ambient;
    /** Segundos de calma entre fenómenos y duración de cada fenómeno (se sortea entre mínimo y máximo). */
    public final float calmMin, calmMax, eventMin, eventMax;

    private WorldDef(Builder b) {
        this.name = b.name;
        this.description = b.description;
        this.difficulty = b.difficulty;
        this.windMax = b.windMax;
        this.gustiness = b.gustiness;
        this.obstacles = b.obstacles;
        float[][] p = b.palette;
        skyLow = p[0];
        skyHigh = p[1];
        farHill = p[2];
        nearHill = p[3];
        tree = p[4];
        groundTop = p[5];
        ground = p[6];
        groundDark = p[7];
        tuft = p[8];
        rock = p[9];
        rockLight = p[10];
        this.sun = b.sun;
        this.lava = b.lava;
        this.trees = b.trees;
        this.music = b.music;
        this.weather = b.weather;
        this.ambient = b.ambient;
        this.calmMin = b.calmMin;
        this.calmMax = b.calmMax;
        this.eventMin = b.eventMin;
        this.eventMax = b.eventMax;
        this.info = buildInfo();
    }

    private String buildInfo() {
        StringBuilder sb = new StringBuilder();
        sb.append(hasWind() ? "Viento hasta " + (Math.round(windMax * 10f) / 10f) : "Sin viento");
        if (gustiness > 0f) sb.append(" con ráfagas");
        sb.append("  |  ");
        int destructible = 0;
        for (int i = 0; i < obstacles.length; i++) if (obstacleDurability(i) > 0f) destructible++;
        if (obstacles.length == 0) sb.append("Sin obstáculos");
        else sb.append(obstacles.length).append(obstacles.length == 1 ? " obstáculo" : " obstáculos")
                .append(destructible > 0 ? " (rompibles)" : "");
        if (weather != Weather.NONE) sb.append("  |  Clima: ").append(weather.label);
        return sb.toString();
    }

    public boolean hasWind() { return windMax > 0f; }

    /** Obstáculo i como rectángulo en coordenadas del mundo (y absoluta). */
    public float obstacleX(int i) { return obstacles[i][0]; }
    public float obstacleY(int i) { return GameConfig.GROUND_Y + obstacles[i][1]; }
    public float obstacleW(int i) { return obstacles[i][2]; }
    public float obstacleH(int i) { return obstacles[i][3]; }
    /** Resistencia del obstáculo (0 = indestructible). */
    public float obstacleDurability(int i) { return obstacles[i].length > 4 ? obstacles[i][4] : 0f; }

    // ------------------------------------------------------------------ construcción

    public static Builder named(String name, String description) {
        return new Builder(name, description);
    }

    public static final class Builder {
        private final String name;
        private final String description;
        private int difficulty = 1;
        private float windMax;
        private float gustiness;
        private float[][] obstacles = new float[0][];
        private float[][] palette;
        private boolean sun;
        private boolean lava;
        private int trees;
        private String music = "pradera";
        private Weather weather = Weather.NONE;
        private Ambient ambient = Ambient.NONE;
        private float calmMin = 20f, calmMax = 30f, eventMin = 10f, eventMax = 16f;

        private Builder(String name, String description) {
            this.name = name;
            this.description = description;
        }

        public Builder difficulty(int v) { difficulty = v; return this; }
        public Builder wind(float max, float gustiness) { windMax = max; this.gustiness = gustiness; return this; }
        public Builder obstacles(float[]... v) { obstacles = v; return this; }
        public Builder palette(float[][] v) { palette = v; return this; }
        public Builder sun(boolean v) { sun = v; return this; }
        public Builder lava(boolean v) { lava = v; return this; }
        public Builder trees(int v) { trees = v; return this; }
        public Builder music(String v) { music = v; return this; }
        public Builder ambient(Ambient v) { ambient = v; return this; }

        public Builder weather(Weather type, float calmMin, float calmMax, float eventMin, float eventMax) {
            this.weather = type;
            this.calmMin = calmMin;
            this.calmMax = calmMax;
            this.eventMin = eventMin;
            this.eventMax = eventMax;
            return this;
        }

        public WorldDef build() {
            if (palette == null || palette.length < 11) throw new IllegalArgumentException("palette necesita 11 colores: " + name);
            if (windMax < 0f || gustiness < 0f || gustiness > 0.7f) throw new IllegalArgumentException("viento fuera de rango: " + name);
            return new WorldDef(this);
        }
    }

    private static float[] c(float r, float g, float b) { return new float[]{r, g, b}; }

    /** Color desde 0xRRGGBB (para pegar los hex de la paleta). */
    private static float[] h(int rgb) {
        return new float[]{((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f};
    }

    public static final WorldDef PRADERA = WorldDef.named("Pradera",
            "Brisa suave, cinco rocas bajas rompibles y lluvia que sube el viento. Ideal para aprender.")
            .difficulty(1)
            .wind(1.0f, 0.20f)
            .obstacles(
                    new float[]{7.00f, 0f, 0.80f, 0.9f, 1.8f},    // roca baja cerca del Jugador 1
                    new float[]{11.60f, 0f, 0.80f, 1.1f, 1.8f},
                    new float[]{14.60f, 0f, 0.80f, 1.5f, 2.2f},   // roca central (la más alta)
                    new float[]{17.60f, 0f, 0.80f, 1.1f, 1.8f},
                    new float[]{22.20f, 0f, 0.80f, 0.9f, 1.8f})   // roca baja cerca del Jugador 2
            .palette(new float[][]{
                    h(0x7C8579), h(0x1F2A3A), h(0x46544F), h(0x34423A), h(0x16201B),   // bosque en penumbra
                    h(0x55603F), h(0x333B28), h(0x1B2016), h(0x6A7447), h(0x4C4B4D), h(0x6E6C68)})
            .sun(true).trees(9).music("pradera")
            .weather(Weather.RAIN, 22f, 36f, 12f, 18f)
            .ambient(Ambient.POLLEN)
            .build();

    public static final WorldDef CANON = WorldDef.named("Cañón ventoso",
            "Pilar central, agujas y rocas rompibles, viento y tormentas de arena.")
            .difficulty(2)
            .wind(1.8f, 0.30f)
            .obstacles(
                    new float[]{14.55f, 0f, 0.90f, 2.4f, 3.5f},   // pilar central
                    new float[]{9.00f, 0f, 0.60f, 1.7f, 2.0f},    // aguja del Jugador 1
                    new float[]{20.40f, 0f, 0.60f, 1.7f, 2.0f},   // aguja del Jugador 2
                    new float[]{6.40f, 0f, 0.70f, 1.0f, 1.5f},    // roca baja cerca del Jugador 1
                    new float[]{22.90f, 0f, 0.70f, 1.0f, 1.5f})   // roca baja cerca del Jugador 2
            .palette(new float[][]{
                    h(0xB58B62), h(0x3B2B38), h(0x7A5A48), h(0x5A4034), h(0x2E2219),   // ocaso de ceniza
                    h(0x8A6B47), h(0x5E4733), h(0x3A2B20), h(0x7B6140), h(0x4A3A36), h(0x7A6256)})
            .sun(true).trees(3).music("canon")
            .weather(Weather.SANDSTORM, 16f, 28f, 10f, 16f)
            .ambient(Ambient.DUST)
            .build();

    public static final WorldDef VOLCAN = WorldDef.named("Volcán",
            "El más difícil: muro, escudos e islas flotantes rompibles, viento fuerte con ráfagas y erupciones.")
            .difficulty(3)
            .wind(2.8f, 0.35f)
            .obstacles(
                    new float[]{14.45f, 0f, 1.1f, 3.6f, 6.0f},    // muro central (junto al volcán)
                    new float[]{9.00f, 0f, 0.55f, 1.9f, 2.2f},    // escudo del Jugador 1
                    new float[]{20.45f, 0f, 0.55f, 1.9f, 2.2f},   // escudo del Jugador 2
                    new float[]{6.40f, 0f, 0.70f, 1.0f, 1.5f},    // roca baja cerca del Jugador 1
                    new float[]{22.90f, 0f, 0.70f, 1.0f, 1.5f},   // roca baja cerca del Jugador 2
                    new float[]{11.40f, 4.9f, 1.0f, 0.5f, 2.0f},  // isla de basalto flotante (izquierda)
                    new float[]{17.60f, 4.9f, 1.0f, 0.5f, 2.0f})  // isla de basalto flotante (derecha)
            .palette(new float[][]{
                    h(0x8A3326), h(0x110A12), h(0x2B1618), h(0x1C0F12), h(0x0D0909),
                    h(0x3B3234), h(0x221B1D), h(0x120E10), h(0x3A1D14), h(0x2D2729), h(0x5C443C)})
            .lava(true).trees(0).music("volcan")
            .weather(Weather.ERUPTION, 14f, 24f, 9f, 14f)
            .ambient(Ambient.EMBERS)
            .build();

    public static final WorldDef[] ALL = {PRADERA, CANON, VOLCAN};
}
