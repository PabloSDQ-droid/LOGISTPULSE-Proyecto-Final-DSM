package com.logistpulse.lab.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:actuator-security-http;DB_CLOSE_DELAY=-1",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "lab.security.enabled=true",
                "lab.security.api-keys=reader:actuator-reader-test-key:read;writer:actuator-writer-test-key:write",
                "lab.security.rate-limit.enabled=false",
                "lab.outbox.interval-ms=3600000"
        }
)
class ActuatorSecurityTest {

    private static final String READER = "actuator-reader-test-key";
    private static final String WRITER = "actuator-writer-test-key";

    @Value("${local.server.port}")
    private int port;

    private HttpResponse<String> get(String path, String key) throws Exception {
        var builder = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + port + path)
        ).timeout(Duration.ofSeconds(10)).GET();

        if (key != null) {
            builder.header("X-Api-Key", key);
        }

        try (var client = HttpClient.newHttpClient()) {
            return client.send(
                    builder.build(), HttpResponse.BodyHandlers.ofString()
            );
        }
    }

    @Test
    void healthEsPublicoSinDetallesInternos() throws Exception {
        var response = get("/actuator/health", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body())
                .contains("\"status\"")
                .doesNotContain("\"components\"", "\"details\"");
    }

    @Test
    void otrosEndpointsExigenClave() throws Exception {
        for (String path : new String[]{
                "/actuator",
                "/actuator/info",
                "/actuator/metrics",
                "/actuator/prometheus"
        }) {
            var response = get(path, null);

            assertThat(response.statusCode()).as(path).isEqualTo(401);
            assertThat(response.headers().firstValue("WWW-Authenticate"))
                    .hasValue("ApiKey realm=\"logistpulse\"");
            assertThat(response.body()).contains("UNAUTHORIZED");
        }
    }

    @Test
    void claveDesconocidaEsRechazada() throws Exception {
        var response = get("/actuator/prometheus", "clave-invalida-de-prueba");

        assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void claveDeLecturaPermiteConsultarActuator() throws Exception {
        for (String path : new String[]{
                "/actuator/info", "/actuator/metrics"
        }) {
            assertThat(get(path, READER).statusCode())
                    .as(path)
                    .isEqualTo(200);
        }

        var response = get("/actuator/prometheus", READER);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("jvm_memory_used_bytes");
        assertThat(response.headers().firstValue("Cache-Control"))
                .hasValue("no-store");
    }

    @Test
    void claveSoloDeEscrituraNoPuedeLeerMetricas() throws Exception {
        var response = get("/actuator/metrics", WRITER);

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.body()).contains("FORBIDDEN");
    }

    @Test
    void rutasCodificadasNoEvitanLaProteccion() throws Exception {
        for (String path : new String[]{
                "/%61ctuator/prometheus",
                "/actuator/%70rometheus",
                "/actuator;x=1/prometheus"
        }) {
            assertThat(get(path, null).statusCode())
                    .as(path)
                    .isBetween(400, 499);
        }
    }

    @Test
    void autenticacionDeLaApiSigueFuncionando() throws Exception {
        assertThat(get("/api/orders", null).statusCode()).isEqualTo(401);
        assertThat(get("/api/orders", READER).statusCode()).isEqualTo(200);
    }
}