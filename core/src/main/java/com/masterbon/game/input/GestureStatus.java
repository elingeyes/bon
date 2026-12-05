package com.masterbon.game.input;

/**
 * Estado del control por cámara, para mostrarlo en pantalla y saber POR QUÉ no responde
 * (sin permiso, no te ve, esperando que levantes la mano...). Lo escribe el módulo Android desde el hilo de la
 * cámara y lo lee el juego al dibujar; por eso es volatile. En escritorio se queda en OFF y no se muestra nada.
 */
public final class GestureStatus {
    public static final int OFF = 0;
    public static final int DENIED = 1;
    public static final int STARTING = 2;
    public static final int NO_PERSON = 3;
    public static final int RAISE_HAND = 4;
    public static final int HOLD_STILL = 5;
    public static final int AIMING = 6;
    public static final int ERROR = 7;

    private static final String[] TEXT = {
            "",
            "Cámara: sin permiso (Ajustes > Apps > MasterBon > Permisos)",
            "Cámara: iniciando...",
            "Cámara: no te veo (muestra torso y un brazo completo)",
            "Cámara: te veo. Levanta la mano sobre el hombro",
            "Cámara: mantén la mano quieta...",
            "Cámara: apuntando. Vuelve la mano rápido para lanzar",
            "Cámara: error al iniciar (mira el Logcat, etiqueta PoseGesture)"};

    private static volatile int status = OFF;

    private GestureStatus() {}

    public static void set(int newStatus) { status = newStatus; }

    public static int get() { return status; }

    /** Texto para mostrar, o cadena vacía si no hay control por cámara. */
    public static String text() { return TEXT[status]; }
}
