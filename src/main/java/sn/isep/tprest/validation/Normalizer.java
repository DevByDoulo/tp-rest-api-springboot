package sn.isep.tprest.validation;

import java.util.Locale;

/** Normalisation des entrées, appliquée AVANT la validation et le stockage. */
public final class Normalizer {

    private Normalizer() {
    }

    /** Supprime les espaces aux extrémités (null reste null). */
    public static String trim(String value) {
        return value == null ? null : value.strip();
    }

    /** Supprime les espaces aux extrémités et passe en minuscules indépendamment de la langue du système. */
    public static String email(String value) {
        return value == null ? null : value.strip().toLowerCase(Locale.ROOT);
    }
}
