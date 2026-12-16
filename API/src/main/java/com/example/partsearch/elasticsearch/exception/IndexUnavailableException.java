package com.example.partsearch.elasticsearch.exception;

import java.io.IOException;

import co.elastic.clients.elasticsearch._types.ElasticsearchException;

/**
 * The index cannot answer right now: Elasticsearch is down or overloaded, or the {@code parts}
 * alias does not exist yet. Trying again later can work. A rejected query is not this: it is a bug.
 */
public class IndexUnavailableException extends RuntimeException {

	public IndexUnavailableException(String message, Throwable cause) {
		super(message, cause);
	}

	/** Elasticsearch could not be reached at all. */
	public static IndexUnavailableException unreachable(IOException cause) {
		return new IndexUnavailableException("Elasticsearch cannot be reached: " + cause.getMessage(), cause);
	}

	/**
	 * What to throw for an error answer. Down or overloaded (5xx, 429) or no index yet (404): a
	 * retry can work, so it is this exception. Anything else (such as 400 for a rejected query) is
	 * our bug and stays the plain error.
	 */
	public static RuntimeException from(ElasticsearchException error) {
		boolean retryCanWork = error.status() >= 500 || error.status() == 429 || error.status() == 404;
		if (retryCanWork) {
			return new IndexUnavailableException("Elasticsearch answered " + error.status() + ": " + error.getMessage(), error);
		}

		return error;
	}

}
