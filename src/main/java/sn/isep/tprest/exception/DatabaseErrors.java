package sn.isep.tprest.exception;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import sn.isep.tprest.entity.User;

import java.sql.SQLException;
import java.util.Locale;

/**
 * Identifie précisément une violation de la contrainte d'unicité de l'email,
 * pour ne pas transformer toutes les erreurs de base en conflit d'email.
 * Critères : nom de contrainte fourni par Hibernate, ou SQLSTATE 23505 (unique_violation)
 * dont le message PostgreSQL cite la contrainte uk_users_email.
 */
public final class DatabaseErrors {

    private static final String UNIQUE_VIOLATION = "23505";

    private DatabaseErrors() {
    }

    public static boolean isEmailUniqueViolation(DataIntegrityViolationException ex) {
        Throwable cause = ex;
        while (cause != null) {
            if (cause instanceof ConstraintViolationException cve && cve.getConstraintName() != null
                    && matches(cve.getConstraintName())) {
                return true;
            }
            if (cause instanceof SQLException sql && UNIQUE_VIOLATION.equals(sql.getSQLState())
                    && sql.getMessage() != null && matches(sql.getMessage())) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }

    private static boolean matches(String text) {
        return text.toLowerCase(Locale.ROOT).contains(User.EMAIL_UNIQUE_CONSTRAINT);
    }
}
