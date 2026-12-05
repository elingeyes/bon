package com.masterbon.game.input;

/**
 * Convierte la posición del brazo (hombro, codo, muñeca) en {@link GestureData}. Java puro: no sabe nada de
 * Android ni de ML Kit, así que se puede probar en cualquier PC.
 *
 * <h3>El gesto (como el tirachinas táctil, pero con la mano en el aire)</h3>
 * <ol>
 *   <li><b>Levanta la mano</b> (basta con ponerla a la altura del hombro) y mantenla casi quieta 0,2 s: ahí queda fijado el "ancla".</li>
 *   <li><b>Apunta:</b> aleja la mano del ancla. Se lanza en sentido contrario al desplazamiento
 *       (igual que arrastrar hacia atrás con el dedo). La distancia define la fuerza.</li>
 *   <li><b>Lanza:</b> o bien quédate quieta ~0,9 s con la mano estirada (lanza sola), o bien devuelve la mano
 *       hacia el ancla, sin necesidad de que sea muy rápido.</li>
 *   <li><b>Cancela:</b> baja la mano por debajo del hombro.</li>
 * </ol>
 *
 * <p>Todas las medidas se normalizan con el largo del brazo, así no importa qué tan lejos estés de la cámara.</p>
 *
 * <p>Unidades de entrada: las tres posiciones deben venir en la MISMA escala en x e y (por ejemplo, píxeles de la
 * imagen ya enderezada). El eje Y de imagen crece hacia abajo; aquí se invierte internamente.</p>
 */
public final class ArmGestureTracker {
    // ---- parámetros ajustables (todo en "largos de brazo" salvo que se indique) ----
    /** La mano cuenta como "levantada" si está al menos esto POR ENCIMA del hombro. */
    static final float RAISE_ABOVE_SHOULDER = -0.15f;
    /** Ya apuntando, el gesto solo se cancela si la mano baja más que esto POR DEBAJO del hombro (histéresis). */
    static final float CANCEL_BELOW_SHOULDER = -1.00f;
    /** Mientras no se mueva más que esto, la mano se considera quieta (para fijar el ancla). */
    static final float STEADY_RADIUS = 0.30f;
    static final long STEADY_MS = 200;
    /** Desplazamiento mínimo para empezar a apuntar y el que equivale a fuerza 1. */
    static final float MIN_PULL = 0.06f;
    static final float MAX_PULL = 0.35f;
    /** Para lanzar: la mano vuelve hacia el ancla a más de esta velocidad (largos de brazo por segundo)... */
    static final float RELEASE_SPEED = 0.7f;
    /** ...O, sin importar los fps de la cámara: en los últimos {@link #HISTORY_MS} la mano recorrió al menos esta
     *  fracción del camino de vuelta al ancla (el estiramiento actual es menor que esta fracción del máximo). */
    static final float RELEASE_RETURN_FRACTION = 0.75f;
    /** ...habiendo llegado a estirar al menos esto en los últimos {@link #HISTORY_MS}. */
    static final float MIN_LAUNCH_PULL = 0.10f;
    static final long HISTORY_MS = 400;
    /** Sin ver a la persona más de este tiempo, se cancela todo. */
    static final long LOST_MS = 700;
    /** Tras lanzar, ignora el gesto este tiempo y exige bajar la mano antes de volver a empezar. */
    static final long LOCKOUT_MS = 600;
    /** Lanzar sin movimiento rápido: con la mano estirada, quédate quieta este tiempo y se lanza sola. */
    static final boolean DWELL_LAUNCH = true;
    static final long DWELL_MS = 900;
    /** Cuánto puede moverse la mano (en largos de brazo) y seguir contando como "quieta". */
    static final float DWELL_RADIUS = 0.07f;
    private static final float WRIST_SMOOTHING = 0.5f;  // 0..1, más alto = más reactivo, menos suave
    private static final float ARM_SMOOTHING = 0.10f;
    private static final float MIN_ARM_LENGTH = 1e-3f;

