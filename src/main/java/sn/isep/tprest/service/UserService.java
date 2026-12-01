package sn.isep.tprest.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.isep.tprest.dto.CreateUserRequest;
import sn.isep.tprest.dto.RegisterRequest;
import sn.isep.tprest.dto.UpdateUserRequest;
import sn.isep.tprest.dto.UserResponse;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.exception.DatabaseErrors;
import sn.isep.tprest.exception.EmailAlreadyUsedException;
import sn.isep.tprest.exception.ResourceNotFoundException;
import sn.isep.tprest.repository.UserRepository;

import java.util.List;

/**
 * Règles métier des comptes. Les DTO reçus sont déjà normalisés (nom/email) et validés.
 * Le mot de passe brut est validé puis haché une seule fois avec BCrypt ; le hachage n'est jamais renvoyé.
 */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /** Inscription publique : le serveur attribue toujours USER. */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        return UserResponse.from(createAccount(request.name(), request.email(), request.password(), Role.USER));
    }

    /** Création par un ADMIN, avec le rôle choisi (USER ou ADMIN). */
    @Transactional
    public UserResponse create(CreateUserRequest request) {
        return UserResponse.from(createAccount(request.name(), request.email(), request.password(), request.role()));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return userRepository.findAll().stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return UserResponse.from(getUser(id));
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request) {
        User user = getUser(id);
        // Un utilisateur peut conserver son propre email ; celui d'un autre compte => 409
        if (userRepository.existsByEmailAndIdNot(request.getEmail(), id)) {
            throw new EmailAlreadyUsedException();
        }
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setRole(request.getRole());
        if (request.isPasswordProvided()) {
            // Validé en amont (non null, 8..72) ; on hache la valeur brute reçue
            user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        }
        // password omis : le hachage existant est conservé tel quel (jamais re-haché)
        return UserResponse.from(saveTranslatingEmailConflict(user));
    }

    @Transactional
    public void delete(Long id) {
        User user = getUser(id);
        userRepository.delete(user);
    }

    @Transactional(readOnly = true)
    public boolean adminExists() {
        return userRepository.existsByRole(Role.ADMIN);
    }

    @Transactional(readOnly = true)
    public boolean emailTaken(String normalizedEmail) {
        return userRepository.existsByEmail(normalizedEmail);
    }

    private User createAccount(String name, String email, String rawPassword, Role role) {
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyUsedException();
        }
        User user = new User(name, email, passwordEncoder.encode(rawPassword), role);
        return saveTranslatingEmailConflict(user);
    }

    /** La contrainte PostgreSQL couvre les écritures concurrentes que le contrôle préalable ne voit pas. */
    private User saveTranslatingEmailConflict(User user) {
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            if (DatabaseErrors.isEmailUniqueViolation(ex)) {
                throw new EmailAlreadyUsedException();
            }
            throw ex;
        }
    }

    private User getUser(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Utilisateur", id));
    }
}
