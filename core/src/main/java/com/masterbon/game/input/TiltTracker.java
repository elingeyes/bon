package com.masterbon.game.input;

/**
 * Lógica del control por inclinación. Java puro (sin libGDX ni Android), igual que ArmGestureTracker.
 *
 * <pre>
 *   APUNTAR  : gira el móvil como un volante (con el móvil en horizontal).
 *              Nivelado = 45°. El lado que mira al rival sube = tiro más alto; baja = tiro más bajo.
 *              Con ±30° de giro se cubre todo el rango (10°..80°).
 *   CARGAR   : mantén un dedo pulsado en cualquier parte; la fuerza sube de MIN_FORCE a 1 en CHARGE_SECONDS.
 *              Mientras tanto puedes seguir afinando el ángulo con la inclinación.
 *   LANZAR   : suelta el dedo. Un toque más corto que MIN_HOLD_SECONDS se ignora (evita tiros por error).
 * </pre>
 *
 * Los ejes del acelerómetro NO giran con la pantalla, por eso {@link #update} recibe la rotación de la
 * pantalla y reubica los ejes. Se usa solo la gravedad dentro del plano de la pantalla, así que da igual
 * cuánto se incline el móvil hacia atrás o hacia delante.
 *
 * Uso: llamar a {@link #update} UNA vez por frame; {@link #press}, {@link #release} y {@link #cancel}
 * desde los eventos táctiles; {@link #setFacing} con el lado al que mira quien dispara.
 */
public final class TiltTracker {
    /** Ángulo de lanzamiento con el móvil nivelado. */
    public static final float NEUTRAL_ANGLE_DEG = 45f;
    public static final float MIN_ANGLE_DEG = 10f;
    public static final float MAX_ANGLE_DEG = 80f;
    /** Giro del móvil (a cada lado del nivel) que equivale a recorrer todo el rango de ángulos. */
    public static final float TILT_RANGE_DEG = 30f;

    /** Fuerza al empezar a cargar, y tiempo que tarda en llegar a 1. */
    public static final float MIN_FORCE = 0.25f;
    public static final float CHARGE_SECONDS = 1.5f;
    /** Un toque más corto que esto no lanza. */
    public static final float MIN_HOLD_SECONDS = 0.15f;

    /** Suavizado del sensor (constante de tiempo). Más alto = más estable pero más lento. */
    private static final float SMOOTHING_SECONDS = 0.06f;
    /** Al soltar se usa el ángulo de hace este tiempo, para que el golpe del dedo al soltar no lo mueva. */
    private static final float RELEASE_LOOKBACK_SECONDS = 0.10f;
    /** Gravedad mínima (m/s²) dentro del plano de la pantalla para fiarse del ángulo (móvil casi plano = ruido). */
    private static final float MIN_IN_PLANE_ACCEL = 2.5f;
    private static final int HISTORY = 24;

    private final float[] histTime = new float[HISTORY];
    private final float[] histRoll = new float[HISTORY];
    private int histCount;
    private int histNext;
    private float clock;

    /** Giro suavizado en grados: 0 = nivelado, positivo = lado derecho de la pantalla arriba. */
    private float roll;
    private boolean haveRoll;

    private int facing = 1;
    private boolean holding;
    private boolean releasePending;
    private float heldTime;

    /** Lado al que mira quien dispara (+1 derecha, -1 izquierda). Si cambia (cambio de turno) se cancela la pulsación. */
    public void setFacing(int newFacing) {
        int f = newFacing < 0 ? -1 : 1;
        if (f != facing) {
            facing = f;
            cancel();
        }
    }

    /** El dedo toca la pantalla: empieza a cargar. */
    public void press() {
        if (holding) return;
        holding = true;
        releasePending = false;
        heldTime = 0f;
    }

    /** El dedo se levanta: el lanzamiento se entrega en el siguiente {@link #update}. */
    public void release() {
        if (holding) releasePending = true;
    }

    /** Descarta la pulsación actual sin lanzar. */
    public void cancel() {
        holding = false;
        releasePending = false;
        heldTime = 0f;
    }

    /** Vuelve al estado inicial (al cambiar de modo de control). */
    public void reset() {
        cancel();
        histCount = 0;
        histNext = 0;
        haveRoll = false;
    }

    public boolean isHolding() {
        return holding;
    }

