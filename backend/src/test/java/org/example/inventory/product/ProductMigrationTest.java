package org.example.inventory.product;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.sql.DriverManager;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class ProductMigrationTest {
    @Container
    static final PostgreSQLContainer DATABASE = new PostgreSQLContainer("postgres:15").withInitScript("schema.sql");

    @Test
    void baselinesOnlyWhenAuthorizedAndPreservesLegacyRecordsExactly() throws Exception {
        try (var connection = DriverManager.getConnection(DATABASE.getJdbcUrl(), DATABASE.getUsername(), DATABASE.getPassword());
             var sql = connection.createStatement()) {
            sql.executeUpdate("""
                    INSERT INTO public.products (id, name, price, quantity) VALUES
                        (7001, 'Alter Sensor', 0.29, 7), (7002, 'Altbestand', 99999999.99, 0)
                    """);

            var configure = Flyway.configure()
                    .dataSource(DATABASE.getJdbcUrl(), DATABASE.getUsername(), DATABASE.getPassword())
                    .schemas("public").baselineVersion("1").cleanDisabled(true);
            assertThatThrownBy(() -> configure.load().migrate()).isInstanceOf(FlywayException.class);
            Flyway migrator = configure.baselineOnMigrate(true).load();
            assertThat(migrator.migrate().migrationsExecuted).isEqualTo(1);
            assertThat(migrator.migrate().migrationsExecuted).isZero();

            try (var rows = sql.executeQuery("SELECT * FROM public.products ORDER BY id")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getInt("id")).isEqualTo(7001);
                assertThat(rows.getString("name")).isEqualTo("Alter Sensor");
                assertThat(rows.getBigDecimal("price")).isEqualTo(new BigDecimal("0.29"));
                assertThat(rows.getInt("quantity")).isEqualTo(7);
                assertThat(rows.getString("category")).isEqualTo("OTHER");
                assertThat(rows.getInt("minimum_stock")).isZero();
                assertThat(rows.next()).isTrue();
                assertThat(rows.getInt("id")).isEqualTo(7002);
                assertThat(rows.getBigDecimal("price")).isEqualTo(new BigDecimal("99999999.99"));
                assertThat(rows.getInt("quantity")).isZero();
                assertThat(rows.next()).isFalse();
            }
            assertThatThrownBy(() -> sql.executeUpdate("UPDATE public.products SET category = 'invalid' WHERE id = 7001"))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> sql.executeUpdate("UPDATE public.products SET minimum_stock = -1 WHERE id = 7001"))
                    .isInstanceOf(SQLException.class);
        }
    }
}
