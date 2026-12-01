package sn.isep.tprest.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import sn.isep.tprest.dto.ApiError;
import sn.isep.tprest.dto.LoginRequest;
import sn.isep.tprest.dto.LoginResponse;
import sn.isep.tprest.dto.RegisterRequest;
import sn.isep.tprest.dto.UserResponse;
import sn.isep.tprest.service.AuthService;
import sn.isep.tprest.service.UserService;

import java.net.URI;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "1. Authentification (public)", description = "Inscription et connexion, sans token")
public class AuthController {

    private final UserService userService;
    private final AuthService authService;

    public AuthController(UserService userService, AuthService authService) {
        this.userService = userService;
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(summary = "Inscrire un compte USER (public)", security = {},
            description = "Le serveur attribue le rôle USER. Un champ role dans le corps entraîne 400 sans création.")
    @ApiResponse(responseCode = "201", description = "Compte créé ; en-tête Location vers /api/users/{id}")
    @ApiResponse(responseCode = "400", description = "Données invalides, champ inconnu (ex. role) ou JSON illisible",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Email déjà utilisé",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        UserResponse created = userService.register(request);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/users/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PostMapping("/login")
    @Operation(summary = "Authentifier et émettre un JWT (public)", security = {},
            description = "Retourne accessToken, tokenType=Bearer et expiresIn (secondes).")
    @ApiResponse(responseCode = "200", description = "Connexion réussie")
    @ApiResponse(responseCode = "400", description = "Corps mal formé",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Email ou mot de passe incorrect (message générique)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
