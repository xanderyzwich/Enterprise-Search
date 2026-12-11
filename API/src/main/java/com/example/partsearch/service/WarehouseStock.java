package com.example.partsearch.service;

/** Stock of one part in the warehouse, read on demand (it is not part of the search results). */
public record WarehouseStock(String skuCode, String name, int warehouse) {
}
