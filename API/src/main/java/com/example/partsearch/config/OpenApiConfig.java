package com.example.partsearch.config;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.example.partsearch.service.dto.Part;
import com.example.partsearch.service.dto.Suggestion;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The header of the OpenAPI description. See API/README.md, "OpenAPI". */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

	/**
	 * The fields the API may leave out, by schema name. Every other field of a response is
	 * always sent, so the generated TypeScript type does not make it optional. A new field is
	 * required unless it is added here.
	 */
	static final Map<String, Set<String>> OPTIONAL_FIELDS = Map.of(
			"Item", Set.of("snippet"),
			"SearchResponse", Set.of("debug"),
			"Suggestion", Set.of("skuCode"),
			// An error has only the fields the handler sets.
			"ProblemResponse", Set.of("type", "title", "status", "detail", "code", "retryable"));

	@Bean
	OpenAPI partSearchApi() {
		return new OpenAPI()
				.info(new Info().title("Part search API").version("1.0.0")
						.description("Search over the part catalog, and the warehouse stock of one part."))
				// The browser calls /api/..., and the proxy removes /api before the request reaches the API.
				.addServersItem(new Server().url("/api").description("Through the frontend proxy"));
	}

	/** Marks the fields of every schema as required, except the optional ones. */
	@Bean
	OpenApiCustomizer requiredFields() {
		return openApi -> openApi.getComponents().getSchemas().forEach((name, schema) -> {
			if (schema.getProperties() == null) {
				return;
			}
			Set<String> optional = OPTIONAL_FIELDS.getOrDefault(name, Set.of());
			// Sorted, so the file does not change between runs.
			Set<String> fields = ((Map<String, ?>) schema.getProperties()).keySet();
			List<String> required = fields.stream().filter(f -> !optional.contains(f)).sorted()
					.collect(Collectors.toList());
			schema.setRequired(required.isEmpty() ? null : required);
		});
	}

}