    /**
     * @param dt             segundos desde el frame anterior
     * @param accX,accY,accZ acelerómetro en m/s², en el sistema de ejes del dispositivo en su orientación natural
     *                       (es lo que devuelve Gdx.input.getAccelerometerX/Y/Z)
     * @param screenRotation rotación de la pantalla respecto a la natural: 0, 90, 180 o 270 (Gdx.input.getRotation())
     * @return IDLE si no hay pulsación; ofAim mientras se carga; ofLaunch (UNA sola vez) al soltar
     */
    public GestureData update(float dt, float accX, float accY, float accZ, int screenRotation) {
        clock += dt;
        readRoll(dt, accX, accY, screenRotation);
        record();

        if (!holding) return GestureData.IDLE;
        heldTime += dt;

        if (releasePending) {
            boolean longEnough = heldTime >= MIN_HOLD_SECONDS;
            float launchRoll = rollAt(clock - RELEASE_LOOKBACK_SECONDS);
            float force = currentForce();
            cancel();
            if (!longEnough) return GestureData.IDLE;
            return build(launchRoll, force, true);
        }
        return build(roll, currentForce(), false);
    }

    // ------------------------------------------------------------------ cálculos

    /** Ángulo de lanzamiento (grados, 10..80) para un giro dado del móvil y un lado al que se mira. */
    public static float angleFor(float rollDeg, int facing) {
        float gain = (NEUTRAL_ANGLE_DEG - MIN_ANGLE_DEG) / TILT_RANGE_DEG;
        float angle = NEUTRAL_ANGLE_DEG + (facing < 0 ? -1f : 1f) * rollDeg * gain;
        return Math.max(MIN_ANGLE_DEG, Math.min(MAX_ANGLE_DEG, angle));
    }

    private float currentForce() {
        float t = Math.min(1f, heldTime / CHARGE_SECONDS);
        return MIN_FORCE + (1f - MIN_FORCE) * t;
    }

    private GestureData build(float rollDeg, float force, boolean launch) {
        float rad = (float) Math.toRadians(angleFor(rollDeg, facing));
        float dirX = facing * (float) Math.cos(rad);
        float dirY = (float) Math.sin(rad);
        return launch ? GestureData.ofLaunch(dirX, dirY, force) : GestureData.ofAim(dirX, dirY, force);
    }

    private void readRoll(float dt, float accX, float accY, int screenRotation) {
        // Reubica los ejes del dispositivo (orientación natural) en los de la pantalla actual:
        // sx = hacia la derecha de la pantalla, sy = hacia arriba de la pantalla.
        float sx;
        float sy;
        switch (normalizeRotation(screenRotation)) {
            case 90:  sx = -accY; sy = accX;  break;
            case 180: sx = -accX; sy = -accY; break;
            case 270: sx = accY;  sy = -accX; break;
            default:  sx = accX;  sy = accY;  break;
        }
        if (sx * sx + sy * sy < MIN_IN_PLANE_ACCEL * MIN_IN_PLANE_ACCEL) return; // casi plano: se conserva el último

        // El acelerómetro mide la reacción a la gravedad (apunta hacia arriba). Giro antihorario de la pantalla
        // (lado derecho arriba) => sx > 0.
        float raw = (float) Math.toDegrees(Math.atan2(sx, sy));
        raw = Math.max(-TILT_RANGE_DEG, Math.min(TILT_RANGE_DEG, raw));

        if (!haveRoll) {
            roll = raw;
            haveRoll = true;
        } else {
            float alpha = 1f - (float) Math.exp(-dt / SMOOTHING_SECONDS);
            roll += (raw - roll) * alpha;
        }
    }

    private static int normalizeRotation(int degrees) {
        int d = ((degrees % 360) + 360) % 360;
        return (d / 90) * 90;
    }

    private void record() {
        histTime[histNext] = clock;
        histRoll[histNext] = roll;
        histNext = (histNext + 1) % HISTORY;
        if (histCount < HISTORY) histCount++;
    }

    /** Giro registrado en el instante {@code time} (o el más antiguo guardado si ya no hay datos de entonces). */
    private float rollAt(float time) {
        if (histCount == 0) return roll;
        int index = histNext;
        float value = roll;
        for (int i = 0; i < histCount; i++) {
            index = (index - 1 + HISTORY) % HISTORY;
            value = histRoll[index];
            if (histTime[index] <= time) break;
        }
        return value;
    }
}
