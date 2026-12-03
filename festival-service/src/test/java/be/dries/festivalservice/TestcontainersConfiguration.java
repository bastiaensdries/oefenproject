package be.dries.festivalservice;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Starts a real MySQL container for the integration tests and wires it into the application
 * through @ServiceConnection, so tests never touch the dev database.
 * Spring manages the lifecycle of container beans: they start before all other beans and stop
 * after the application context is destroyed. Because the context is cached per configuration,
 * the container starts once per test run instead of once per test class.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    /**
     * Pinned to the same image as docker-compose.dev.yml so tests run against a known version.
     */
    @Bean
    @ServiceConnection
    MySQLContainer mysqlContainer() {
        return new MySQLContainer(DockerImageName.parse("mysql:8.4"))
                .withDatabaseName("festivaldb");
    }
}
