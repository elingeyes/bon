package com.masterbon.game.world;

/**
 * Matemática del viento, en Java puro. El viento es una aceleración horizontal con ráfagas:
 *
 * <pre>   a(t) = A * (1 + g * sin(w t + phi))</pre>
 *
 * Tiene solución exacta (se integra a mano), así el proyectil sigue siendo analítico: no depende
 * del framerate y la CPU / la vista previa calculan exactamente la misma trayectoria que el vuelo real.
 *
 * <pre>
 *   v(t) = A t + (A g / w) (cos phi - cos(w t + phi))
 *   x(t) = A t^2 / 2 + (A g / w) (t cos phi - (sin(w t + phi) - sin phi) / w)
 * </pre>
 */
public final class WindMath {
    private WindMath() {}

    /** Menor frecuencia de ráfaga admitida (evita dividir entre ~0). */
    public static final float MIN_OMEGA = 0.2f;

    /** Velocidad horizontal ganada por el viento entre 0 y t. */
    public static float velocity(float t, float accel, float gust, float omega, float phase) {
        float v = accel * t;
        if (gust == 0f || omega < MIN_OMEGA) return v;
        return v + (accel * gust / omega) * ((float) Math.cos(phase) - (float) Math.cos(omega * t + phase));
    }

    /** Desplazamiento horizontal causado por el viento entre 0 y t. */
    public static float displacement(float t, float accel, float gust, float omega, float phase) {
        float x = 0.5f * accel * t * t;
        if (gust == 0f || omega < MIN_OMEGA) return x;
        float k = accel * gust / omega;
        return x + k * (t * (float) Math.cos(phase)
                - ((float) Math.sin(omega * t + phase) - (float) Math.sin(phase)) / omega);
    }

    /** Aceleración instantánea (para dibujar el viento "en vivo"). */
    public static float acceleration(float t, float accel, float gust, float omega, float phase) {
        if (gust == 0f) return accel;
        return accel * (1f + gust * (float) Math.sin(omega * t + phase));
    }
}
