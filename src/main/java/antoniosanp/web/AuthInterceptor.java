package antoniosanp.web;

import antoniosanp.exception.AuthenticationException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import antoniosanp.service.AuthService;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String AUTHENTICATED_USERNAME_ATTR = "authenticatedUsername";
    public static final String HEADER_USERNAME = "X-Username";
    public static final String HEADER_PASSWORD = "X-Password";

    private final AuthService authService;

    public AuthInterceptor(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (isPublicEndpoint(request)) {
            return true;
        }

        Credentials credentials = extractCredentials(request);
        authService.authenticateUser(credentials.username(), credentials.password());
        request.setAttribute(AUTHENTICATED_USERNAME_ATTR, credentials.username());
        return true;
    }

    private boolean isPublicEndpoint(HttpServletRequest request) {
        String method = request.getMethod();
        String path = normalizePath(request);

        if (HttpMethod.OPTIONS.matches(method)) {
            return true;
        }
        if (path.startsWith("/v3/api-docs")
                || path.startsWith("/swagger-ui")
                || path.equals("/swagger-ui.html")
                || path.startsWith("/webjars/")) {
            return true;
        }
        if (HttpMethod.POST.matches(method)
                && (path.equals("/api/v1/trainees") || path.equals("/api/v1/trainers"))) {
            return true;
        }
        return path.equals("/api/v1/auth/login")
                && (HttpMethod.GET.matches(method) || HttpMethod.PUT.matches(method));
    }

    private String normalizePath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }

    private Credentials extractCredentials(HttpServletRequest request) {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.regionMatches(true, 0, "Basic ", 0, 6)) {
            String base64Part = authHeader.substring(6).trim();
            try {
                byte[] decoded = Base64.getDecoder().decode(base64Part);
                String decodedText = new String(decoded, StandardCharsets.UTF_8);
                int colonIdx = decodedText.indexOf(':');
                if (colonIdx <= 0) {
                    throw new AuthenticationException("Malformed Basic authentication header");
                }
                return new Credentials(decodedText.substring(0, colonIdx), decodedText.substring(colonIdx + 1));
            } catch (IllegalArgumentException ex) {
                throw new AuthenticationException("Invalid Base64 encoding in Authorization header");
            }
        }

        String headerUsername = request.getHeader(HEADER_USERNAME);
        String headerPassword = request.getHeader(HEADER_PASSWORD);
        if (headerUsername != null && !headerUsername.isBlank()
                && headerPassword != null && !headerPassword.isBlank()) {
            return new Credentials(headerUsername.trim(), headerPassword);
        }

        throw new AuthenticationException(
                "Authentication required: provide Authorization (Basic) or X-Username and X-Password headers"
        );
    }

    private record Credentials(String username, String password) {
    }
}
