package com.masterbon.game.world;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.masterbon.game.GameConfig;

/**
 * Lo que CAMBIA durante una partida en un {@link WorldDef} (que es solo datos):
 * <ul>
 *   <li>obstáculos con resistencia: se dañan, se agrietan y se destruyen;</li>
 *   <li>viento del turno con ráfagas (la misma fórmula del proyectil, ver {@link WindMath});</li>
 *   <li>clima: calma -&gt; fenómeno (lluvia / tormenta de arena / erupción) -&gt; calma, con intensidad 0..1 suave.</li>
 * </ul>
 * Sin OpenGL ni objetos nuevos por frame. {@link Background} lo lee para dibujar; GameScreen lo actualiza.
 */
public final class WorldState {
    /** Segundos que tarda el clima en pasar de calma a su punto álgido (y al revés). */
    private static final float WEATHER_FADE_SECONDS = 3f;
    private static final float MAX_GUST = 0.7f;

    private final WorldDef world;

    // ---- obstáculos ----
    private final Rectangle[] rects;
    private final float[] hp;
    private final boolean[] alive;
    private final float[] flash;     // destello al recibir un golpe (1 -> 0)

    // ---- viento ----
    private float wind;              // aceleración base del turno (con signo)
    private float gust, gustOmega, gustPhase;
    private float windClock;

    // ---- clima ----
    private boolean eventActive;
    private float weatherTimer;
    private float intensity;         // 0 = calma, 1 = fenómeno en su punto álgido
    private float lightning;         // destello de rayo (1 -> 0)
    private float lightningTimer;

    public WorldState(WorldDef world) {
        this.world = world;
        int n = world.obstacles.length;
        rects = new Rectangle[n];
        hp = new float[n];
        alive = new boolean[n];
        flash = new float[n];
        for (int i = 0; i < n; i++) {
            rects[i] = new Rectangle(world.obstacleX(i), world.obstacleY(i), world.obstacleW(i), world.obstacleH(i));
        }
        reset();
    }

    public WorldDef def() { return world; }

    /** Restaura obstáculos y clima (nueva partida). El viento se vuelve a sortear con {@link #rollWind()}. */
    public void reset() {
        for (int i = 0; i < hp.length; i++) {
            hp[i] = world.obstacleDurability(i);
            alive[i] = true;
            flash[i] = 0f;
        }
        eventActive = false;
        intensity = 0f;
        lightning = 0f;
        lightningTimer = MathUtils.random(3f, 8f);
        weatherTimer = MathUtils.random(world.calmMin * 0.5f, world.calmMax);
        wind = 0f;
        gust = 0f;
        windClock = 0f;
    }

    // ------------------------------------------------------------------ tiempo

    /** Avanza clima, destellos y el reloj del viento. Tiempo real (no se frena con la cámara lenta). */
    public void update(float dt) {
        windClock += dt;
        for (int i = 0; i < flash.length; i++) if (flash[i] > 0f) flash[i] = Math.max(0f, flash[i] - dt * 4f);

        if (world.weather == WorldDef.Weather.NONE) return;
        weatherTimer -= dt;
        if (weatherTimer <= 0f) {
            eventActive = !eventActive;
            weatherTimer = eventActive ? MathUtils.random(world.eventMin, world.eventMax)
                                       : MathUtils.random(world.calmMin, world.calmMax);
        }
        float step = dt / WEATHER_FADE_SECONDS;
        float target = eventActive ? 1f : 0f;
        intensity += MathUtils.clamp(target - intensity, -step, step);

        if (lightning > 0f) lightning = Math.max(0f, lightning - dt * 3f);
        if (world.weather == WorldDef.Weather.RAIN && intensity > 0.6f) {
            lightningTimer -= dt;
            if (lightningTimer <= 0f) {
                lightning = 1f;
                lightningTimer = MathUtils.random(3.5f, 9f);
            }
        }
    }

    // ------------------------------------------------------------------ viento

