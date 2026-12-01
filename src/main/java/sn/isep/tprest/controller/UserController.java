package sn.isep.tprest.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import sn.isep.tprest.config.OpenApiConfig;
import sn.isep.tprest.dto.ApiError;
import sn.isep.tprest.dto.CreateUserRequest;
import sn.isep.tprest.dto.UpdateUserRequest;
import sn.isep.tprest.dto.UserResponse;
import sn.isep.tprest.service.UserService;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/users")
@Tag(name = "3. Utilisateurs (ADMIN)", description = "Gestion des comptes, réservée à ADMIN")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "403", description = "Rôle ADMIN requis",
        content = @Content(schema = @Schema(implementation = ApiError.class)))
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @Operation(summary = "Lister les utilisateurs (ADMIN)")
    @ApiResponse(responseCode = "200", description = "Liste (éventuellement vide)")
    public List<UserResponse> list() {
        return userService.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un utilisateur (ADMIN)")
    @ApiResponse(responseCode = "200", description = "Utilisateur trouvé")
    @ApiResponse(responseCode = "400", description = "Identifiant mal formé",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Utilisateur inexistant",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public UserResponse get(@Parameter(description = "Identifiant de l'utilisateur", example = "1")
                            @PathVariable Long id) {
        return userService.findById(id);
    }

    @PostMapping
    @Operation(summary = "Créer un utilisateur et son rôle (ADMIN)")
    @ApiResponse(responseCode = "201", description = "Utilisateur créé ; en-tête Location vers /api/users/{id}")
    @ApiResponse(responseCode = "400", description = "Données invalides, rôle inconnu ou JSON illisible",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Email déjà utilisé",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        UserResponse created = userService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier un utilisateur (ADMIN)",
            description = "name, email et role obligatoires. password omis : mot de passe conservé ; "
                    + "fourni : non null, 8 à 72 caractères, haché avec BCrypt.")
    @ApiResponse(responseCode = "200", description = "Utilisateur modifié")
    @ApiResponse(responseCode = "400", description = "Données invalides, rôle inconnu ou identifiant mal formé",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Utilisateur inexistant",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "409", description = "Email d'un autre compte",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public UserResponse update(@Parameter(example = "2") @PathVariable Long id,
                               @Valid @RequestBody UpdateUserRequest request) {
        return userService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer un utilisateur (ADMIN)")
    @ApiResponse(responseCode = "204", description = "Utilisateur supprimé (sans corps)")
    @ApiResponse(responseCode = "400", description = "Identifiant mal formé",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "404", description = "Utilisateur inexistant",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ResponseEntity<Void> delete(@Parameter(example = "2") @PathVariable Long id) {
        userService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
