package sn.isep.tprest.entity;

/** Rôles applicatifs. Stockés en base par leur libellé (EnumType.STRING). */
public enum Role {
    USER,
    ADMIN;

    /** Autorité Spring Security correspondante (préfixe ROLE_ attendu par hasRole). */
    public String authority() {
        return "ROLE_" + name();
    }
}
