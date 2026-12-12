package com.blossom.shop.catalog;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ProductInheritanceTest {

    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>(DockerImageName
                    .parse("docker.io/library/postgres:16-alpine")
                    .asCompatibleSubstituteFor("postgres"));

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @AfterAll
    static void stopDatabase() {
        POSTGRES.stop();
    }

    @Autowired
    private ProductRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void storesBothSubclassesInOneTableWithDiscriminatorValues() {
        PhysicalProduct physical = new PhysicalProduct();
        physical.setName("Trail Shoes");
        physical.setDescription("Lightweight trail shoes.");
        physical.setPrice(new BigDecimal("119.99"));
        physical.setCategory("sports");
        physical.setStock(8);
        physical.setWeightKg(new BigDecimal("0.70"));
        physical.setActive(true);

        DigitalProduct digital = new DigitalProduct();
        digital.setName("Spring Book");
        digital.setDescription("A digital book.");
        digital.setPrice(new BigDecimal("31.99"));
        digital.setCategory("books");
        digital.setStock(999);
        digital.setDownloadUrl("https://example.com/book.pdf");
        digital.setActive(true);

        repository.saveAndFlush(physical);
        repository.saveAndFlush(digital);

        List<Product> products = repository.findAll();
        assertThat(products).hasSize(2);
        assertThat(products).anySatisfy(product -> {
            assertThat(product).isInstanceOf(PhysicalProduct.class);
            assertThat(((PhysicalProduct) product).getWeightKg())
                    .isEqualByComparingTo("0.70");
        });
        assertThat(products).anySatisfy(product -> {
            assertThat(product).isInstanceOf(DigitalProduct.class);
            assertThat(((DigitalProduct) product).getDownloadUrl())
                    .isEqualTo("https://example.com/book.pdf");
        });

        List<String> types = jdbcTemplate.queryForList(
                "select type from products order by id", String.class);
        assertThat(types).containsExactly("PHYSICAL", "DIGITAL");
    }
}
