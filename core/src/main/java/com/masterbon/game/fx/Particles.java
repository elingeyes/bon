package com.masterbon.game.fx;

import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;

/**
 * Partículas simples (sangre, polvo, chispas, estela, lluvia, polen) en un pool fijo: no crea objetos mientras
 * se juega, así no genera basura para el recolector en Android. Se dibujan como círculos con desvanecido, o como
 * rayas alargadas en la dirección del movimiento (lluvia, polvo arrastrado por el viento) si tienen {@code stretch}.
 */
public final class Particles {
    private final int max;
    private final float[] x, y, vx, vy, life, maxLife, size, r, g, b, gravity, stretch, alpha;
    /** Tipo de cada partícula: círculo (por defecto), chispa afilada o esquirla que gira. */
    private static final byte DOT = 0, SPARK = 1, SHARD = 2;
    private final byte[] kind;
    private final float[] rot, spin;
    private int cursor;

    // Ondas expansivas (pool pequeño de 8): anillo que crece y se desvanece.
    private static final int SHOCKS = 8;
    private static final float SHOCK_SECONDS = 0.35f;
    private final float[] shX = new float[SHOCKS], shY = new float[SHOCKS], shMax = new float[SHOCKS], shAge = new float[SHOCKS];
    private int shCursor;
    private final float floorY;

    public Particles(int max, float floorY) {
        this.max = max;
        this.floorY = floorY;
        x = new float[max]; y = new float[max]; vx = new float[max]; vy = new float[max];
        life = new float[max]; maxLife = new float[max]; size = new float[max];
        r = new float[max]; g = new float[max]; b = new float[max]; gravity = new float[max];
        stretch = new float[max]; alpha = new float[max];
        kind = new byte[max]; rot = new float[max]; spin = new float[max];
        for (int i = 0; i < SHOCKS; i++) shAge[i] = SHOCK_SECONDS;   // todas apagadas
    }

    public void emit(float px, float py, float pvx, float pvy, float lifeSeconds, float radius,
                     float cr, float cg, float cb, float grav) {
        emit(px, py, pvx, pvy, lifeSeconds, radius, cr, cg, cb, grav, 0f, 1f);
    }

    /**
     * @param stretch 0 = círculo; &gt; 0 = raya que mide (velocidad x stretch) hacia atrás (p. ej. 0.035 para lluvia)
     * @param maxAlpha opacidad máxima 0..1 (la partícula se desvanece desde ahí)
     */
    public void emit(float px, float py, float pvx, float pvy, float lifeSeconds, float radius,
                     float cr, float cg, float cb, float grav, float stretchFactor, float maxAlpha) {
        int i = cursor;
        cursor = (cursor + 1) % max; // sobrescribe la más antigua si el pool está lleno
        x[i] = px; y[i] = py; vx[i] = pvx; vy[i] = pvy;
        life[i] = lifeSeconds; maxLife[i] = lifeSeconds; size[i] = radius;
        r[i] = cr; g[i] = cg; b[i] = cb; gravity[i] = grav;
        stretch[i] = stretchFactor; alpha[i] = maxAlpha;
        kind[i] = DOT; rot[i] = 0f; spin[i] = 0f;
    }

    /** Chispa afilada: raya larga en la dirección del movimiento, caliente al inicio y roja al final. */
    public void emitSpark(float px, float py, float pvx, float pvy, float lifeSeconds, float width, float grav) {
        int i = cursor;
        emit(px, py, pvx, pvy, lifeSeconds, width, 1f, 1f, 0.2f, grav);
        kind[i] = SPARK;
    }

    /** Esquirla (de roca o de sangre seca): triángulo que gira mientras cae. */
    public void emitShard(float px, float py, float pvx, float pvy, float lifeSeconds, float radius,
                          float cr, float cg, float cb, float grav) {
        int i = cursor;
        emit(px, py, pvx, pvy, lifeSeconds, radius, cr, cg, cb, grav);
        kind[i] = SHARD;
        rot[i] = MathUtils.random(MathUtils.PI2);
        spin[i] = MathUtils.random(-14f, 14f);
    }

    /** Onda expansiva: anillo de radio final {@code maxRadius} (0.6-1.2 según el peso del proyectil). */
    public void shockwave(float px, float py, float maxRadius) {
        int i = shCursor;
        shCursor = (shCursor + 1) % SHOCKS;
        shX[i] = px; shY[i] = py; shMax[i] = maxRadius; shAge[i] = 0f;
    }

    /**
     * Receta de impacto: 10-18 chispas, 6-10 esquirlas del color dado, onda de choque y 3 bocanadas de polvo oscuro.
     * {@code heft} = peso del proyectil (0.5-2.2); (dirX, dirY) = hacia dónde iba.
     */
    public void impact(float px, float py, float dirX, float dirY, float heft,
                       float shardR, float shardG, float shardB) {
        float baseAngle = MathUtils.atan2(dirY, dirX);
        int sparks = MathUtils.random(10, 18);
        for (int k = 0; k < sparks; k++) {
            float a = baseAngle + MathUtils.random(-1f, 1f) * 1.3f;
            float sp = MathUtils.random(6f, 14f);
            emitSpark(px, py, MathUtils.cos(a) * sp, MathUtils.sin(a) * sp, MathUtils.random(0.25f, 0.45f), 0.05f, -14f);
        }
        int shards = MathUtils.random(6, 10);
        for (int k = 0; k < shards; k++) {
            float a = baseAngle + MathUtils.random(-1f, 1f) * 1.6f;
            float sp = MathUtils.random(2f, 7f);
            emitShard(px, py, MathUtils.cos(a) * sp, MathUtils.sin(a) * sp + 1.5f, MathUtils.random(0.5f, 0.9f),
                    MathUtils.random(0.05f, 0.10f), shardR, shardG, shardB, -14f);
        }
        shockwave(px, py, MathUtils.clamp(0.6f + 0.25f * heft, 0.6f, 1.2f));
        for (int k = 0; k < 3; k++) {
            emit(px + MathUtils.random(-0.2f, 0.2f), py + MathUtils.random(-0.1f, 0.2f),
                    MathUtils.random(-0.8f, 0.8f), MathUtils.random(0.2f, 1.2f), 0.7f, MathUtils.random(0.22f, 0.35f),
                    0.10f, 0.09f, 0.09f, 0f, 0f, 0.25f);
        }
    }

