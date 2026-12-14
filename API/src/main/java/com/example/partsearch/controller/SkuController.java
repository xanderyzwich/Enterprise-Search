package com.example.partsearch.controller;

import com.example.partsearch.controller.dto.ProblemResponse;
import com.example.partsearch.controller.dto.WarehouseCheckResponse;
import com.example.partsearch.service.InventoryService;
import com.example.partsearch.service.dto.WarehouseStock;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints about one part. The browser sees them under {@code /api}. */
@RestController
@RequiredArgsConstructor
class SkuController {

	private final InventoryService inventory;

	/** Loaded only when the shopper presses "Check warehouse inventory". */
	@Operation(operationId = "warehouseCheck", summary = "Count the units in the warehouse")
	@ApiResponse(responseCode = "200", description = "The warehouse count of the part.",
			content = @Content(mediaType = "application/json", schema = @Schema(implementation = WarehouseCheckResponse.class)))
	@ApiResponse(responseCode = "404", description = "No part has this code.",
			content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemResponse.class)))
	@ApiResponse(responseCode = "503", description = "The catalog is down. Retry later.",
			content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemResponse.class)))
	@GetMapping("/sku/warehouse-check/{code}")
	WarehouseCheckResponse warehouseCheck(@PathVariable String code) {
		WarehouseStock stock = inventory.warehouseCheck(code);
		return new WarehouseCheckResponse(stock.skuCode(), stock.name(), stock.warehouse());
	}

}
