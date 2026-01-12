package br.com.assinaturas.integration;

import io.restassured.RestAssured;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
public abstract class BaseIT {

    @LocalServerPort
    protected int port;

    @Container
    protected static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
        .withDatabaseName("assinaturas_test")
        .withUsername("test")
        .withPassword("test")
        .waitingFor(Wait.forListeningPort())
        .withReuse(true);

    @Container
    protected static final RabbitMQContainer rabbitmq = new RabbitMQContainer(
        DockerImageName.parse("rabbitmq:3-management-alpine"))
        .waitingFor(Wait.forLogMessage(".*Server startup complete.*", 1))
        .withReuse(true);

    @Container
    protected static final GenericContainer<?> redis = new GenericContainer<>(
        DockerImageName.parse("redis:7-alpine"))
        .withExposedPorts(6379)
        .waitingFor(Wait.forListeningPort())
        .withReuse(true);

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.rabbitmq.host", rabbitmq::getHost);
        registry.add("spring.rabbitmq.port", rabbitmq::getAmqpPort);
        registry.add("spring.rabbitmq.username", rabbitmq::getAdminUsername);
        registry.add("spring.rabbitmq.password", rabbitmq::getAdminPassword);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        registry.add("spring.cache.type", () -> "redis");
        registry.add("app.payment.gateway.mode", () -> System.getProperty("payment.mode", "ALWAYS_SUCCESS"));
        registry.add("app.payment.gateway.max-failures-before-success", () -> System.getProperty("payment.max.failures.before.success", "0"));
        
        String publicKeyBase64 = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA1lntFTMKbdfBxBRq+sPl/RAWpTF+f4w7F2xpJDyg1aYijRX97mRQXMqUU6Z50IFa2f/XE4bFTNfQvFly6Wlz87vpH5clNbgKK+kHL6YcaY83mKxUCZe9zBJM8ZrWHfkzU1lsijaefvpNXhXJUVeqVxltJGQFSe48vw0i5IOgkObo9tvIGyYhXjcguR65zBQxE8ZUBQnu1mCCY+TUgpjkUx7rCE1tcV3o8eB6pNYsWkzAaixWy0TNe5mkQMQR3eq3biKT4sBHMP8Pp4JQBuydWTSTWVBArPedM1iRsltiIB0+jPlGwjg4AR/6Jx4qesjrg63DUkR9U1JBt6JslkIi8QIDAQAB";
        String privateKeyBase64 = "MIIEvQIBADANBgkqhkiG9w0BAQEFAASCBKcwggSjAgEAAoIBAQDWWe0VMwpt18HEFGr6w+X9EBalMX5/jDsXbGkkPKDVpiKNFf3uZFBcypRTpnnQgVrZ/9cThsVM19C8WXLpaXPzu+kflyU1uAor6QcvphxpjzeYrFQJl73MEkzxmtYd+TNTWWyKNp5++k1eFclRV6pXGW0kZAVJ7jy/DSLkg6CQ5uj228gbJiFeNyC5HrnMFDETxlQFCe7WYIJj5NSCmORTHusITW1xXejx4Hqk1ixaTMBqLFbLRM17maRAxBHd6rduIpPiwEcw/w+nglAG7J1ZNJNZUECs950zWJGyW2IgHT6M+UbCODgBH/onHip6yOuDrcNSRH1TUkG3omyWQiLxAgMBAAECggEAD5qIvG4UgIYABDjTR9FqZNdeuqRFd936sDwTVFC4iYz4P2p+K3QweGzDyuoXvIKqHSv3WWPKaYtdVdSyHYUwbGn9sK/FROmSjfs+62xNba7ABpRm4rLh3WDoqn7RvulU3+im0tHijE5GwwZVex8lVoVSkV9ZljXqRKMdauKdFecjKoq6a+yAnNUs671YQDwbUo8dU5vwV0sglw63oY+Dyfd6BXFRtgKPenSGsqVO11agYBZd75WwzkiJ3hYfnbhP2vq1fHjyCKvxQ4pWiEKuPigBiyVysuIKzowwTubgm7I4muyeA4XGZJJnUyJ+kKnc3QWCrR0l5n63lkzJhERQMQKBgQDub/0sY84Md2g5jEvfFP4BPjDVYv4m56FEXj3O1gAH9/BJfycEmM0TuNYrX0n5SMFOVOTwudaEBipNbbjfd779JG/lyRdh5YMVGtrhg/JWiXuHLJJx1FPoB4jfzBSk9kFh/hoAVBQIaC+IO3CUTKCUaMTDhzw/K9GqGqWd+FNTOQKBgQDmI8O9ZK817MoPW5noaF/mT46oux4z255r/FNsNET4jkCl6dPimNRdc76SxGMOXtSqxvZKNSKNIDQvGHsN6yGs/cdQd3Yvs7iC0hyippi/sKdQxXWMnJSlUrcc4UM10JczTj1inwmI4gyHP6A9x6S1xKUAPhbgvMdu0Spf4s01eQKBgEV3z1VdhqzPJUiO/ZPzM8X87pFdFBsVpUCcDHn0k3G+5P0k1KNcOXOjiJJ+YrkEX32I8mLIYh15Bl4kt5Yz9ysdsJRMMEnPao99kYPew34+9ASAEfKkIAYcG97IQMOHE6mPNNgfpu6EHEUevEAYyzgyBhHJlt340E81EEekD/LRAoGBAOLSPQldQpKTXlLkpTw6IsqLfr8uLQZPXkRv3Ii4u4F+MplTbFHY7vVsLlfY1whCzrfCgNuCoxsUsln4ds+w/u/Q77CPDRzWtPO6wh5MtB+5rC4fb0u2x4ppi7AbFHLlsyAN7NJWjL8si8yBGR3KtruvpDApAcNeS/EclfcLQdWBAoGAf+Cuv8L8HwaYtHQz5s2KLYXfnYl7FXB+qo4Yub7gCUn+Z6hYHagC4mhbVNXXdhyJzQ+VIBrdko5Sq9/KK+NgQgRIRkKJW29NaPBiF0RojPUOpymCDCtFenSWO0K1CVHzFY3GIF9DHkDJ6AcVAYJ4NmpmPmGmcTKz7yfpD7wWIWw=";
        
        registry.add("JWT_PUBLIC_KEY_BASE64", () -> publicKeyBase64);
        registry.add("JWT_PRIVATE_KEY_BASE64", () -> privateKeyBase64);
        registry.add("JWT_AUDIENCE", () -> "assinaturas-api");
    }

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.baseURI = "http://localhost";
        System.setProperty("JWT_ISSUER_URI", "http://localhost:" + port);
    }
}

