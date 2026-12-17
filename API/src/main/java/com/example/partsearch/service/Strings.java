package com.example.partsearch.service;

/** Small text helpers that two services share. */
final class Strings {

	/** Text with no characters other than spaces is the same as no text. Other text loses the spaces around it. */
	static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

	private Strings() {
	}

}
