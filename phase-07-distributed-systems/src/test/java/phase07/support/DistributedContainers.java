package phase07.support;

import java.sql.SQLException;
import java.time.Duration;
import javax.sql.DataSource;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Shared disposable Testcontainers fixtures (PostgreSQL 18.0, Redis 8.10.1-alpine, Apache Kafka 3.8.0 KRaft)
 * reused within a single JVM test run to avoid cold container restarts across topics.
 */
public final class DistributedContainers {

    private static PostgreSQLContainer postgres;
    private static PGSimpleDataSource dataSource;
    private static GenericContainer<?> redis;
    private static KafkaContainer kafka;

    private DistributedContainers() {
    }

    public static synchronized DataSource postgresDataSource() {
        ensurePostgres();
        return dataSource;
    }

    public static synchronized void resetPostgres(String schemaSql, String seedSql) throws SQLException {
        ensurePostgres();
        try (var conn = dataSource.getConnection(); var stmt = conn.createStatement()) {
            stmt.execute("DROP SCHEMA public CASCADE");
            stmt.execute("CREATE SCHEMA public");
            if (schemaSql != null && !schemaSql.isBlank()) {
                stmt.execute(schemaSql);
            }
            if (seedSql != null && !seedSql.isBlank()) {
                stmt.execute(seedSql);
            }
        }
    }

    public static synchronized String redisUri() {
        if (redis == null) {
            GenericContainer<?> container = new GenericContainer<>(
                    DockerImageName.parse("public.ecr.aws/docker/library/redis:8.10.1-alpine")
                            .asCompatibleSubstituteFor("redis"))
                    .withExposedPorts(6379)
                    .waitingFor(Wait.forListeningPort().withStartupTimeout(Duration.ofSeconds(60)));
            container.start();
            Runtime.getRuntime().addShutdownHook(new Thread(container::stop));
            redis = container;
        }
        return "redis://" + redis.getHost() + ":" + redis.getMappedPort(6379);
    }

    public static synchronized String kafkaBootstrapServers() {
        if (kafka == null) {
            KafkaContainer container = new KafkaContainer(
                    DockerImageName.parse("apache/kafka-native:3.8.0"))
                    .withStartupTimeout(Duration.ofSeconds(120));
            container.start();
            Runtime.getRuntime().addShutdownHook(new Thread(container::stop));
            kafka = container;
        }
        return kafka.getBootstrapServers();
    }

    private static void ensurePostgres() {
        if (postgres == null) {
            PostgreSQLContainer container = new PostgreSQLContainer("postgres:18.0")
                    .waitingFor(Wait.forListeningPort().withStartupTimeout(Duration.ofSeconds(120)));
            container.start();
            Runtime.getRuntime().addShutdownHook(new Thread(container::stop));
            PGSimpleDataSource ds = new PGSimpleDataSource();
            ds.setURL(container.getJdbcUrl());
            ds.setUser(container.getUsername());
            ds.setPassword(container.getPassword());
            postgres = container;
            dataSource = ds;
        }
    }
}
