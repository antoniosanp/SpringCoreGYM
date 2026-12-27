package antoniosanp.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class RestLogoutSuccessHandler implements LogoutSuccessHandler {

    private final RestAuthenticationEntryPoint authenticationEntryPoint;

    public RestLogoutSuccessHandler(RestAuthenticationEntryPoint authenticationEntryPoint) {
        this.authenticationEntryPoint = authenticationEntryPoint;
    }

    @Override
    public void onLogoutSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException {
        if (response.isCommitted()) {
            return;
        }

        Object authenticatedFlag = request.getAttribute(JwtLogoutHandler.LOGOUT_AUTHENTICATED_ATTR);
        if (!Boolean.TRUE.equals(authenticatedFlag)) {
            authenticationEntryPoint.commence(
                    request,
                    response,
                    new InsufficientAuthenticationException("Authentication required: provide a valid Bearer JWT token to logout")
            );
            return;
        }

        response.setStatus(HttpStatus.OK.value());
    }
}
