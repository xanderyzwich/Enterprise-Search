package com.example.partsearch.service.dto;

import java.util.List;

/** The values a shopper can pick for a vehicle, given what they have picked so far. */
public record VehicleOptions(List<String> makes, List<String> models, List<String> engines) {
}
