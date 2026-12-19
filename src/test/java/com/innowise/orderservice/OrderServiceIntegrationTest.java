package com.innowise.orderservice;

import com.innowise.orderservice.model.Item;
import com.innowise.orderservice.repository.ItemRepository;
import com.innowise.orderservice.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.wiremock.integrations.testcontainers.WireMockContainer;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.cloud.config.enabled=false"
})
@AutoConfigureMockMvc
@Testcontainers
class OrderServiceIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    static WireMockContainer wiremock = new WireMockContainer("wiremock/wiremock:3.2.0-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private OrderRepository orderRepository;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("user-service.url", wiremock::getBaseUrl);
    }

    @BeforeEach
    void setUp() throws Exception {
        orderRepository.deleteAll();
        itemRepository.deleteAll();
        itemRepository.save(Item.builder().name("Test item").price(new BigDecimal("10.50")).build());

        String mapping = """
                {
                  "request": {
                    "method": "GET",
                    "url": "/api/users/1"
                  },
                  "response": {
                    "status": 200,
                    "headers": { "Content-Type": "application/json" },
                    "body": "{\\"id\\":1,\\"email\\":\\"test@user.com\\",\\"name\\":\\"Evgeniy\\",\\"surname\\":\\"Test\\",\\"birthDate\\":\\"2000-01-01\\",\\"active\\":true}"
                  }
                }
                """;

        HttpClient.newHttpClient().send(
                HttpRequest.newBuilder()
                        .uri(URI.create(wiremock.getBaseUrl() + "/__admin/mappings"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(mapping))
                        .build(),
                HttpResponse.BodyHandlers.discarding());
    }

    @Test
    void shouldCreateAndGetOrderWithEnrichedUserInfo() throws Exception {
        Long itemId = itemRepository.findAll().get(0).getId();

        String createRequest = """
                {
                  "userId": 1,
                  "status": "NEW",
                  "orderItems": [
                    {"itemId": %d, "quantity": 2}
                  ]
                }
                """.formatted(itemId);

        String response = mockMvc.perform(post("/api/orders")
                        .header("X-User-Id", "1")
                        .header("X-User-Roles", "ROLE_USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createRequest))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(1))
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.totalPrice").value(21.00))
                .andExpect(jsonPath("$.user.id").value(1))
                .andExpect(jsonPath("$.user.email").value("test@user.com"))
                .andReturn().getResponse().getContentAsString();

        String id = response.split("\"id\":")[1].split(",")[0];

        mockMvc.perform(get("/api/orders/" + id)
                        .header("X-User-Id", "1")
                        .header("X-User-Roles", "ROLE_USER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(Integer.parseInt(id)))
                .andExpect(jsonPath("$.user.name").value("Evgeniy"));
    }
}