    private enum State { IDLE, RAISED, AIMING }

    private static final int RING = 16;

    private final boolean mirror;
    private State state = State.IDLE;

    private float armLen;          // largo del brazo, suavizado (0 = aún sin medir)
    private float wx, wy;          // muñeca suavizada (X espejo si procede, Y hacia arriba)
    private boolean haveWrist;
    private long lastValidMs;
    private long lastMs;

    private float anchorX, anchorY;
    private long steadySince;

    // historial reciente de apuntado, para lanzar con la mejor lectura y no con la del último frame (ya movido)
    private final long[] ringT = new long[RING];
    private final float[] ringDx = new float[RING];
    private final float[] ringDy = new float[RING];
    private final float[] ringLen = new float[RING];
    private int ringCount, ringHead;
    private float prevLen;
    private long prevLenMs;

    private long dwellSince;
    private float dwellX, dwellY;

    private long lockoutUntil;
    private boolean requireLower;

    /** @param mirror true para la cámara frontal: la imagen se voltea para que se comporte como un espejo. */
    public ArmGestureTracker(boolean mirror) {
        this.mirror = mirror;
    }

    public void reset() {
        state = State.IDLE;
        haveWrist = false;
        ringCount = 0;
        ringHead = 0;
        requireLower = false;
        lockoutUntil = 0;
    }

    /** Estado legible para mostrar ayudas en pantalla (0 = nada, 1 = mano levantada, 2 = apuntando). */
    public int getStage() {
        return state.ordinal();
    }

    /**
     * Procesa un frame.
     *
     * @param timeMs reloj monótono en milisegundos
     * @param valid  false si no se detectó el brazo con confianza suficiente
     */
    public GestureData update(long timeMs, boolean valid, float shoulderX, float shoulderY,
                              float elbowX, float elbowY, float wristX, float wristY) {
        lastMs = timeMs;
        if (!valid) {
            if (timeMs - lastValidMs > LOST_MS && state != State.IDLE) cancel();
            return GestureData.IDLE;
        }
        lastValidMs = timeMs;

        // Pasa a un sistema "como espejo, Y hacia arriba".
        float sx = mirror ? -shoulderX : shoulderX, sy = -shoulderY;
        float ex = mirror ? -elbowX : elbowX, ey = -elbowY;
        float rx = mirror ? -wristX : wristX, ry = -wristY;

        // Largo del brazo suavizado. Se ignoran lecturas absurdas (brazo "de largo 0").
        float measured = dist(sx, sy, ex, ey) + dist(ex, ey, rx, ry);
        if (measured < MIN_ARM_LENGTH) return GestureData.IDLE;
        armLen = armLen == 0f ? measured : armLen + (measured - armLen) * ARM_SMOOTHING;
        // El brazo de frente a la cámara se ve más corto: la medida sube rápido y baja despacio.
        armLen = Math.max(armLen, measured * 0.9f);

        if (!haveWrist) {
            wx = rx;
            wy = ry;
            haveWrist = true;
        } else {
            wx += (rx - wx) * WRIST_SMOOTHING;
            wy += (ry - wy) * WRIST_SMOOTHING;
        }

        float rel = (wy - sy) / armLen;                 // altura de la mano sobre el hombro, en largos de brazo
        boolean raised = rel > RAISE_ABOVE_SHOULDER;
        boolean keepAiming = rel > CANCEL_BELOW_SHOULDER;

        if (state == State.IDLE && timeMs < lockoutUntil) return GestureData.IDLE;
        if (requireLower) {
            if (raised) return GestureData.IDLE;
            requireLower = false;
        }

        switch (state) {
            case IDLE:
                if (raised) {
                    state = State.RAISED;
                    anchorX = wx;
                    anchorY = wy;
                    steadySince = timeMs;
                }
                return GestureData.IDLE;

            case RAISED:
                if (!raised) {
                    state = State.IDLE;
                    return GestureData.IDLE;
                }
                if (dist(wx, wy, anchorX, anchorY) > STEADY_RADIUS * armLen) {
                    anchorX = wx;           // se movió: el ancla se reinicia aquí
                    anchorY = wy;
                    steadySince = timeMs;
                } else if (timeMs - steadySince >= STEADY_MS) {
                    state = State.AIMING;
                    ringCount = 0;
                    ringHead = 0;
                    prevLen = 0f;
                    prevLenMs = timeMs;
                    dwellSince = 0;
                }
                return GestureData.IDLE;

            default: // AIMING
                return aiming(timeMs, keepAiming);
        }
    }

