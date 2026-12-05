package com.masterbon.game.characters;

/**
 * Estados de animación de un combatiente. Cada estado puede tener su propia tira de fotogramas
 * (clave del JSON entre paréntesis). Solo {@link #IDLE} es obligatorio: si un personaje no define
 * otro estado, {@code Fighter} usa la animación de quieto (y algunos efectos procedurales).
 */
public enum AnimState {
    /** Reposo (obligatorio). Se repite en bucle. */
    IDLE("quieto", true, true),
    /** Cargando / apuntando: se queda en el último fotograma mientras el jugador apunta. */
    AIM("apuntar", false, false),
    /** Disparo: se reproduce una vez y vuelve a reposo. */
    THROW("lanzar", false, false),
    /** Daño recibido: se reproduce una vez y vuelve a reposo. */
    HURT("golpeado", false, false),
    /** Derrota (K.O.): se reproduce una vez mientras el cuerpo sale volando y se queda en el último fotograma. */
    KO("derrota", false, false),
    /** Victoria: se repite en bucle hasta la revancha. */
    WIN("victoria", true, true);

    /** Nombre de la clave en personaje.json (y nombre de archivo por defecto: clave + ".png"). */
    public final String key;
    /** Si por defecto la animación se repite en bucle. */
    public final boolean defaultLoop;
    /** Si por defecto se mezclan (fundido) los fotogramas consecutivos para un movimiento más suave. */
    public final boolean defaultInterpolate;

    AnimState(String key, boolean defaultLoop, boolean defaultInterpolate) {
        this.key = key;
        this.defaultLoop = defaultLoop;
        this.defaultInterpolate = defaultInterpolate;
    }

    public static final AnimState[] VALUES = values();
}
