package org.acme.fixture;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.HashMap;
import java.util.Map;

/**
 * Тестовая фикстура, запускающая PostgreSQL-контейнер и настраивающая
 * соединение для тестов Quarkus.
 *
 * <p>Контейнер статический и переиспользуется между тестами в рамках JVM —
 * это ускоряет прогон, поскольку Testcontainers не поднимает БД заново
 * на каждый тестовый класс.</p>
 */
public class TestContainerFixture implements QuarkusTestResourceLifecycleManager {

    private static PostgreSQLContainer<?> postgres;
    private static boolean started = false;

    static {
        System.setProperty("testcontainers.pull.timeout", "120000");

        // Shutdown hook на случай, если Quarkus не вызовет stop() (например, kill -9)
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (postgres != null && postgres.isRunning()) {
                postgres.stop();
            }
        }));
    }

    @Override
    public Map<String, String> start() {
        synchronized (TestContainerFixture.class) {
            if (!started) {
                postgres = new PostgreSQLContainer<>(
                        DockerImageName.parse("postgres:15")
                                .asCompatibleSubstituteFor("postgres"))
                        .withDatabaseName("docs")
                        .withUsername("test")
                        .withPassword("test")
                        .withInitScript("database/init-database.sql");
                postgres.start();
                started = true;
            }
        }
        return buildConfiguration();
    }

    private Map<String, String> buildConfiguration() {
        Map<String, String> conf = new HashMap<>();

        conf.put("quarkus.datasource.db-kind", "postgresql");
        conf.put("quarkus.datasource.username", postgres.getUsername());
        conf.put("quarkus.datasource.password", postgres.getPassword());
        conf.put("quarkus.datasource.jdbc.url", postgres.getJdbcUrl());

        conf.put("quarkus.hibernate-orm.database.generation", "update");

        return conf;
    }

    @Override
    public void stop() {
        // Контейнер переиспользуется между тестами — останавливаем только через shutdown hook.
    }
}