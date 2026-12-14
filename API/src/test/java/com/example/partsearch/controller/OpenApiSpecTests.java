package com.example.partsearch.controller;

import com.example.partsearch.config.OpenApiConfig;
import com.example.partsearch.controller.advice.ApiExceptionHandler;
import com.example.partsearch.service.InventoryService;
import com.example.partsearch.service.SearchService;
import com.example.partsearch.service.SuggestionService;
import com.example.partsearch.service.VehicleService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Keeps {@code API/openapi.json} in step with the controllers. The file is the contract the
 * frontend types are built from.
 *
 * <p>By default the test fails when the file is out of date. Run it with
 * {@code -Dopenapi.write=true} to rewrite the file ({@code API/scripts/generate-openapi.sh} does
 * this). It needs no database and no Elasticsearch: the services are mocks, because the
 * description comes from the controllers and the response records only.
 */
// No controller list: every controller is part of the description. A new controller needs its
// service mocked below, and the test fails until it is, so an endpoint cannot be left out by mistake.
@WebMvcTest
@ImportAutoConfiguration({ SpringDocConfiguration.class, SpringDocConfigProperties.class,
		SpringDocWebMvcConfiguration.class })
@Import({ OpenApiConfig.class, ApiExceptionHandler.class, OpenApiSpecTests.Meters.class })
class OpenApiSpecTests {

	/** The checked-in description, relative to the API folder where Maven runs the tests. */
	private static final Path SPEC = Path.of("openapi.json");

	private static final JsonMapper PRETTY = JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT)
			.enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).build();

	@TestConfiguration(proxyBeanMethods = false)
	static class Meters {

		@Bean
		MeterRegistry meterRegistry() {
			return new SimpleMeterRegistry();
		}

	}

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private SearchService searchService;

	@MockitoBean
	private InventoryService inventoryService;

	@MockitoBean
	private VehicleService vehicleService;

	@MockitoBean
	private SuggestionService suggestionService;

	@Test
	void theCheckedInSpecMatchesTheControllers() throws Exception {
		String body = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString(StandardCharsets.UTF_8);
		JsonNode tree = PRETTY.readTree(body);
		String generated = PRETTY.writeValueAsString(sorted(tree)) + "\n";

		if (Boolean.getBoolean("openapi.write")) {
			// Write only when something changed, so a run with no change leaves the file untouched.
			if (!Files.exists(SPEC) || !Files.readString(SPEC).equals(generated)) {
				Files.writeString(SPEC, generated);
			}
			return;
		}
		assertThat(Files.exists(SPEC)).as("API/openapi.json exists").isTrue();
		assertThat(Files.readString(SPEC)).as(
				"API/openapi.json is out of date. Run ./sync-api-types.sh (or API/scripts/generate-openapi.sh) and commit the result.")
				.isEqualTo(generated);
	}

	@Test
	void everyResponseFieldIsRequiredExceptTheOptionalOnes() throws Exception {
		JsonNode schemas = PRETTY.readTree(Files.readString(SPEC)).at("/components/schemas");
		assertThat(schemas.at("/Item/required").toString()).contains("skuCode", "price", "universal")
				.doesNotContain("snippet");
		assertThat(schemas.at("/SearchResponse/required").toString()).contains("items", "facets")
				.doesNotContain("debug", "relaxation");
		assertThat(schemas.at("/Relaxation/required").toString()).contains("kind", "searchedText");
	}

	/** Sorts object keys, so the file does not depend on the order the library used. */
	private static JsonNode sorted(JsonNode node) {
		return PRETTY.valueToTree(PRETTY.convertValue(node, Object.class));
	}

}
