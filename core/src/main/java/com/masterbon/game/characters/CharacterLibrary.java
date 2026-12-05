package com.masterbon.game.characters;

/** Resultado de cargar assets/personajes/: los personajes válidos y los errores de los que fallaron. */
public final class CharacterLibrary {
    private final CharacterDef[] characters;
    private final String[] errors;

    CharacterLibrary(CharacterDef[] characters, String[] errors) {
        this.characters = characters;
        this.errors = errors;
    }

    public int size() { return characters.length; }

    public CharacterDef get(int index) { return characters[index]; }

    /** Copia de la lista de personajes (no usar dentro de render). */
    public CharacterDef[] all() { return characters.clone(); }

    /** Un mensaje por cada personaje que no se pudo cargar (en español, listo para mostrar). */
    public String[] errors() { return errors.clone(); }

    public boolean hasErrors() { return errors.length > 0; }
}
