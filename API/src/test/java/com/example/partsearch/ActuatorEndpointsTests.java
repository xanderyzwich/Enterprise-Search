package com.example.partsearch;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
		"management.server.port=0",
		// Test contexts switch metric exporters off by default; this test needs Prometheus.
		"management.defaults.metrics.export.enabled=true",
		"management.prometheus.metrics.export.enabled=true" })
class ActuatorEndpointsTests {

	private final HttpClient client = HttpClient.newHttpClient();

	@Value("${local.server.port}")
	private int serverPort;

	@Value("${local.management.port}")
	private int managementPort;

	@Test
	void probesAreOnThePublicPort() throws Exception {
		assertThat(get(serverPort, "/livez").statusCode()).isEqualTo(200);
		HttpResponse<String> readiness = get(serverPort, "/readyz");
		assertThat(readiness.statusCode()).isEqualTo(200);
		assertThat(readiness.body()).contains("\"UP\"");
	}

	@Test
	void readinessIncludesTheDataStoresButLivenessDoesNot() throws Exception {
		assertThat(get(managementPort, "/actuator/health/readiness").body()).contains("db", "elasticsearch");
		assertThat(get(managementPort, "/actuator/health/liveness").body()).doesNotContain("db", "elasticsearch");
	}

	@Test
	void operationsEndpointsAreOnTheManagementPortOnly() throws Exception {
		assertThat(get(managementPort, "/actuator/prometheus").statusCode()).isEqualTo(200);
		assertThat(get(managementPort, "/actuator/metrics").statusCode()).isEqualTo(200);
		assertThat(get(managementPort, "/actuator/info").body()).contains("\"build\"");
		assertThat(get(serverPort, "/actuator/health").statusCode()).isEqualTo(404);
		assertThat(get(serverPort, "/actuator/prometheus").statusCode()).isEqualTo(404);
	}

	@Test
	void sensitiveEndpointsAreNotExposed() throws Exception {
		assertThat(get(managementPort, "/actuator/env").statusCode()).isEqualTo(404);
		assertThat(get(managementPort, "/actuator/heapdump").statusCode()).isEqualTo(404);
		assertThat(get(managementPort, "/actuator/shutdown").statusCode()).isEqualTo(404);
	}

	private HttpResponse<String> get(int port, String path) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build();
		return client.send(request, HttpResponse.BodyHandlers.ofString());
	}

}
