package sn.isep.tprest.exception;

/** Email inconnu ou mauvais mot de passe : même message générique, 401. */
public class InvalidCredentialsException extends RuntimeException {

    public static final String MESSAGE = "Email ou mot de passe incorrect";

    public InvalidCredentialsException() {
        super(MESSAGE);
    }
}
