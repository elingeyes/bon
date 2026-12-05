package com.masterbon.game.characters;

/**
 * Habilidad especial de un personaje (el "ataque especial"). Cada tipo se resuelve en GameScreen;
 * los números (radio, daño, turnos...) vienen de {@link AbilityDef}, o sea del JSON del personaje.
 */
public enum AbilityType {
    /** Sin habilidad. */
    NONE("ninguna", "Ninguna"),
    /** Los cabezazos hacen más daño (bono extra al multiplicador de la cabeza). */
    PRECISION("precision", "Precisión"),
    /** Cada proyectil de la misma ráfaga que acierta potencia al siguiente (combo). */
    BURST("rafaga", "Ráfaga"),
    /** Si el proyectil cae al suelo cerca del rival, la sacudida le hace daño (con caída por distancia). */
    QUAKE("temblor", "Temblor"),
    /** Al impactar o caer explota: daño en área con caída por distancia; también rompe rocas cercanas. */
    EXPLOSIVE("explosivo", "Explosión"),
    /** Al acertar (o romperse el frasco cerca) deja veneno: daño al inicio de los siguientes turnos del rival. */
    POISON("veneno", "Veneno");

    /** Nombre en personaje.json. */
    public final String key;
    /** Nombre para mostrar en el menú. */
    public final String label;

    AbilityType(String key, String label) {
        this.key = key;
        this.label = label;
    }

    /** null si el nombre no existe. */
    public static AbilityType fromKey(String key) {
        if (key == null) return null;
        for (AbilityType t : values()) if (t.key.equals(key)) return t;
        return null;
    }
}
