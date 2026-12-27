package antoniosanp.workload.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI trainerWorkloadOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Trainer Workload REST API")
                        .version("1.0.0")
                        .description("Microservice tracking trainers' monthly training duration in an in-memory H2 database, secured with HS256 Bearer JWT"))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH_SCHEME, new SecurityScheme()
                                .name(BEARER_AUTH_SCHEME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Provide an HS256 JWT access token with ROLE_SERVICE (POST/GET) or owning ROLE_TRAINER (GET)")));
    }
}
