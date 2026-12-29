package ru.yandex.practicum.order;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Client;
import feign.Request;
import feign.Response;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import ru.yandex.practicum.order.dto.CreateOrderRequest;
import ru.yandex.practicum.order.dto.OrderItemRequest;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest(properties = {
        "spring.cloud.openfeign.circuitbreaker.enabled=true",
        "spring.cloud.openfeign.client.config.product-service.url=http://catalog.test",
        "resilience4j.circuitbreaker.configs.default.slidingWindowSize=5",
        "resilience4j.circuitbreaker.configs.default.minimumNumberOfCalls=3",
        "resilience4j.circuitbreaker.configs.default.failureRateThreshold=50",
        "resilience4j.circuitbreaker.configs.default.waitDurationInOpenState=5s",
        "resilience4j.circuitbreaker.configs.default.ignoreExceptions[0]=feign.FeignException$NotFound"
})
@AutoConfigureMockMvc
@SuppressWarnings("unchecked")
class OrderServiceAcceptanceTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private CircuitBreakerRegistry circuitBreakers;

    @MockBean
    private Client catalogTransport;

    @BeforeEach
    void resetCircuitBreakers() {
        circuitBreakers.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
    }

    @Test
    void shouldCreateOrderStoreProductSnapshotAndFindOrderByIdAndEmail() throws Exception {
        when(catalogTransport.execute(any(), any())).thenAnswer(invocation -> {
            Request request = invocation.getArgument(0);
            if (request.url().endsWith("/1")) {
                return productResponse(request, "Acceptance Smart Lamp", "3490.00");
            }
            return productResponse(request, "Acceptance Smart Plug", "1290.00");
        });
        CreateOrderRequest request = new CreateOrderRequest(
                "Acceptance Buyer",
                "acceptance-buyer@example.com",
                List.of(
                        new OrderItemRequest(1L, "Acceptance Smart Lamp", 2, new BigDecimal("3490.00")),
                        new OrderItemRequest(2L, "Acceptance Smart Plug", 1, new BigDecimal("1290.00"))
                )
        );

        MvcResult createResponse = postJson("/api/orders", request);

        assertThat(status(createResponse))
                .as("POST /api/orders должен создавать заказ и возвращать HTTP 201 Created")
                .isEqualTo(201);
        Map<String, Object> created = readMap(createResponse);
        Long orderId = asLong(created.get("id"));
        assertThat(orderId)
                .as("Созданный заказ должен содержать поле id")
                .isNotNull();
        assertThat(created.get("status"))
                .as("На текущем этапе новый заказ должен сохраняться в статусе CREATED")
                .isEqualTo("CREATED");
        assertThat(asDecimal(created.get("totalPrice")))
                .as("order-service должен сам рассчитывать totalPrice по снимку товаров из каталога")
                .isEqualByComparingTo("8270.00");
        assertThat((List<?>) created.get("items"))
                .as("Заказ должен хранить позиции заказа")
                .hasSize(2)
                .anySatisfy(item -> assertThat((Map<String, Object>) item)
                        .as("Позиция заказа должна хранить снимок названия и цены товара из каталога")
                        .containsEntry("productName", "Acceptance Smart Lamp"));

        MvcResult byIdResponse = mvc.perform(get("/api/orders/{id}", orderId)).andReturn();

        assertThat(status(byIdResponse))
                .as("GET /api/orders/{id} должен возвращать созданный заказ")
                .isEqualTo(200);
        assertThat(readMap(byIdResponse).get("customerEmail"))
                .as("GET /api/orders/{id} должен вернуть заказ с ожидаемым email клиента")
                .isEqualTo("acceptance-buyer@example.com");

        MvcResult byEmailResponse = mvc.perform(get("/api/orders/by-email")
                .param("email", "acceptance-buyer@example.com"))
                .andReturn();

        assertThat(status(byEmailResponse))
                .as("GET /api/orders/by-email?email=... должен возвращать заказы клиента")
                .isEqualTo(200);
        assertThat(readList(byEmailResponse))
                .as("Поиск заказов по email должен вернуть созданный заказ")
                .anySatisfy(item -> assertThat(item)
                        .containsEntry("customerEmail", "acceptance-buyer@example.com"));
    }

    @Test
    void shouldUseCatalogSnapshotForMinimalAndLegacyRequests() throws Exception {
        when(catalogTransport.execute(any(), any())).thenAnswer(invocation ->
                productResponse(invocation.getArgument(0), "Catalog Lamp", "2000.00"));
        CreateOrderRequest request = new CreateOrderRequest(
                "Catalog Buyer",
                "catalog-buyer@example.com",
                List.of(
                        new OrderItemRequest(1L, null, 2, null),
                        new OrderItemRequest(1L, "Old Lamp", 1, new BigDecimal("1.00"))
                )
        );
        MvcResult response = postJson("/api/orders", request);
        assertThat(status(response))
                .isEqualTo(201);
        Map<String, Object> created = readMap(response);
        assertThat(asDecimal(created.get("totalPrice")))
                .isEqualByComparingTo("6000.00");
        assertThat((List<?>) created.get("items"))
                .allSatisfy(item -> assertThat((Map<String, Object>) item)
                        .containsEntry("productName", "Catalog Lamp"));
    }

    @Test
    void shouldReturnNotFoundWhenProductDoesNotExist() throws Exception {
        when(catalogTransport.execute(any(), any())).thenAnswer(invocation ->
                catalogResponse(invocation.getArgument(0), 404, "{}"));
        MvcResult response = postJson("/api/orders", catalogOrderRequest());
        assertThat(status(response))
                .isEqualTo(404);
    }

    @Test
    void shouldOpenCircuitWhenCatalogIsUnavailableAndNotCreateOrder() throws Exception {
        when(catalogTransport.execute(any(), any())).thenAnswer(invocation ->
                catalogResponse(invocation.getArgument(0), 503, "{}"));
        CreateOrderRequest request = catalogOrderRequest();
        for (int attempt = 0; attempt < 4; attempt++) {
            MvcResult response = postJson("/api/orders", request);
            assertThat(status(response))
                    .isEqualTo(503);
        }
        verify(catalogTransport, times(3)).execute(any(), any());
        MvcResult byEmailResponse = mvc.perform(get("/api/orders/by-email")
                .param("email", request.customerEmail())).andReturn();
        assertThat(readList(byEmailResponse))
                .isEmpty();
    }

    @Test
    void shouldReturnBadRequestForInvalidOrderPayload() throws Exception {
        CreateOrderRequest invalidRequest = new CreateOrderRequest(
                "",
                "not-an-email",
                List.of()
        );

        MvcResult response = postJson("/api/orders", invalidRequest);

        assertThat(status(response))
                .as("POST /api/orders с невалидным телом запроса должен возвращать HTTP 400 Bad Request")
                .isEqualTo(400);
        assertThat(readMap(response))
                .as("Ответ ошибки должен содержать сообщение и детали валидации")
                .containsKeys("message", "validationErrors");
    }

    private MvcResult postJson(String url, Object body) throws Exception {
        return mvc.perform(post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
                .andReturn();
    }

    private CreateOrderRequest catalogOrderRequest() {
        return new CreateOrderRequest("Unavailable Buyer", "unavailable-buyer@example.com",
                List.of(new OrderItemRequest(42L, null, 1, null)));
    }

    private Response productResponse(Request request, String name, String price) throws Exception {
        return catalogResponse(request, 200, json.writeValueAsString(
                Map.of("id", 1, "name", name, "price", new BigDecimal(price), "active", true)));
    }

    private static Response catalogResponse(Request request, int status, String body) {
        return Response.builder()
                .request(request)
                .status(status)
                .reason("Catalog response")
                .headers(Map.of("Content-Type", List.of("application/json")))
                .body(body, StandardCharsets.UTF_8)
                .build();
    }

    private static int status(MvcResult result) {
        return result.getResponse().getStatus();
    }

    private Map<String, Object> readMap(MvcResult result) throws Exception {
        return json.readValue(result.getResponse().getContentAsString(), new TypeReference<>() {
        });
    }

    private List<Map<String, Object>> readList(MvcResult result) throws Exception {
        return json.readValue(result.getResponse().getContentAsString(), new TypeReference<>() {
        });
    }

    private static Long asLong(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }

    private static BigDecimal asDecimal(Object value) {
        return new BigDecimal(value.toString());
    }
}
