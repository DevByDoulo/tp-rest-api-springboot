package sn.isep.tprest.bootstrap;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import sn.isep.tprest.dto.CreateUserRequest;
import sn.isep.tprest.dto.UserResponse;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.service.UserService;

import java.util.Comparator;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Profil bootstrap (désactivé par défaut) : crée le premier ADMIN à partir de
 * BOOTSTRAP_ADMIN_NAME / BOOTSTRAP_ADMIN_EMAIL / BOOTSTRAP_ADMIN_PASSWORD.
 * <ul>
 *   <li>mêmes validations (DTO) et même hachage BCrypt (UserService) que les autres créations ;</li>
 *   <li>un ADMIN existe déjà : aucun compte n'est modifié ;</li>
 *   <li>aucun ADMIN mais email déjà pris : arrêt avec message explicite, sans promotion ni changement de mot de passe.</li>
 * </ul>
 * Un verrou consultatif PostgreSQL protège contre un lancement simultané accidentel.
 * Le mot de passe n'est jamais journalisé.
 */
@Component
@Profile("bootstrap")
public class BootstrapAdminRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);
    private static final long ADVISORY_LOCK_KEY = 74_201_001L;

    private final UserService userService;
    private final Validator validator;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;
    private final String name;
    private final String email;
    private final String password;

    public BootstrapAdminRunner(UserService userService, Validator validator, JdbcTemplate jdbcTemplate,
                                TransactionTemplate transactionTemplate,
                                @Value("${app.bootstrap.admin-name}") String name,
                                @Value("${app.bootstrap.admin-email}") String email,
                                @Value("${app.bootstrap.admin-password}") String password) {
        this.userService = userService;
        this.validator = validator;
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = transactionTemplate;
        this.name = name;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        CreateUserRequest request = new CreateUserRequest(name, email, password, Role.ADMIN);
        Set<ConstraintViolation<CreateUserRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            String details = violations.stream()
                    .sorted(Comparator.comparing(v -> v.getPropertyPath().toString()))
                    .map(v -> v.getPropertyPath() + " : " + v.getMessage())
                    .collect(Collectors.joining(" ; "));
            throw new IllegalStateException("Bootstrap ADMIN refusé, variables invalides -> " + details);
        }
        transactionTemplate.executeWithoutResult(status -> {
            jdbcTemplate.queryForList("SELECT pg_advisory_xact_lock(?)", ADVISORY_LOCK_KEY);
            if (userService.adminExists()) {
                log.info("Bootstrap : un ADMIN existe déjà, aucun compte n'a été modifié.");
                return;
            }
            if (userService.emailTaken(request.email())) {
                throw new IllegalStateException("Bootstrap ADMIN arrêté : l'email " + request.email()
                        + " est déjà attribué à un compte existant. Ce compte n'est ni promu ni modifié ; "
                        + "choisissez un autre BOOTSTRAP_ADMIN_EMAIL.");
            }
            UserResponse admin = userService.create(request);
            log.info("Bootstrap : premier ADMIN créé (id={}, email={}). Arrêtez l'application, retirez le profil "
                    + "bootstrap et ses variables, puis redémarrez avec le profil tp seul.", admin.id(), admin.email());
        });
    }
}
