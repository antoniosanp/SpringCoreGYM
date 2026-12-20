package antoniosanp.config;

import antoniosanp.security.JwtLogoutHandler;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI gymCrmOpenAPI() {
        Operation logoutOperation = new Operation()
                .addTagsItem("Authentication")
                .summary("Logout")
                .description("Revokes the current Bearer JWT access token (and optional refresh token) in the database blacklist")
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH_SCHEME))
                .addParametersItem(new HeaderParameter()
                        .name(JwtLogoutHandler.HEADER_REFRESH_TOKEN)
                        .required(false)
                        .description("Optional JWT refresh token to revoke alongside the access token")
                        .schema(new StringSchema()))
                .responses(new ApiResponses()
                        .addApiResponse("200", new ApiResponse().description("Logged out and token revoked"))
                        .addApiResponse("401", new ApiResponse().description("Missing, invalid, or already revoked Bearer token")));

        return new OpenAPI()
                .info(new Info()
                        .title("Gym CRM REST API")
                        .version("2.0.0")
                        .description("Spring Boot REST API secured with Spring Security, BCrypt, Brute-Force Protection, and JWT Bearer Authentication"))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH_SCHEME, new SecurityScheme()
                                .name(BEARER_AUTH_SCHEME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Provide the JWT access token issued by Profile Registration, POST /api/v1/auth/login, or POST /api/v1/auth/refresh")))
                .paths(new Paths()
                        .addPathItem(SecurityConfig.LOGOUT_URL, new PathItem().post(logoutOperation)));
    }
}
