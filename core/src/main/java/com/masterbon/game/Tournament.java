package com.masterbon.game;

import com.masterbon.game.characters.CharacterDef;
import com.masterbon.game.world.WorldDef;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Torneo contra la CPU, SIN OpenGL (se puede probar con JUnit): eliges personaje y enfrentas una escalera de rivales.
 * Un solo combate por ronda y eliminación directa: si ganas pasas a la siguiente; si pierdes, quedas eliminado.
 * <ul>
 *   <li>Rivales: todos los demás personajes, mezclados y ordenados de menos a más vida (el más duro, al final).
 *       Si hay pocos personajes se repiten hasta tener al menos {@link #MIN_ROUNDS} rondas.</li>
 *   <li>Mundo: cambia en cada ronda (Pradera -> Cañón -> Volcán -> ...), empezando por el elegido en el menú.</li>
 *   <li>Dificultad de la CPU: sube con las rondas (empieza con más error de puntería y aprende más despacio).</li>
 * </ul>
 */
public final class Tournament {
    public static final int MIN_ROUNDS = 3;
    public static final int MAX_ROUNDS = 5;

    private final CharacterDef player;
    private final CharacterDef[] all;
    private final int firstWorld;
    private final CharacterDef[] opponents;
    private int round;              // 0 = primera ronda
    private boolean eliminated;
    private boolean champion;

    public Tournament(CharacterDef player, CharacterDef[] all, int firstWorld) {
        this.player = player;
        this.all = all.clone();
        this.firstWorld = firstWorld;

        List<CharacterDef> others = new ArrayList<CharacterDef>();
        for (CharacterDef d : all) if (d != player) others.add(d);
        if (others.isEmpty()) others.add(player);                  // un solo personaje: duelos espejo
        Collections.shuffle(others);
        Collections.sort(others, new Comparator<CharacterDef>() {   // estable: los empates conservan el orden al azar
            @Override public int compare(CharacterDef a, CharacterDef b) { return a.maxHp - b.maxHp; }
        });
        int rounds = Math.min(MAX_ROUNDS, Math.max(MIN_ROUNDS, others.size()));
        opponents = new CharacterDef[rounds];
        for (int i = 0; i < rounds; i++) opponents[i] = others.get(i % others.size());
    }

    public CharacterDef player() { return player; }

    /** Rival de la ronda actual. */
    public CharacterDef opponent() { return opponents[round]; }

    public int rounds() { return opponents.length; }

    /** Ronda actual contando desde 1 (para mostrar). */
    public int roundNumber() { return round + 1; }

    public boolean isLastRound() { return round == opponents.length - 1; }

    public boolean isEliminated() { return eliminated; }

    public boolean isChampion() { return champion; }

    public boolean isOver() { return eliminated || champion; }

    /** Mundo de la ronda actual. */
    public WorldDef world() {
        return WorldDef.ALL[(firstWorld + round) % WorldDef.ALL.length];
    }

    /** Error de puntería inicial de la CPU (1 = como en una partida normal; menos = más certera desde el primer tiro). */
    public float cpuStartScale() { return lerp(1f, 0.5f, progress()); }

    /** Error mínimo al que llega la CPU cuando "aprende" tras fallar. */
    public float cpuMinScale() { return lerp(0.12f, 0.05f, progress()); }

    /** Anota el resultado del combate actual. Si ganó y quedan rondas, pasa a la siguiente. */
    public void recordResult(boolean playerWon) {
        if (isOver()) return;
        if (!playerWon) {
            eliminated = true;
        } else if (isLastRound()) {
            champion = true;
        } else {
            round++;
        }
    }

    /** Torneo nuevo con el mismo personaje (rivales mezclados otra vez). */
    public Tournament restart() { return new Tournament(player, all, firstWorld); }

    private float progress() {
        return opponents.length <= 1 ? 1f : round / (float) (opponents.length - 1);
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
}
