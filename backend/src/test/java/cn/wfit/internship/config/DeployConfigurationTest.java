package cn.wfit.internship.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DeployConfigurationTest {

    @Test
    void composeAndExampleEnvironmentCanStartBackend() throws Exception {
        Path root = Path.of("..").toAbsolutePath().normalize();
        String compose = Files.readString(root.resolve("deploy/docker-compose.yml"));
        String envExample = Files.readString(root.resolve("deploy/.env.example"));
        String application = Files.readString(Path.of("src/main/resources/application.yml"));
        String nginx = Files.readString(root.resolve("frontend/nginx.conf"));

        assertTrue(compose.contains("MYSQL_URL: jdbc:mysql://mysql"),
                "compose must provide a container-reachable MYSQL_URL");
        assertTrue(application.contains("${MYSQL_URL:"),
                "application must read MYSQL_URL");
        assertTrue(envExample.lines()
                        .filter(line -> line.startsWith("JWT_SECRET="))
                        .anyMatch(line -> line.substring("JWT_SECRET=".length()).trim().length() >= 32),
                "example JWT secret must be at least 32 bytes");
        assertTrue(nginx.contains("client_max_body_size"),
                "nginx must allow backend-sized uploads");
    }
}
