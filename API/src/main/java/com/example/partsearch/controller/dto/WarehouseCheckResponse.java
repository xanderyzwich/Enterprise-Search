package com.example.partsearch.controller.dto;

/** The JSON of {@code GET /sku/warehouse-check/{code}}. */
public record WarehouseCheckResponse(String skuCode, String name, int warehouse) {
}
