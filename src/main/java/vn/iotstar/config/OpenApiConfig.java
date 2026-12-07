package vn.iotstar.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("BTTuan08_234 REST API")
                        .version("1.0.0")
                        .description("Spring Boot 3 OpenAPI 3 documentation for Category & Product REST APIs")
                        .contact(new Contact().name("vn.iotstar")));
    }
}
