package com.example.partsearch.service.dto;

import java.time.Duration;

/** What a rebuild of the index did. */
public record IndexResult(String index, long documents, Duration took) {
}
