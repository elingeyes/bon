package com.masterbon.game.characters;

import com.masterbon.game.GameConfig;

/** Datos (inmutables) del proyectil de un personaje: imagen, daño y "sensación" de vuelo. */
public final class ProjectileDef {
    public final String texturePath;
    public final float length;           // largo del sprite en unidades de mundo
    public final int damage;             // vida base que quita cada impacto (antes de zona / distancia / potencia)
    public final float speedMultiplier;  // multiplica la velocidad de salida (fuerza del brazo)
    public final float gravityScale;     // 1 = normal, <1 más "flotante", >1 más pesado
    public final int count;              // proyectiles por lanzamiento
    public final float spreadDegrees;    // separación angular entre proyectiles (si count > 1)
    /**
     * Masa (1 = una flecha). Un proyectil pesado casi no se desvía con el viento, rompe más rápido las rocas,
     * sacude más la cámara y su daño depende más de la fuerza del tiro; uno ligero es al revés.
     */
    public final float mass;
    /** Color de la estela (r, g, b de 0 a 1). */
    public final float[] trail;

    private ProjectileDef(Builder b) {
        this.texturePath = b.texturePath;
        this.length = b.length;
        this.damage = b.damage;
        this.speedMultiplier = b.speedMultiplier;
        this.gravityScale = b.gravityScale;
        this.count = b.count;
        this.spreadDegrees = b.spreadDegrees;
        this.mass = b.mass;
        this.trail = b.trail.clone();
    }

    /** Cuánto empuja el viento a este proyectil respecto a una flecha (1 = igual). Sale de la masa. */
    public float windSusceptibility() {
        float s = (float) (1.0 / Math.sqrt(mass));
        return s < GameConfig.WIND_SUSCEPTIBILITY_MIN ? GameConfig.WIND_SUSCEPTIBILITY_MIN
                : (s > GameConfig.WIND_SUSCEPTIBILITY_MAX ? GameConfig.WIND_SUSCEPTIBILITY_MAX : s);
    }

    public static Builder builder(String texturePath) {
        return new Builder(texturePath);
    }

    public static final class Builder {
        private final String texturePath;
        private float length = 0.7f;
        private int damage = GameConfig.HIT_DAMAGE;
        private float speedMultiplier = 1f;
        private float gravityScale = 1f;
        private int count = 1;
        private float spreadDegrees = 0f;
        private float mass = 1f;
        private float[] trail = {1f, 1f, 1f};

        private Builder(String texturePath) {
            if (texturePath == null || texturePath.isEmpty()) throw new IllegalArgumentException("texturePath vacío");
            this.texturePath = texturePath;
        }

        public Builder length(float v) { length = v; return this; }
        public Builder damage(int v) { damage = v; return this; }
        public Builder speedMultiplier(float v) { speedMultiplier = v; return this; }
        public Builder gravityScale(float v) { gravityScale = v; return this; }
        public Builder count(int v) { count = v; return this; }
        public Builder spreadDegrees(float v) { spreadDegrees = v; return this; }
        public Builder mass(float v) { mass = v; return this; }
        public Builder trail(float r, float g, float b) { trail = new float[]{r, g, b}; return this; }

        public ProjectileDef build() {
            if (length <= 0f) throw new IllegalArgumentException("length debe ser > 0");
            if (damage < 0) throw new IllegalArgumentException("damage no puede ser negativo");
            if (speedMultiplier <= 0f) throw new IllegalArgumentException("speedMultiplier debe ser > 0");
            if (gravityScale <= 0f) throw new IllegalArgumentException("gravityScale debe ser > 0");
            if (mass <= 0f) throw new IllegalArgumentException("mass debe ser > 0");
            if (count < 1 || count > GameConfig.MAX_PROJECTILES) {
                throw new IllegalArgumentException("count debe estar entre 1 y " + GameConfig.MAX_PROJECTILES);
            }
            return new ProjectileDef(this);
        }
    }
}
