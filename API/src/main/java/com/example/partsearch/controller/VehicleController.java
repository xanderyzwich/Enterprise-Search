package com.example.partsearch.controller;

import com.example.partsearch.controller.dto.ProblemResponse;
import com.example.partsearch.controller.dto.VehicleOptionsResponse;
import com.example.partsearch.service.VehicleService;
import com.example.partsearch.service.dto.VehicleOptions;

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
			description = "For a form filled from the top down: all makes, the models of the make, the engines of the make and model. A year narrows all three.")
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
			@RequestParam(required = false) Integer year) {

		VehicleOptions options = service.options(make, model, year);
		return new VehicleOptionsResponse(options.makes(), options.models(), options.engines());
	}

}
