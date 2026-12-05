package com.masterbon.game.entities;

import com.masterbon.game.GameConfig;

/**
 * Fórmulas de daño, en Java puro (sin libGDX), para poder probarlas y equilibrarlas sin abrir el juego.
 *
 * <pre>
 *   daño = base x ZONA x DISTANCIA x POTENCIA x COMBO       (redondeado, mínimo 1, tope por impacto)
 *
 *   ZONA       cabeza 1.75 (+ bono de habilidad) | cuerpo 1.0 | piernas 0.7
 *   DISTANCIA  recorrido del proyectil: 0.90 (corto) ... 1.00 (~11.5 m) ... 1.15 (>= 15 m). Premia las parábolas altas,
 *              que son más difíciles (viento, más tiempo en el aire).
 *   POTENCIA   0.85 (tiro flojo) ... 1.15 (a tope). El efecto se escala con la masa del proyectil:
 *              la roca (masa alta) depende de la fuerza; el kunai (masa baja) pega casi siempre igual.
 *   COMBO      +X% por cada acierto previo de la misma ráfaga (solo si la habilidad es BURST).
 *
 *   TOPE POR IMPACTO  45% de la vida máxima del rival  -> un K.O. necesita al menos 3 golpes.
 *   TOPE POR TURNO    60% de la vida máxima (suma de todo lo de un turno; el veneno no cuenta).
 * </pre>
 */
public final class DamageCalculator {
    private DamageCalculator() {}

    public static float zoneMultiplier(HitZone zone, float headBonus) {
        switch (zone) {
            case HEAD: return GameConfig.HEADSHOT_MULTIPLIER + headBonus;
            case LEGS: return GameConfig.LEGSHOT_MULTIPLIER;
            default: return 1f;
        }
    }

    /** Factor por recorrido (metros recorridos por el proyectil desde que salió hasta el impacto). */
    public static float rangeFactor(float travelMeters) {
        float f = 1f + GameConfig.RANGE_PER_METER * (travelMeters - GameConfig.RANGE_REFERENCE);
        return clamp(f, GameConfig.RANGE_MIN, GameConfig.RANGE_MAX);
    }

    /**
     * Factor por potencia del impacto.
     * @param impactSpeed velocidad (m/s) del proyectil al golpear
     * @param speedMultiplier multiplicador de velocidad del proyectil (para medir "flojo / a tope" respecto a su propia velocidad)
     * @param mass masa del proyectil (1 = flecha)
     */
    public static float powerFactor(float impactSpeed, float speedMultiplier, float mass) {
        float reference = GameConfig.MAX_LAUNCH_SPEED * speedMultiplier * GameConfig.POWER_REFERENCE_FORCE;
        float ratio = impactSpeed / reference;
        float t = clamp((ratio - 0.7f) / 0.6f, 0f, 1f);
        float raw = GameConfig.POWER_MIN + (GameConfig.POWER_MAX - GameConfig.POWER_MIN) * t;
        float sensitivity = clamp(mass, 0.5f, 1.5f);
        return 1f + (raw - 1f) * sensitivity;
    }

    /** Daño de un impacto directo. */
    public static int directHit(int baseDamage, HitZone zone, float headBonus, float comboMultiplier,
                                float travelMeters, float impactSpeed, float speedMultiplier, float mass,
                                int targetMaxHp) {
        float raw = baseDamage
                * zoneMultiplier(zone, headBonus)
                * rangeFactor(travelMeters)
                * powerFactor(impactSpeed, speedMultiplier, mass)
                * comboMultiplier;
        int damage = Math.round(raw);
        return clampInt(damage, 1, hitCap(targetMaxHp));
    }

    /** Daño en área: máximo en el centro, 0 en el borde del radio (caída lineal). 0 si queda fuera. */
    public static int areaDamage(int maxDamage, float distance, float radius) {
        if (radius <= 0f || distance >= radius || maxDamage <= 0) return 0;
        float falloff = 1f - Math.max(0f, distance) / radius;
        return Math.max(1, Math.round(maxDamage * falloff));
    }

    /** Daño máximo de un solo impacto contra un rival con esa vida máxima. */
    public static int hitCap(int targetMaxHp) {
        return Math.max(1, (int) Math.floor(targetMaxHp * GameConfig.MAX_HIT_FRACTION));
    }

    /** Daño máximo acumulado en un turno contra un rival con esa vida máxima. */
    public static int turnCap(int targetMaxHp) {
        return Math.max(1, (int) Math.floor(targetMaxHp * GameConfig.MAX_TURN_FRACTION));
    }

    /** Multiplicador de combo: {@code previousHits} aciertos previos de la misma ráfaga. */
    public static float comboMultiplier(float comboBonus, int previousHits) {
        return 1f + Math.max(0f, comboBonus) * Math.max(0, previousHits);
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static int clampInt(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
