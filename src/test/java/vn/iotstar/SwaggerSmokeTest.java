package vn.iotstar;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SwaggerSmokeTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void openApiDocsEndpointReturnsValidOpenApi3JsonAndCategoryPaths() throws Exception {
        ResponseEntity<String> response = restTemplate.getForEntity("/v3/api-docs", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(MediaType.APPLICATION_JSON)).isTrue();

        JsonNode root = objectMapper.readTree(response.getBody());
        assertThat(root.path("openapi").asText()).startsWith("3.");
        assertThat(root.path("info").path("title").asText()).isEqualTo("BTTuan08_234 REST API");

        JsonNode paths = root.path("paths");
        assertThat(paths.has("/api/category")).isTrue();
        assertThat(paths.has("/api/category/getCategory")).isTrue();
        assertThat(paths.has("/api/category/addCategory")).isTrue();
        assertThat(paths.has("/api/category/updateCategory")).isTrue();
        assertThat(paths.has("/api/category/deleteCategory")).isTrue();
    }

    @Test
    void swaggerUiIndexHtmlReturnsOk() {
        ResponseEntity<String> response = restTemplate.getForEntity("/swagger-ui/index.html", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotBlank();
        assertThat(response.getBody()).contains("Swagger UI");
        assertThat(response.getBody()).contains("swagger-ui");
    }

    @Test
    void swaggerUiHtmlRedirectsToIndexAndResolves() {
        TestRestTemplate noRedirectClient = restTemplate.withRequestFactorySettings(
                settings -> settings.withRedirects(ClientHttpRequestFactorySettings.Redirects.DONT_FOLLOW)
        );
        ResponseEntity<String> redirectResponse = noRedirectClient.getForEntity("/swagger-ui.html", String.class);

        assertThat(redirectResponse.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(redirectResponse.getHeaders().getLocation()).isNotNull();
        assertThat(redirectResponse.getHeaders().getLocation().toString()).contains("/swagger-ui/index.html");

        TestRestTemplate followClient = restTemplate.withRequestFactorySettings(
                settings -> settings.withRedirects(ClientHttpRequestFactorySettings.Redirects.FOLLOW)
        );
        ResponseEntity<String> finalResponse = followClient.getForEntity("/swagger-ui.html", String.class);

        assertThat(finalResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(finalResponse.getBody()).isNotBlank();
        assertThat(finalResponse.getBody()).contains("Swagger UI");
    }
}
