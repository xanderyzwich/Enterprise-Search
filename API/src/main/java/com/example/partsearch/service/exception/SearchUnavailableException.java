package com.example.partsearch.service.exception;

/** Search cannot run now because the index cannot answer. The caller may try again later. */
public class SearchUnavailableException extends RuntimeException {

	public SearchUnavailableException(String message, Throwable cause) {
		super(message, cause);
	}

}
