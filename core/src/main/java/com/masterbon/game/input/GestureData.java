package com.masterbon.game.input;

/**
 * Contrato de datos entre la fuente de control (touch hoy, ML Kit mañana) y el juego.
 * Es inmutable, por lo que se puede pasar entre hilos sin riesgos.
 *
 * <ul>
 *   <li>{@code aiming}: el jugador está preparando el lanzamiento (arrastrando / brazo atrás).</li>
 *   <li>{@code launch}: evento de UN solo frame: el jugador acaba de lanzar.</li>
 *   <li>{@code force}: 0..1 (distancia de arrastre hoy; velocidad del brazo con ML Kit).</li>
 *   <li>{@code dirX, dirY}: dirección normalizada del lanzamiento, con Y positiva hacia arriba.</li>
 * </ul>
 */
public final class GestureData {
    public static final GestureData IDLE = new GestureData(false, false, 0f, 0f, 0f);

    public final boolean aiming;
    public final boolean launch;
    public final float force;
    public final float dirX;
    public final float dirY;

    private GestureData(boolean aiming, boolean launch, float force, float dirX, float dirY) {
        this.aiming = aiming;
        this.launch = launch;
        this.force = force;
        this.dirX = dirX;
        this.dirY = dirY;
    }

    public static GestureData ofAim(float dirX, float dirY, float force) {
        return build(true, false, dirX, dirY, force);
    }

    public static GestureData ofLaunch(float dirX, float dirY, float force) {
        return build(false, true, dirX, dirY, force);
    }

    /** true si trae una dirección válida (apuntando o lanzando). */
    public boolean hasAim() {
        return aiming || launch;
    }

    private static GestureData build(boolean aiming, boolean launch, float dx, float dy, float force) {
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1e-4f) return IDLE;
        float f = force < 0f ? 0f : (force > 1f ? 1f : force);
        return new GestureData(aiming, launch, f, dx / len, dy / len);
    }
}
