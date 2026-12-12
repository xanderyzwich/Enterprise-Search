package com.example.partsearch.controller;

import java.util.List;

/** The JSON of {@code GET /vehicle/options}. */
public record VehicleOptionsResponse(List<String> makes, List<String> models, List<String> engines) {
}
