package antoniosanp.config;

import antoniosanp.exception.GlobalExceptionHandler;
import antoniosanp.security.JwtAuthenticationFilter;
import antoniosanp.security.JwtService;
import antoniosanp.web.TransactionLoggingFilter;
import feign.RequestInterceptor;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;

@Configuration
@EnableFeignClients(basePackages = "antoniosanp.client")
public class FeignConfig {

    @Bean
    public RequestInterceptor workloadAuthAndTxInterceptor(
            JwtService jwtService,
            @Value("${spring.application.name:gym-crm-service}") String serviceName
    ) {
        return template -> {
            String token = jwtService.issueServiceToken(serviceName);
            template.header(HttpHeaders.AUTHORIZATION, JwtAuthenticationFilter.BEARER_PREFIX + token);

            String transactionId = MDC.get(GlobalExceptionHandler.MDC_TRANSACTION_ID);
            if (transactionId != null && !transactionId.isBlank()) {
                template.header(TransactionLoggingFilter.HEADER_TRANSACTION_ID, transactionId);
            }
        };
    }
}
