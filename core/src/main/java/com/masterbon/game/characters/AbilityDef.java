package com.masterbon.game.characters;

/**
 * Parámetros (inmutables) de la habilidad de un personaje. Los campos que no aplican a un tipo se ignoran:
 * <ul>
 *   <li>PRECISION: {@code headBonus} (se SUMA al multiplicador de cabeza; 0.3 = x1.75 -> x2.05).</li>
 *   <li>BURST: {@code comboBonus} (cada acierto previo del mismo disparo añade este porcentaje, 0.15 = +15%).</li>
 *   <li>QUAKE / EXPLOSIVE: {@code radius} (metros) y {@code damage} (daño máximo, en el centro).</li>
 *   <li>POISON: {@code damage} por turno, {@code turns} y {@code radius} (cuánto de cerca debe romperse el frasco).</li>
 * </ul>
 */
public final class AbilityDef {
    public static final AbilityDef NONE = new AbilityDef(AbilityType.NONE, 0f, 0, 0, 0f, 0f);

    public final AbilityType type;
    public final float radius;
    public final int damage;
    public final int turns;
    public final float headBonus;
    public final float comboBonus;

    public AbilityDef(AbilityType type, float radius, int damage, int turns, float headBonus, float comboBonus) {
        if (type == null) throw new IllegalArgumentException("type nulo");
        this.type = type;
        this.radius = radius;
        this.damage = damage;
        this.turns = turns;
        this.headBonus = headBonus;
        this.comboBonus = comboBonus;
    }

    /** Texto corto para las tarjetas del menú ("Veneno 5 x3", "Explosión 9"). */
    public String summary() {
        switch (type) {
            case POISON: return type.label + " " + damage + "x" + turns;
            case QUAKE:
            case EXPLOSIVE: return type.label + " " + damage;
            case PRECISION: return type.label + " +" + Math.round(headBonus * 100f) + "%";
            case BURST: return type.label + " +" + Math.round(comboBonus * 100f) + "%";
            default: return type.label;
        }
    }
}
