package sn.isep.tprest.security;

import sn.isep.tprest.entity.Role;

/** Principal placé dans le SecurityContext (aucune donnée sensible). */
public record AuthenticatedUser(Long id, String email, Role role) {
}
