package org.example.inventory.product;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:inventory-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=true"
})
@AutoConfigureMockMvc
class ProductApiTest {
    private static final String PRODUCTS = "/api/v1/products";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProductRepository repository;

    @BeforeEach
    void clearTestProducts() {
        repository.deleteAllInBatch();
    }

    @Test
    void createsListsUpdatesAndDeletesProducts() throws Exception {
        mvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":20,"name":"Monitor","price":19.99,"quantity":2}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost" + PRODUCTS + "/20"))
                .andExpect(jsonPath("$.id").value(20));

        repository.saveAndFlush(new Product(10, "Cable", new BigDecimal("2.00"), 3));
        mvc.perform(get(PRODUCTS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[1].id").value(20));
        mvc.perform(get(PRODUCTS + "/20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(19.99));

        mvc.perform(put(PRODUCTS + "/20").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Display","price":99999999.99,"quantity":0}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Display"));
        assertThat(repository.findById(20).orElseThrow().toResponse().price())
                .isEqualTo(new BigDecimal("99999999.99"));

        mvc.perform(delete(PRODUCTS + "/20")).andExpect(status().isNoContent());
        mvc.perform(get(PRODUCTS + "/20")).andExpect(status().isNotFound());
    }

    @Test
    void duplicateIdReturnsConflictAndPreservesExistingRow() throws Exception {
        repository.saveAndFlush(new Product(20, "Original", new BigDecimal("19.99"), 2));

        mvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":20,"name":"Replacement","price":0,"quantity":0}
                                """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));

        assertThat(repository.findById(20).orElseThrow().toResponse())
                .isEqualTo(new ProductResponse(20, "Original", new BigDecimal("19.99"), 2));
    }

    @Test
    void rejectsInvalidFieldsWithStructuredErrors() throws Exception {
        mvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":0,"name":" ","price":0.001,"quantity":-1}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.length()").value(4));
        assertThat(repository.count()).isZero();
    }

    @Test
    void rejectsMalformedJsonAndInvalidPathIds() throws Exception {
        mvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(get(PRODUCTS + "/0"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void rejectsFractionalQuantityAndAttemptsToChangeAnId() throws Exception {
        mvc.perform(post(PRODUCTS).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":20,"name":"Cable","price":1,"quantity":1.5}
                                """))
                .andExpect(status().isBadRequest());
        mvc.perform(put(PRODUCTS + "/20").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"id":21,"name":"Cable","price":1,"quantity":1}
                                """))
                .andExpect(status().isBadRequest());
        assertThat(repository.count()).isZero();
    }

    @Test
    void returnsNotFoundForUpdateAndDeleteOfMissingProducts() throws Exception {
        mvc.perform(put(PRODUCTS + "/50").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Missing","price":1,"quantity":0}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(delete(PRODUCTS + "/50")).andExpect(status().isNotFound());
        assertThat(repository.count()).isZero();
    }
}
