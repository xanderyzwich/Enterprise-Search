package com.example.partsearch.service.dto;

/** One line of the type-ahead list. {@code skuCode} is set only for a part. */
public record Suggestion(Type type, String text, String skuCode) {

	public enum Type {
		CATEGORY, BRAND, PART
	}

}