    private GestureData aiming(long t, boolean keepAiming) {
        if (!keepAiming) {
            cancel();
            return GestureData.IDLE;
        }
        float dx = anchorX - wx;   // se lanza en sentido contrario al desplazamiento
        float dy = anchorY - wy;
        float len = (float) Math.sqrt(dx * dx + dy * dy) / armLen;

        push(t, dx, dy, len);

        // ¿Soltó? La mano vuelve hacia el ancla rápido, tras haber estirado lo suficiente.
        float dtSec = Math.max(1e-3f, (t - prevLenMs) / 1000f);
        float returnSpeed = prevLen > 0f ? (prevLen - len) / dtSec : 0f;
        prevLen = len;
        prevLenMs = t;
        int best = bestIndexSince(t - HISTORY_MS);
        boolean fastReturn = returnSpeed > RELEASE_SPEED;
        boolean returnedEnough = best >= 0 && len < ringLen[best] * RELEASE_RETURN_FRACTION;
        if (fastReturn || returnedEnough) {
            if (best >= 0 && ringLen[best] >= MIN_LAUNCH_PULL) {
                float f = force(ringLen[best]);
                GestureData launch = GestureData.ofLaunch(ringDx[best], ringDy[best], f);
                state = State.IDLE;
                lockoutUntil = t + LOCKOUT_MS;
                requireLower = true;
                ringCount = 0;
                return launch;
            }
        }
        if (len < MIN_PULL) {
            dwellSince = 0;
            return GestureData.IDLE;
        }

        // Lanzar quedándose quieto: más fácil que un movimiento rápido de la mano.
        if (DWELL_LAUNCH && len >= MIN_LAUNCH_PULL) {
            if (dwellSince == 0 || dist(wx, wy, dwellX, dwellY) > DWELL_RADIUS * armLen) {
                dwellSince = t;
                dwellX = wx;
                dwellY = wy;
            } else if (t - dwellSince >= DWELL_MS) {
                GestureData launch = GestureData.ofLaunch(dx, dy, force(len));
                state = State.IDLE;
                lockoutUntil = t + LOCKOUT_MS;
                requireLower = true;
                ringCount = 0;
                dwellSince = 0;
                return launch;
            }
        } else {
            dwellSince = 0;
        }
        return GestureData.ofAim(dx, dy, force(len));
    }

    private void cancel() {
        state = State.IDLE;
        ringCount = 0;
        dwellSince = 0;
    }

    private static float force(float len) {
        float f = len / MAX_PULL;
        return f < 0f ? 0f : (f > 1f ? 1f : f);
    }

    private void push(long t, float dx, float dy, float len) {
        ringT[ringHead] = t;
        ringDx[ringHead] = dx;
        ringDy[ringHead] = dy;
        ringLen[ringHead] = len;
        ringHead = (ringHead + 1) % RING;
        if (ringCount < RING) ringCount++;
    }

    /** Índice de la lectura con más estiramiento desde {@code sinceMs}, o -1. */
    private int bestIndexSince(long sinceMs) {
        int best = -1;
        for (int i = 0; i < ringCount; i++) {
            int idx = (ringHead - 1 - i + RING * 2) % RING;
            if (ringT[idx] < sinceMs) break;
            if (best < 0 || ringLen[idx] > ringLen[best]) best = idx;
        }
        return best;
    }

    private static float dist(float ax, float ay, float bx, float by) {
        float dx = ax - bx;
        float dy = ay - by;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }
}
