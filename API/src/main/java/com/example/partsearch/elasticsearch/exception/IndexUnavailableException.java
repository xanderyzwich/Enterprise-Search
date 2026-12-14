package com.example.partsearch.elasticsearch.exception;

/**
 * The index cannot answer right now: Elasticsearch is down or overloaded, or the {@code parts}
 * alias does not exist yet. Trying again later can work. A rejected query is not this: it is a bug.
 */
public class IndexUnavailableException extends RuntimeException {

	public IndexUnavailableException(String message, Throwable cause) {
		super(message, cause);
	}

}