    /**
     * Sortea el viento del turno: nunca casi nulo (para que se note). El clima en su punto álgido lo hace
     * hasta un 35% más fuerte y con más ráfagas.
     */
    public void rollWind() {
        windClock = 0f;
        if (!world.hasWind()) {
            wind = 0f;
            gust = 0f;
            return;
        }
        float boost = 1f + GameConfig.WEATHER_WIND_BOOST * intensity;
        float magnitude = MathUtils.random(0.25f, 1f) * world.windMax * boost;
        wind = MathUtils.randomBoolean() ? magnitude : -magnitude;
        gust = Math.min(MAX_GUST, world.gustiness * (1f + 0.6f * intensity));
        gustOmega = MathUtils.random(1.4f, 3.2f);
        gustPhase = MathUtils.random(0f, MathUtils.PI2);
    }

    /** Viento base del turno (con signo): el número y la flecha del HUD. */
    public float wind() { return wind; }
    /** Ráfagas relativas (0..0.7): el proyectil las usa para modular el viento durante el vuelo. */
    public float gust() { return gust; }
    public float gustOmega() { return gustOmega; }
    public float gustPhase() { return gustPhase; }

    /** Viento "en vivo", con las ráfagas: sirve para mover nubes, hierba y rayas. */
    public float liveWind() {
        return WindMath.acceleration(windClock, wind, gust, gustOmega, gustPhase);
    }

    // ------------------------------------------------------------------ clima

    /** 0 = calma ... 1 = fenómeno en su punto álgido. */
    public float weatherIntensity() { return intensity; }

    /** Nombre del clima para el HUD ("" mientras está en calma). Sin crear Strings nuevos. */
    public String weatherLabel() {
        return intensity > 0.25f ? world.weather.label : "";
    }

    /** Destello de rayo (0..1), solo con lluvia fuerte. */
    public float lightning() { return lightning; }

    /** true mientras el volcán está en plena erupción (la cámara tiembla un poco). */
    public boolean isErupting() {
        return world.weather == WorldDef.Weather.ERUPTION && intensity > 0.6f;
    }

    // ------------------------------------------------------------------ obstáculos

    public int obstacleCount() { return rects.length; }

    public boolean isAlive(int i) { return alive[i]; }

    /** Rectángulo del obstáculo (coordenadas del mundo). No modificar. */
    public Rectangle rect(int i) { return rects[i]; }

    /** Destello (0..1) del último golpe recibido. */
    public float flash(int i) { return flash[i]; }

    /** true si se puede romper. */
    public boolean isDestructible(int i) { return world.obstacleDurability(i) > 0f; }

    /** Vida restante 0..1 (1 si es indestructible). */
    public float healthRatio(int i) {
        float max = world.obstacleDurability(i);
        return max <= 0f ? 1f : MathUtils.clamp(hp[i] / max, 0f, 1f);
    }

    /** ¿El punto está dentro de algún obstáculo que siga en pie? */
    public boolean blocks(float x, float y) {
        for (int i = 0; i < rects.length; i++) {
            if (alive[i] && rects[i].contains(x, y)) return true;
        }
        return false;
    }

    /**
     * Golpea el obstáculo con {@code power} (la masa del proyectil, o la fuerza de una explosión).
     * Devuelve true si ESTE golpe lo destruyó. Los indestructibles solo destellan.
     */
    public boolean damageObstacle(int i, float power) {
        if (!alive[i]) return false;
        flash[i] = 1f;
        if (!isDestructible(i)) return false;
        hp[i] -= power;
        if (hp[i] <= 0f) {
            hp[i] = 0f;
            alive[i] = false;
            return true;
        }
        return false;
    }

    /** Distancia desde un punto al obstáculo (0 si está dentro). */
    public float distanceToObstacle(int i, float px, float py) {
        Rectangle r = rects[i];
        float dx = Math.max(Math.max(r.x - px, 0f), px - (r.x + r.width));
        float dy = Math.max(Math.max(r.y - py, 0f), py - (r.y + r.height));
        return (float) Math.sqrt(dx * dx + dy * dy);
    }
}
