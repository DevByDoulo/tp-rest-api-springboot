package sn.isep.tprest.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.isep.tprest.dto.LoginRequest;
import sn.isep.tprest.dto.LoginResponse;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.exception.InvalidCredentialsException;
import sn.isep.tprest.repository.UserRepository;
import sn.isep.tprest.security.JwtService;

import java.util.Optional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    /** Hachage factice : un email inconnu coûte le même temps qu'un mauvais mot de passe. */
    private final String dummyHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    /** L'email est déjà normalisé par le DTO ; le mot de passe est comparé sans modification. */
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Optional<User> user = userRepository.findByEmail(request.email());
        if (user.isEmpty()) {
            passwordEncoder.matches(request.password(), dummyHash);
            throw new InvalidCredentialsException();
        }
        if (!passwordEncoder.matches(request.password(), user.get().getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        return LoginResponse.bearer(jwtService.generateToken(user.get()), jwtService.getTtlSeconds());
    }
}
