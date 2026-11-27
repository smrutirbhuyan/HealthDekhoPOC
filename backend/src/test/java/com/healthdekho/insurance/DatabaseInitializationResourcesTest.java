package com.healthdekho.insurance;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class DatabaseInitializationResourcesTest {

    @Test
    void suppliedSchemaAndDataInitializeOnlyInDevelopment() throws Exception {
        Path root = Path.of(System.getProperty("basedir", "."));
        String application = Files.readString(
                root.resolve("src/main/resources/application.yml"), StandardCharsets.UTF_8);
        String development = Files.readString(
                root.resolve("src/main/resources/application-dev.yml"), StandardCharsets.UTF_8);
        String production = Files.readString(
                root.resolve("src/main/resources/application-prod.yml"), StandardCharsets.UTF_8);
        String test = Files.readString(
                root.resolve("src/test/resources/application-test.yml"), StandardCharsets.UTF_8);
        String schemaSql = Files.readString(
                root.resolve("src/main/resources/schema.sql"), StandardCharsets.UTF_8);
        String dataSql = Files.readString(
                root.resolve("src/main/resources/data.sql"), StandardCharsets.UTF_8);
        Path schema = root.resolve("src/main/resources/schema.sql");
        Path data = root.resolve("src/main/resources/data.sql");

        assertTrue(application.contains("mode: never"));
        assertTrue(application.contains("ddl-auto: validate"));
        assertTrue(development.contains("optional:file:../.env[.properties]"));
        assertTrue(development.contains("optional:file:.env[.properties]"));
        assertTrue(development.contains("mode: always"));
        assertTrue(development.contains("schema-locations: classpath:schema.sql"));
        assertTrue(development.contains("data-locations: classpath:data.sql"));
        assertTrue(production.contains("mode: never"));
        assertTrue(production.contains("url: ${DATABASE_URL:${SPRING_DATASOURCE_URL}}"));
        assertTrue(production.contains("username: ${DATABASE_USERNAME:${SPRING_DATASOURCE_USERNAME}}"));
        assertTrue(production.contains("password: ${DATABASE_PASSWORD:${SPRING_DATASOURCE_PASSWORD}}"));
        assertTrue(test.contains("mode: never"));
        assertTrue(schemaSql.contains("CREATE TABLE IF NOT EXISTS customers"));
        assertTrue(schemaSql.contains("CREATE TABLE IF NOT EXISTS insurance_claims"));
        assertTrue(dataSql.contains("'rahul@gmail.com'"));
        assertTrue(dataSql.contains("ON CONFLICT (claim_number) DO NOTHING"));
        assertTrue(Files.exists(schema));
        assertTrue(Files.exists(data));
    }
}
