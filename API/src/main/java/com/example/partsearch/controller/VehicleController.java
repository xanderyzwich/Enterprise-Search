package com.example.partsearch.controller;

import com.example.partsearch.service.VehicleOptions;
import com.example.partsearch.service.VehicleService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The choices for the vehicle form. The browser sees the path under {@code /api}. */
@RestController
@RequiredArgsConstructor
class VehicleController {

	private final VehicleService service;

	@Operation(operationId = "vehicleOptions", summary = "List the vehicle values a shopper can pick",
			description = "Each list leaves out its own field and narrows by the other fields that are given.")
	@ApiResponse(responseCode = "200", description = "The makes, models and engines that fit what is chosen.",
			content = @Content(mediaType = "application/json", schema = @Schema(implementation = VehicleOptionsResponse.class)))
	@ApiResponse(responseCode = "400", description = "The year is not valid.",
			content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemResponse.class)))
	@ApiResponse(responseCode = "503", description = "The catalog is down. Retry later.",
			content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemResponse.class)))
	@GetMapping("/vehicle/options")
	VehicleOptionsResponse options(
			@RequestParam(required = false) String make,
			@RequestParam(required = false) String model,
			@RequestParam(required = false) Integer year,
			@RequestParam(required = false) String engine) {
		VehicleOptions options = service.options(make, model, year, engine);
		return new VehicleOptionsResponse(options.makes(), options.models(), options.engines());
	}

}
