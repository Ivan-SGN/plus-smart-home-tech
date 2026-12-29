package ru.yandex.practicum.infra.gateway.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cloud.gateway.config.GatewayProperties;
import org.springframework.cloud.gateway.filter.FilterDefinition;
import org.springframework.cloud.gateway.route.RouteDefinition;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.web.reactive.function.server.RequestPredicates.path;
import static org.springframework.web.reactive.function.server.RouterFunctions.route;

@SpringBootTest(properties = {
        "spring.config.location=classpath:/gateway-config/application.yaml",
        "spring.cloud.config.enabled=false",
        "spring.cloud.discovery.enabled=false",
        "eureka.client.enabled=false"
})
@AutoConfigureWebTestClient
@Import(GatewaySecurityConfigTest.Backend.class)
@ContextConfiguration(initializers = GatewaySecurityConfigTest.LocalGatewayConfigInitializer.class)
class GatewaySecurityConfigTest {

    @Autowired
    private WebTestClient client;

    @Autowired
    private GatewayProperties gatewayProperties;

    @Test
    void gatewayRoutesUseServiceDiscovery() {
        assertThat(gatewayProperties.getRoutes())
                .extracting(RouteDefinition::getUri)
                .containsExactly(URI.create("lb://product-service"), URI.create("lb://product-service"),
                        URI.create("lb://inventory-service"), URI.create("lb://order-service"));
        assertThat(gatewayProperties.getRoutes().getFirst().getFilters())
                .extracting(FilterDefinition::getName)
                .containsExactly("Retry");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/products", "/api/categories/1", "/api/inventory/1"})
    void catalogIsPublic(String uri) {
        client.get().uri(uri).exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("backend");
    }

    @Test
    void anonymousOrderIsUnauthorized() {
        client.post().uri("/api/orders").exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void incorrectPasswordIsUnauthorized() {
        client.post().uri("/api/orders").headers(headers -> headers.setBasicAuth("ivan", "wrong")).exchange()
                .expectStatus().isUnauthorized();
    }

    @ParameterizedTest
    @CsvSource({
            "POST, /api/orders, ivan",
            "POST, /api/orders, anna",
            "GET, /api/orders/42, ivan",
            "GET, /api/orders/by-email?email=ivan@example.com, ivan",
            "GET, /api/orders, anna",
            "PATCH, /api/products/42, anna",
            "DELETE, /api/categories/1, anna",
            "PUT, /api/inventory/1, anna"
    })
    void authorizedRequestReachesBackend(String method, String uri, String username) {
        client.method(HttpMethod.valueOf(method)).uri(uri)
                .headers(headers -> headers.setBasicAuth(username, username)).exchange()
                .expectStatus().isOk()
                .expectHeader().doesNotExist(HttpHeaders.SET_COOKIE)
                .expectBody(String.class).isEqualTo("backend");
    }

    @ParameterizedTest
    @CsvSource({
            "GET, /api/orders, ivan",
            "PATCH, /api/products/42, ivan",
            "DELETE, /api/categories/1, ivan",
            "PUT, /api/inventory/1, ivan",
            "GET, /api/unknown, anna",
            "GET, /api/orders/unknown, anna",
            "PATCH, /api/orders/42, anna"
    })
    void forbiddenRequestStopsAtGateway(String method, String uri, String username) {
        client.method(HttpMethod.valueOf(method)).uri(uri)
                .headers(headers -> headers.setBasicAuth(username, username)).exchange()
                .expectStatus().isForbidden();
    }

    @ParameterizedTest
    @ValueSource(strings = {"product-service", "order-service", "inventory-service"})
    void openApiIsPublic(String serviceName) {
        client.get().uri("/openapi/{service}/openapi.json", serviceName).exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.openapi").exists();
    }

    @Test
    void swaggerConfigurationIsPublic() {
        client.get().uri("/v3/api-docs/swagger-config").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.urls.length()").isEqualTo(3);
    }

    @Test
    void optionsPassesWithoutCredentials() {
        client.options().uri("/api/orders").exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("backend");
    }

    @Test
    void preflightAllowsWebUiToSendAuthorization() {
        String origin = "http://localhost:8443";
        client.options().uri("http://localhost:8080/api/orders")
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin)
                .expectHeader().valueMatches(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, ".*POST.*")
                .expectHeader().valueMatches(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, "(?i).*authorization.*");
    }

    static class LocalGatewayConfigInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

        @Override
        public void initialize(ConfigurableApplicationContext context) {
            try {
                new YamlPropertySourceLoader().load("gateway-local", new ClassPathResource("application.yaml"))
                        .forEach(context.getEnvironment().getPropertySources()::addLast);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    @TestConfiguration
    static class Backend {

        @Bean
        RouterFunction<ServerResponse> backendRoutes() {
            return route(path("/api/**"), request -> ServerResponse.ok().bodyValue("backend"));
        }
    }
}
