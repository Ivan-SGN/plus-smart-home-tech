package ru.yandex.practicum.product;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ProductServiceRegressionTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Test
    void unknownPathReturnsNotFoundWithOffsetTimestamp() throws Exception {
        String response = mvc.perform(get("/api/unknown"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        assertThat(OffsetDateTime.parse(json.readTree(response).path("timestamp").asText())).isNotNull();
    }

    @Test
    void unsupportedMethodPreservesAllowHeader() throws Exception {
        mvc.perform(delete("/api/products"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string(HttpHeaders.ALLOW, containsString("GET")))
                .andExpect(header().string(HttpHeaders.ALLOW, containsString("POST")))
                .andExpect(jsonPath("$.status").value(405));
    }

    @Test
    void unsupportedContentTypeReturnsUnsupportedMediaType() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.TEXT_PLAIN).content("product"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(header().string(HttpHeaders.ACCEPT, containsString(MediaType.APPLICATION_JSON_VALUE)))
                .andExpect(jsonPath("$.status").value(415));
    }

    @Test
    void patchKeepsNullFieldsAndRejectsMissingCategoryWithoutChangingProduct() throws Exception {
        String category = mvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Regression category"}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long categoryId = json.readTree(category).path("id").asLong();

        String product = mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Regression lamp","description":"Original description",
                                 "price":12.34567,"categoryId":%d,"imageUrl":"https://example.com/lamp"}
                                """.formatted(categoryId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString();
        long productId = json.readTree(product).path("id").asLong();

        mvc.perform(patch("/api/products/{id}", productId).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Changed","categoryId":9223372036854775807,"active":false}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        mvc.perform(get("/api/products/{id}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Regression lamp"))
                .andExpect(jsonPath("$.active").value(true));

        mvc.perform(patch("/api/products/{id}", productId).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":null,"description":null,"price":null,"categoryId":null,
                                 "imageUrl":null,"active":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(get("/api/products/{id}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Regression lamp"))
                .andExpect(jsonPath("$.description").value("Original description"))
                .andExpect(jsonPath("$.price").value(12.34567))
                .andExpect(jsonPath("$.category.id").value(org.hamcrest.Matchers.is(categoryId), Long.class))
                .andExpect(jsonPath("$.imageUrl").value("https://example.com/lamp"))
                .andExpect(jsonPath("$.active").value(false));
    }
}
