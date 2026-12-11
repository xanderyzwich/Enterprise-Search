package com.example.partsearch.controller;

/** The JSON of {@code GET /sku/warehouse-check/{code}}. */
public record WarehouseCheckResponse(String skuCode, String name, int warehouse) {
}
