package sn.isep.tprest.dto;

/** Règle complémentaire à @Email : un domaine avec au moins un point (ex. example.com). */
final class EmailRules {

    static final String REGEXP = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    private EmailRules() {
    }
}
