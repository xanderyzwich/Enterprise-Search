package com.example.partsearch.controller;

import com.example.partsearch.service.InventoryService;
import com.example.partsearch.service.WarehouseStock;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints about one part. The browser sees them under {@code /api}. */
@RestController
class SkuController {

	private final InventoryService inventory;

	SkuController(InventoryService inventory) {
		this.inventory = inventory;
	}

	/** Loaded only when the shopper presses "Check warehouse inventory". */
	@GetMapping("/sku/warehouse-check/{code}")
	WarehouseCheckResponse warehouseCheck(@PathVariable String code) {
		WarehouseStock stock = inventory.warehouseCheck(code);
		return new WarehouseCheckResponse(stock.skuCode(), stock.name(), stock.warehouse());
	}

}
