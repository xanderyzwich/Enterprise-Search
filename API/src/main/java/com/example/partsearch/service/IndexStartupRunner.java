package com.example.partsearch.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Builds the index at startup when {@code search.index.on-startup} says so:
 * {@code never}, {@code if-missing} (the default: only when the alias does not exist) or
 * {@code always}. A failure is logged and does not stop the API; {@code /readyz} then shows
 * the index problem through the Elasticsearch check.
 */
@Component
class IndexStartupRunner implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(IndexStartupRunner.class);

	private final IndexService indexService;

	private final String mode;

	IndexStartupRunner(IndexService indexService, @Value("${search.index.on-startup:if-missing}") String mode) {
		this.indexService = indexService;
		this.mode = mode;
	}

	@Override
	public void run(ApplicationArguments args) {
		switch (mode) {
			case "never" -> log.info("Index build at startup is off (search.index.on-startup=never)");
			case "always" -> build();
			case "if-missing" -> {
				if (indexService.isMissing()) {
					build();
				}
				else {
					log.info("Index alias exists, not rebuilding (search.index.on-startup=if-missing)");
				}
			}
			default -> throw new IllegalStateException(
					"search.index.on-startup must be never, if-missing or always, not '" + mode + "'");
		}
	}

	private void build() {
		try {
			indexService.rebuild();
		}
		catch (RuntimeException e) {
			log.error("The index was not built. The API keeps running without search.", e);
		}
	}

}
