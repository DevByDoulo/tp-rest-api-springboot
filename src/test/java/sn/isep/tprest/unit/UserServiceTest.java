package sn.isep.tprest.unit;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import sn.isep.tprest.dto.CreateUserRequest;
import sn.isep.tprest.dto.RegisterRequest;
import sn.isep.tprest.dto.UpdateUserRequest;
import sn.isep.tprest.dto.UserResponse;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.exception.EmailAlreadyUsedException;
import sn.isep.tprest.exception.ResourceNotFoundException;
import sn.isep.tprest.repository.UserRepository;
import sn.isep.tprest.service.UserService;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Règles métier du service utilisateur, sans base de données. */
class UserServiceTest {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private UserRepository repository;
    private UserService service;

    @BeforeEach
    void setUp() {
        repository = mock(UserRepository.class);
        service = new UserService(repository, encoder);
        when(repository.saveAndFlush(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if (u.getId() == null) {
                ReflectionTestUtils.setField(u, "id", 1L);
            }
            return u;
        });
    }

    @Test
    void registerAlwaysAssignsUserAndHashesPassword() {
        UserResponse r = service.register(new RegisterRequest("Awa", "awa@example.com", "Secret-123"));
        assertThat(r.role()).isEqualTo(Role.USER);
        verify(repository).saveAndFlush(org.mockito.ArgumentMatchers.argThat(u ->
                u.getRole() == Role.USER && !u.getPasswordHash().equals("Secret-123")
                        && encoder.matches("Secret-123", u.getPasswordHash())));
    }

    @Test
    void adminCanCreateAdmin() {
        UserResponse r = service.create(new CreateUserRequest("Chef", "chef@example.com", "Secret-123", Role.ADMIN));
        assertThat(r.role()).isEqualTo(Role.ADMIN);
    }

    @Test
    void duplicateEmailIsRejectedBeforeSaving() {
        when(repository.existsByEmail("awa@example.com")).thenReturn(true);
        assertThatThrownBy(() -> service.register(new RegisterRequest("Awa", " AWA@example.com ", "Secret-123")))
                .isInstanceOf(EmailAlreadyUsedException.class);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void updateWithoutPasswordKeepsExistingHash() throws Exception {
        User existing = new User("Awa", "awa@example.com", encoder.encode("Ancien-pass-1"), Role.USER);
        ReflectionTestUtils.setField(existing, "id", 5L);
        String hash = existing.getPasswordHash();
        when(repository.findById(5L)).thenReturn(Optional.of(existing));

        UpdateUserRequest req = new ObjectMapper().readValue(
                "{\"name\":\"Awa D\",\"email\":\"awa@example.com\",\"role\":\"ADMIN\"}", UpdateUserRequest.class);
        service.update(5L, req);
        assertThat(existing.getPasswordHash()).isEqualTo(hash);
        assertThat(existing.getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    void updateWithPasswordRehashesRawValueOnce() throws Exception {
        User existing = new User("Awa", "awa@example.com", encoder.encode("Ancien-pass-1"), Role.USER);
        ReflectionTestUtils.setField(existing, "id", 5L);
        when(repository.findById(5L)).thenReturn(Optional.of(existing));

        UpdateUserRequest req = new ObjectMapper().readValue(
                "{\"name\":\"Awa\",\"email\":\"awa@example.com\",\"role\":\"USER\",\"password\":\"Nouveau-pass-1\"}",
                UpdateUserRequest.class);
        service.update(5L, req);
        assertThat(encoder.matches("Nouveau-pass-1", existing.getPasswordHash())).isTrue();
    }

    @Test
    void updateToAnotherAccountEmailIsConflict() throws Exception {
        User existing = new User("Awa", "awa@example.com", "$2a$04$x", Role.USER);
        ReflectionTestUtils.setField(existing, "id", 5L);
        when(repository.findById(5L)).thenReturn(Optional.of(existing));
        when(repository.existsByEmailAndIdNot("autre@example.com", 5L)).thenReturn(true);
        UpdateUserRequest req = new ObjectMapper().readValue(
                "{\"name\":\"Awa\",\"email\":\"Autre@example.com\",\"role\":\"USER\"}", UpdateUserRequest.class);
        assertThatThrownBy(() -> service.update(5L, req)).isInstanceOf(EmailAlreadyUsedException.class);
        assertThat(existing.getEmail()).isEqualTo("awa@example.com");
    }

    @Test
    void missingUserIsNotFound() {
        when(repository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.findById(9L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(9L)).isInstanceOf(ResourceNotFoundException.class);
    }
}
