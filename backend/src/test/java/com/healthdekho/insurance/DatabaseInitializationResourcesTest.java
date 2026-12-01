package com.healthdekho.insurance;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseInitializationResourcesTest {

    @Test
    void initializesTheCanonicalSchemaRepeatably() throws Exception {
        Path root = Path.of(System.getProperty("basedir", "."));
        String schema = Files.readString(root.resolve("src/main/resources/schema.sql"), StandardCharsets.UTF_8);
        String data = Files.readString(root.resolve("src/main/resources/data.sql"), StandardCharsets.UTF_8);
        String application = Files.readString(root.resolve("src/main/resources/application.yml"), StandardCharsets.UTF_8);
        String productionApplication = Files.readString(
                root.resolve("src/main/resources/application-prod.yml"), StandardCharsets.UTF_8);
        String testApplication = Files.readString(root.resolve("src/test/resources/application-test.yml"), StandardCharsets.UTF_8);
        String pom = Files.readString(root.resolve("pom.xml"), StandardCharsets.UTF_8);

        assertTrue(schema.contains("date_of_birth DATE NOT NULL CHECK (date_of_birth <= CURRENT_DATE)"));
        assertTrue(schema.contains("CREATE UNIQUE INDEX IF NOT EXISTS uq_customer_email_lower ON customer(lower(email))"));
        assertTrue(schema.contains("preferred_term VARCHAR(50)"));
        assertTrue(schema.contains("suitability VARCHAR(20) NOT NULL CHECK (suitability IN ('HIGH', 'MEDIUM', 'LOW'))"));
        assertTrue(schema.contains("CREATE SEQUENCE IF NOT EXISTS policy_number_seq START WITH 1"));
        assertFalse(schema.contains("request_idempotency_key"));
        assertFalse(schema.contains("payment_period"));
        assertFalse(schema.contains("penalty_paid_amount"));
        assertTrue(data.contains("ON CONFLICT (product_code) DO NOTHING"));
        assertTrue(application.contains("default: dev"));
        assertTrue(application.contains("active: ${ACTIVE_PROFILES:dev}"));
        assertTrue(application.contains("mode: always"));
        assertTrue(application.contains("ddl-auto: validate"));
        assertTrue(productionApplication.contains("ddl-auto: validate"));
        assertTrue(productionApplication.contains("mode: never"));
        assertFalse(productionApplication.contains("classpath:schema.sql"));
        assertTrue(productionApplication.contains("maximum-pool-size: 2"));
        assertTrue(productionApplication.contains("minimum-idle: 1"));
        assertTrue(productionApplication.contains("aws-secretsmanager:${SECRET_NAME}"));
        assertTrue(productionApplication.contains("static: ${AWS_REGION}"));
        assertTrue(productionApplication.contains("url: ${SPRING_DATASOURCE_URL}"));
        assertTrue(productionApplication.contains("username: ${SPRING_DATASOURCE_USERNAME}"));
        assertTrue(productionApplication.contains("password: ${SPRING_DATASOURCE_PASSWORD}"));
        assertFalse(productionApplication.contains("demo-reset.sql"));
        assertFalse(Files.exists(root.resolve("src/main/resources/demo-reset.sql")));
        assertTrue(testApplication.contains("mode: never"));
        assertFalse(pom.toLowerCase().contains("flyway"));
        assertFalse(Files.exists(root.resolve("src/main/resources/db/migration")));

        try (Connection connection = DriverManager.getConnection(
                "jdbc:h2:mem:canonical_schema;MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
             Statement statement = connection.createStatement()) {
            runSchema(connection, schema);
            runSchema(connection, schema);
            assertColumnExists(connection.getMetaData(), "AI_RECOMMENDATION_REQUEST", "PREFERRED_TERM");
            assertColumnExists(connection.getMetaData(), "PREMIUM_PAYMENT", "PENALTY_AMOUNT");
            assertColumnMissing(connection.getMetaData(), "PREMIUM_PAYMENT", "PAYMENT_PERIOD");
            assertColumnMissing(connection.getMetaData(), "PREMIUM_PAYMENT", "REQUEST_IDEMPOTENCY_KEY");
            assertColumnMissing(connection.getMetaData(), "PREMIUM_INSTALLMENT", "PENALTY_PAID_AMOUNT");

            SQLException invalidDate = Assertions.assertThrows(SQLException.class, () ->
                    statement.executeUpdate("INSERT INTO customer "
                            + "(email, password_hash, full_name, date_of_birth, phone, status, created_at, updated_at) "
                            + "VALUES ('future@example.com', 'hash', 'Future Customer', DATE '2999-01-01', "
                            + "'1234567890', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)"));
            assertTrue(invalidDate.getMessage().toLowerCase().contains("check"));
        }
    }

    private static void runSchema(Connection connection, String schema) throws Exception {
        String h2CompatibleSchema = schema
                .replace("TIMESTAMPTZ", "TIMESTAMP WITH TIME ZONE")
                .replace("ON customer(lower(email))", "ON customer(email)");
        ScriptUtils.executeSqlScript(connection, new ByteArrayResource(h2CompatibleSchema.getBytes(StandardCharsets.UTF_8)));
    }

    private static void assertColumnExists(DatabaseMetaData metadata, String table, String column) throws Exception {
        try (ResultSet columns = metadata.getColumns(null, null, table, column)) {
            assertTrue(columns.next(), table + "." + column + " should exist");
        }
    }

    private static void assertColumnMissing(DatabaseMetaData metadata, String table, String column) throws Exception {
        try (ResultSet columns = metadata.getColumns(null, null, table, column)) {
            assertFalse(columns.next(), table + "." + column + " should not exist");
        }
    }
}
