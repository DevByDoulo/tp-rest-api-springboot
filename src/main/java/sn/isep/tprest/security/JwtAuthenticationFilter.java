package sn.isep.tprest.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import sn.isep.tprest.repository.UserRepository;

import java.io.IOException;
import java.util.List;

/**
 * Lit "Authorization: Bearer &lt;token&gt;", vérifie le JWT puis recharge le compte en base à chaque requête :
 * un compte supprimé n'est plus authentifié (401) et un changement de rôle s'applique immédiatement.
 * Aucune session n'est créée ; le token n'est jamais journalisé.
 * Un token invalide n'interrompt pas la chaîne : les routes publiques restent accessibles,
 * les routes protégées renvoient 401 via {@link RestAuthenticationEntryPoint}.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String AUTH_ERROR_ATTRIBUTE = "tp.auth.error";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null) {
            authenticate(header, request);
        }
        chain.doFilter(request, response);
    }

    private void authenticate(String header, HttpServletRequest request) {
        if (!header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            request.setAttribute(AUTH_ERROR_ATTRIBUTE, "En-tête Authorization invalide (Bearer attendu)");
            return;
        }
        String token = header.substring(BEARER_PREFIX.length()).strip();
        try {
            Long userId = jwtService.extractUserId(token);
            userRepository.findById(userId).ifPresentOrElse(user -> {
                AuthenticatedUser principal = new AuthenticatedUser(user.getId(), user.getEmail(), user.getRole());
                UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        principal, null, List.of(new SimpleGrantedAuthority(user.getRole().authority())));
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication);
                SecurityContextHolder.setContext(context);
            }, () -> request.setAttribute(AUTH_ERROR_ATTRIBUTE, "Compte inexistant ou supprimé"));
        } catch (JwtException | IllegalArgumentException ex) {
            // Message volontairement générique : ni le token ni le détail de l'erreur ne sont exposés
            request.setAttribute(AUTH_ERROR_ATTRIBUTE, "Token invalide ou expiré");
        }
    }
}
