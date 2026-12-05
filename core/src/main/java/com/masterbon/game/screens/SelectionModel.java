package com.masterbon.game.screens;

/**
 * Lógica de la pantalla de selección, SIN OpenGL (por eso se puede probar con JUnit):
 * el Jugador 1 elige, luego el Jugador 2; hay páginas si hay más personajes que huecos.
 * Trabaja con índices de la lista de personajes.
 */
public final class SelectionModel {
    public enum Stage { PLAYER_1, PLAYER_2, DONE }

    public static final int NONE = -1;

    private final int count;
    private final int pageSize;
    private int page;
    private int player1 = NONE;
    private int player2 = NONE;

    public SelectionModel(int count, int pageSize) {
        if (pageSize < 1) throw new IllegalArgumentException("pageSize debe ser >= 1");
        this.count = Math.max(0, count);
        this.pageSize = pageSize;
    }

    public Stage stage() {
        if (player1 == NONE) return Stage.PLAYER_1;
        if (player2 == NONE) return Stage.PLAYER_2;
        return Stage.DONE;
    }

    /** Registra la elección del jugador al que le toca. Índices inválidos o selección completa se ignoran. */
    public boolean pick(int index) {
        if (index < 0 || index >= count) return false;
        switch (stage()) {
            case PLAYER_1: player1 = index; return true;
            case PLAYER_2: player2 = index; return true;
            default: return false;
        }
    }

    /** Deshace la última elección. false si no había nada que deshacer. */
    public boolean back() {
        if (player2 != NONE) { player2 = NONE; return true; }
        if (player1 != NONE) { player1 = NONE; return true; }
        return false;
    }

    public int player1() { return player1; }
    public int player2() { return player2; }

    // ---- páginas ----

    public int pageCount() { return Math.max(1, (count + pageSize - 1) / pageSize); }
    public int page() { return page; }
    public boolean hasPrev() { return page > 0; }
    public boolean hasNext() { return page < pageCount() - 1; }
    public void prevPage() { if (hasPrev()) page--; }
    public void nextPage() { if (hasNext()) page++; }

    /** Índice del primer personaje de la página actual. */
    public int pageStart() { return page * pageSize; }

    /** Cuántos personajes tiene la página actual. */
    public int pageItems() { return Math.max(0, Math.min(pageSize, count - pageStart())); }
}
