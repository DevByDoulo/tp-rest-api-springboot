package sn.isep.tprest.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.repository.UserRepository;
import sn.isep.tprest.security.JwtAuthenticationFilter;
import sn.isep.tprest.security.JwtService;
import sn.isep.tprest.security.RestAccessDeniedHandler;
import sn.isep.tprest.security.RestAuthenticationEntryPoint;

import java.time.Clock;

/**
 * Spring Security sans état : pas de session, pas de formulaire, pas de HTTP Basic, pas de logout.
 * CSRF désactivé : le JWT circule uniquement dans l'en-tête Authorization (aucun cookie d'authentification),
 * le navigateur ne l'ajoute donc jamais automatiquement à une requête forgée par un site tiers.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    public static final String[] DOC_PATHS = {
            "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml"
    };

    private static final String USER = Role.USER.name();
    private static final String ADMIN = Role.ADMIN.name();

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtService jwtService,
                                                   UserRepository userRepository,
                                                   RestAuthenticationEntryPoint entryPoint,
                                                   RestAccessDeniedHandler accessDeniedHandler) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .authorizeHttpRequests(auth -> auth
                        // Documentation publique, routes métier inchangées
                        .requestMatchers(DOC_PATHS).permitAll()
                        .requestMatchers("/error").permitAll()
                        // Authentification publique
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                        // Produits : lecture USER/ADMIN, écriture ADMIN
                        .requestMatchers(HttpMethod.GET, "/api/products", "/api/products/*").hasAnyRole(USER, ADMIN)
                        .requestMatchers("/api/products", "/api/products/**").hasRole(ADMIN)
                        // Utilisateurs : ADMIN uniquement, même pour consulter son propre compte
                        .requestMatchers("/api/users", "/api/users/**").hasRole(ADMIN)
                        .anyRequest().authenticated())
                .addFilterBefore(new JwtAuthenticationFilter(jwtService, userRepository),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
