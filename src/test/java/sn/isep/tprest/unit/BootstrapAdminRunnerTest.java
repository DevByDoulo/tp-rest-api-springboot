package sn.isep.tprest.unit;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import sn.isep.tprest.bootstrap.BootstrapAdminRunner;
import sn.isep.tprest.dto.CreateUserRequest;
import sn.isep.tprest.dto.UserResponse;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.service.UserService;

import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Règles du premier ADMIN : création unique, aucune modification si un ADMIN existe, arrêt si email pris. */
class BootstrapAdminRunnerTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
    private UserService userService;
    private TransactionTemplate tx;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        userService = mock(UserService.class);
        tx = mock(TransactionTemplate.class);
        doAnswer(inv -> {
            ((Consumer<TransactionStatus>) inv.getArgument(0)).accept(mock(TransactionStatus.class));
            return null;
        }).when(tx).executeWithoutResult(any());
    }

    private BootstrapAdminRunner runner(String name, String email, String password) {
        return new BootstrapAdminRunner(userService, validator, mock(JdbcTemplate.class), tx, name, email, password);
    }

    @Test
    void createsFirstAdminWithNormalizedValues() throws Exception {
        when(userService.create(any())).thenReturn(new UserResponse(1L, "Admin", "admin@example.com", Role.ADMIN));
        runner(" Admin ", " ADMIN@Example.com ", "Admin-pass-123").run(null);
        verify(userService).create(new CreateUserRequest("Admin", "admin@example.com", "Admin-pass-123", Role.ADMIN));
    }

    @Test
    void doesNothingWhenAnAdminExists() throws Exception {
        when(userService.adminExists()).thenReturn(true);
        runner("Admin", "admin@example.com", "Admin-pass-123").run(null);
        verify(userService, never()).create(any());
    }

    @Test
    void stopsWhenEmailIsTakenWithoutPromotingTheAccount() {
        when(userService.emailTaken("user@example.com")).thenReturn(true);
        assertThatThrownBy(() -> runner("Admin", "user@example.com", "Admin-pass-123").run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("déjà attribué")
                .hasMessageNotContaining("Admin-pass-123");
        verify(userService, never()).create(any());
        verify(userService, never()).update(any(), any());
    }

    @Test
    void invalidVariablesAreRejectedWithoutLeakingThePassword() {
        assertThatThrownBy(() -> runner("A", "pas-un-email", "court").run(null))
                .isInstanceOf(IllegalStateException.class)
                .satisfies(ex -> assertThat(ex.getMessage()).contains("name").contains("email").contains("password")
                        .doesNotContain("court"));
        verify(userService, never()).create(any());
    }
}