    /**
     * Ráfaga de partículas en abanico alrededor de (dirX, dirY).
     * spreadDeg = apertura total del abanico en grados.
     */
    public void burst(float px, float py, int count, float dirX, float dirY, float spreadDeg,
                      float minSpeed, float maxSpeed, float lifeSeconds, float radius,
                      float cr, float cg, float cb, float grav) {
        float baseAngle = MathUtils.atan2(dirY, dirX);
        for (int i = 0; i < count; i++) {
            float a = baseAngle + MathUtils.random(-0.5f, 0.5f) * spreadDeg * MathUtils.degreesToRadians;
            float speed = MathUtils.random(minSpeed, maxSpeed);
            emit(px, py, MathUtils.cos(a) * speed, MathUtils.sin(a) * speed,
                    lifeSeconds * MathUtils.random(0.6f, 1.2f), radius * MathUtils.random(0.6f, 1.3f),
                    cr, cg, cb, grav);
        }
    }

    /** Suma {@code dv} (m/s) a la velocidad horizontal de todas las partículas vivas: así reaccionan al viento. */
    public void pushX(float dv) {
        for (int i = 0; i < max; i++) {
            if (life[i] > 0f) vx[i] += dv;
        }
    }

    public void update(float dt) {
        for (int i = 0; i < max; i++) {
            if (life[i] <= 0f) continue;
            life[i] -= dt;
            vy[i] += gravity[i] * dt;
            rot[i] += spin[i] * dt;
            x[i] += vx[i] * dt;
            y[i] += vy[i] * dt;
            if (y[i] < floorY - 0.05f && gravity[i] < 0f) life[i] = 0f; // cae dentro del suelo (las que suben no)
        }
        for (int i = 0; i < SHOCKS; i++) {
            if (shAge[i] < SHOCK_SECONDS) shAge[i] += dt;
        }
    }

    /** Llamar entre shapes.begin(Filled) y end() con el blending activado. */
    public void draw(ShapeRenderer sr) {
        for (int i = 0; i < max; i++) {
            if (life[i] <= 0f) continue;
            float a = life[i] / maxLife[i];
            if (kind[i] == SPARK) {
                sr.setColor(1f, 0.5f + 0.5f * a, 0.15f * a, a);
                sr.rectLine(x[i] - vx[i] * 0.04f, y[i] - vy[i] * 0.04f, x[i], y[i], size[i] * (0.3f + 0.7f * a));
                continue;
            }
            if (kind[i] == SHARD) {
                float c = MathUtils.cos(rot[i]), n = MathUtils.sin(rot[i]), s = size[i] * (0.5f + 0.5f * a) * 2f;
                sr.setColor(r[i], g[i], b[i], Math.min(1f, a * 3f));
                sr.triangle(x[i] + c * s * 1.6f, y[i] + n * s * 1.6f,
                        x[i] - c * s * 0.8f - n * s * 0.7f, y[i] - n * s * 0.8f + c * s * 0.7f,
                        x[i] - c * s * 0.8f + n * s * 0.7f, y[i] - n * s * 0.8f - c * s * 0.7f);
                continue;
            }
            sr.setColor(r[i], g[i], b[i], Math.min(1f, a * 1.6f) * alpha[i]);
            if (stretch[i] > 0f) {
                sr.rectLine(x[i] - vx[i] * stretch[i], y[i] - vy[i] * stretch[i], x[i], y[i], size[i] * 2f);
            } else {
                sr.circle(x[i], y[i], size[i] * (0.35f + 0.65f * a), 8);
            }
        }
    }

    /** Ondas expansivas. Llamar junto a {@link #draw}, entre shapes.begin(Filled) y end(). */
    public void drawShocks(ShapeRenderer sr) {
        for (int i = 0; i < SHOCKS; i++) {
            if (shAge[i] >= SHOCK_SECONDS) continue;
            float t = shAge[i] / SHOCK_SECONDS;
            float inv = 1f - t;
            float radius = shMax[i] * (1f - inv * inv * inv);          // sale rápido y frena
            float thick = 0.18f * inv;
            sr.setColor(1f, 0.92f, 0.75f, inv);
            for (int k = 0; k < 28; k++) {
                float a0 = k / 28f * MathUtils.PI2, a1 = (k + 1) / 28f * MathUtils.PI2;
                sr.rectLine(shX[i] + MathUtils.cos(a0) * radius, shY[i] + MathUtils.sin(a0) * radius,
                        shX[i] + MathUtils.cos(a1) * radius, shY[i] + MathUtils.sin(a1) * radius, thick);
            }
        }
    }

    public void clear() {
        for (int i = 0; i < max; i++) life[i] = 0f;
        for (int i = 0; i < SHOCKS; i++) shAge[i] = SHOCK_SECONDS;
    }
}
