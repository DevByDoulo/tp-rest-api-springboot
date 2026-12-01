package sn.isep.tprest;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Point d'entrée. L'auto-configuration UserDetailsService est exclue :
 * l'authentification se fait uniquement par JWT (pas d'utilisateur en mémoire,
 * pas de mot de passe généré dans les journaux).
 */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
public class TpRestApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(TpRestApiApplication.class, args);
    }
}
