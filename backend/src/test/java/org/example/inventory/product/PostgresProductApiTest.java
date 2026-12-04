package org.example.inventory.product;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Testcontainers
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true",
        "spring.flyway.baseline-on-migrate=true",
        "spring.sql.init.mode=never"
})
@AutoConfigureMockMvc
class PostgresProductApiTest {
    private static final String PRODUCTS = "/api/v1/products";

    @Test
    void persistsMetadataAndPreservesItOnLegacyUpdates() throws Exception {
        mvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content("""
                {"id":29,"name":"Drucksensor","price":0.29,"quantity":3,"category":"SENSORS","minimumStock":4}
                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("SENSORS"))
                .andExpect(jsonPath("$.minimumStock").value(4));
        mvc.perform(put(PRODUCTS + "/29").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"Drucksensor","price":0.29,"quantity":4}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category").value("SENSORS"))
                .andExpect(jsonPath("$.minimumStock").value(4));
        mvc.perform(put(PRODUCTS + "/29").contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"Drucksensor","price":0.29,"quantity":4,"category":"PNEUMATICS","minimumStock":0}
                """))
                .andExpect(status().isOk());
        assertThat(service.get(29)).isEqualTo(
                new ProductResponse(29, "Drucksensor", new BigDecimal("0.29"), 4, ProductCategory.PNEUMATICS, 0));
    }

    @Test
    void defaultsLegacyCreatesAndRejectsInvalidMetadata() throws Exception {
        mvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content("""
                {"id":29,"name":"Altbestand","price":2.00,"quantity":3}
                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("OTHER"))
                .andExpect(jsonPath("$.minimumStock").value(0));
        for (String invalid : java.util.List.of(
                "\"category\":\"UNKNOWN\"", "\"category\":1", "\"minimumStock\":-1", "\"minimumStock\":1.5")) {
            mvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"id\":30,\"name\":\"Ungültig\",\"price\":2,\"quantity\":3," + invalid + "}"))
                    .andExpect(status().isBadRequest());
            mvc.perform(put(PRODUCTS + "/29").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"Ungültig\",\"price\":2,\"quantity\":3," + invalid + "}"))
                    .andExpect(status().isBadRequest());
        }
        assertThat(service.list()).containsExactly(new ProductResponse(29, "Altbestand", new BigDecimal("2.00"), 3));
    }

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15")
            .withInitScript("schema.sql");

    @DynamicPropertySource
    static void bindContainerDataSource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ProductService service;

    @Autowired
    private TransactionTemplate transactions;

    @BeforeEach
    void clearContainerProducts() {
        jdbc.update("DELETE FROM public.products");
    }

    @Test
    void createsListsReadsUpdatesAndDeletesWithExactPrices() throws Exception {
        create(20, "Monitor", "99999999.99", 4);
        create(10, "Cable", "0.10", 2);
        assertThat(storedPrice(20)).isEqualTo(new BigDecimal("99999999.99"));

        mvc.perform(get(PRODUCTS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[1].id").value(20));
        mvc.perform(get(PRODUCTS + "/20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Monitor"));
        mvc.perform(put(PRODUCTS + "/20").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Display","price":0.29,"quantity":0}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Display"));
        assertThat(storedPrice(20)).isEqualTo(new BigDecimal("0.29"));

        mvc.perform(delete(PRODUCTS + "/20")).andExpect(status().isNoContent());
        mvc.perform(get(PRODUCTS + "/20")).andExpect(status().isNotFound());
        assertThat(service.list()).extracting(ProductResponse::id).containsExactly(10);
    }

    @Test
    void duplicateInsertReturnsConflictWithoutOverwritingAndLaterWritesSucceed() throws Exception {
        create(20, "Original", "19.90", 2);

        mvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":20,"name":"Replacement","price":1,"quantity":99}
                                """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));

        assertThat(service.list()).containsExactly(
                new ProductResponse(20, "Original", new BigDecimal("19.90"), 2));
        create(21, "Another", "1.20", 5);
        assertThat(storedPrice(21)).isEqualTo(new BigDecimal("1.20"));
    }

    @Test
    void invalidInputReturnsBadRequestWithoutPersistingChanges() throws Exception {
        create(20, "Original", "10.00", 2);

        mvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":0,"name":" ","price":0.001,"quantity":-1}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(4));
        mvc.perform(put(PRODUCTS + "/20").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Changed","price":100000000.00,"quantity":3}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));

        assertThat(service.list()).containsExactly(
                new ProductResponse(20, "Original", new BigDecimal("10.00"), 2));
    }

    @Test
    void missingProductReturnsNotFoundForReadUpdateAndDelete() throws Exception {
        mvc.perform(get(PRODUCTS + "/50")).andExpect(status().isNotFound());
        mvc.perform(put(PRODUCTS + "/50").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Missing","price":1,"quantity":1}
                                """))
                .andExpect(status().isNotFound());
        mvc.perform(delete(PRODUCTS + "/50")).andExpect(status().isNotFound());
        assertThat(service.list()).isEmpty();
    }

    @Test
    void flushedInsertRollsBackWithItsTransaction() {
        transactions.executeWithoutResult(transaction -> {
            service.create(new CreateProductRequest(20, "Temporary", new BigDecimal("1.23"), 4));
            assertThat(storedPrice(20)).isEqualTo(new BigDecimal("1.23"));
            transaction.setRollbackOnly();
        });

        assertThat(service.list()).isEmpty();
    }

    private void create(int id, String name, String price, int quantity) throws Exception {
        mvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":%d,"name":"%s","price":%s,"quantity":%d}
                                """.formatted(id, name, price, quantity)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id));
    }

    private BigDecimal storedPrice(int id) {
        return jdbc.queryForObject("SELECT price FROM public.products WHERE id = ?", BigDecimal.class, id);
    }
}
