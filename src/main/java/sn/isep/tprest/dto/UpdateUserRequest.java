package sn.isep.tprest.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.validation.Normalizer;
import sn.isep.tprest.validation.PasswordNotNullIfProvided;
import sn.isep.tprest.validation.ValidPassword;

/**
 * Modification d'un utilisateur (PUT). name, email et role sont obligatoires.
 * password est facultatif : omis, le hachage existant est conservé ; fourni, il doit être non null et valide.
 * Une classe (et non un record) permet de distinguer "absent" de "null".
 */
@Schema(description = "Modification d'un utilisateur par un ADMIN (password facultatif)")
@PasswordNotNullIfProvided
public class UpdateUserRequest {

    @Schema(example = "Moussa Ndiaye", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "Le nom est obligatoire")
    @Size(min = 2, max = 100, message = "Le nom doit contenir entre 2 et 100 caractères")
    private String name;

    @Schema(example = "moussa.ndiaye@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "L'email est obligatoire")
    @Size(max = 254, message = "L'email doit contenir au plus 254 caractères")
    @Email(regexp = EmailRules.REGEXP, message = "Le format de l'email est invalide")
    private String email;

    @Schema(example = "Nouveau-mot-de-passe-fictif", format = "password", accessMode = Schema.AccessMode.WRITE_ONLY,
            requiredMode = Schema.RequiredMode.NOT_REQUIRED,
            description = "Facultatif : omis => mot de passe inchangé ; fourni => 8 à 72 caractères, non null")
    @ValidPassword
    private String password;

    @Schema(example = "USER", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "Le rôle est obligatoire (USER ou ADMIN)")
    private Role role;

    @JsonIgnore
    private boolean passwordProvided;

    public UpdateUserRequest() {
    }

    public String getName() { return name; }

    public void setName(String name) { this.name = Normalizer.trim(name); }

    public String getEmail() { return email; }

    public void setEmail(String email) { this.email = Normalizer.email(email); }

    public String getPassword() { return password; }

    /** Appelé par Jackson uniquement si la propriété est présente dans le JSON (même avec null). */
    public void setPassword(String password) {
        this.password = password;
        this.passwordProvided = true;
    }

    public Role getRole() { return role; }

    public void setRole(Role role) { this.role = role; }

    @JsonIgnore
    public boolean isPasswordProvided() { return passwordProvided; }

    @Override
    public String toString() {
        return "UpdateUserRequest{email='" + email + "', role=" + role + ", passwordProvided=" + passwordProvided + '}';
    }
}
