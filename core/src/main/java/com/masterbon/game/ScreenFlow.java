package com.masterbon.game;

import com.masterbon.game.characters.CharacterDef;
import com.masterbon.game.world.WorldDef;

/** Navegación entre pantallas. Las pantallas piden cambiar; MasterBonGame decide cómo. */
public interface ScreenFlow {
    /** Menú principal (pantalla de inicio). */
    void showMenu();

    void showCharacterSelect();

    /** @param vsCpu true = el Jugador 2 lo controla la CPU */
    /** Combate de la ronda actual de un torneo contra la CPU (rival y mundo los define el torneo). */
    void startTournamentMatch(Tournament tournament);

    void startMatch(CharacterDef player1, CharacterDef player2, boolean vsCpu, WorldDef world);
}
