package com.example.partsearch.service;

import com.example.partsearch.postgres.repository.VehicleRepository;
import com.example.partsearch.service.dto.VehicleOptions;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * The choices for the vehicle form, which is filled from the top down. The makes are always
 * all makes. The models are those of the chosen make, and the engines those of the chosen
 * make and model. A model year narrows all three lists. The values come from the
 * {@code vehicle} table, so they match the fitment filter of the search exactly.
 */
@Service
@RequiredArgsConstructor
public class VehicleService {

	private static final int FIRST_YEAR = 1900;

	private static final int LAST_YEAR = 2100;

	private final VehicleRepository vehicles;

	public VehicleOptions options(String make, String model, Integer year) {
		boolean yearOutOfRange = year != null && (year < FIRST_YEAR || year > LAST_YEAR);
		if (yearOutOfRange) {
			throw new IllegalArgumentException("year must be between " + FIRST_YEAR + " and " + LAST_YEAR);
		}

		Short y = year == null ? null : year.shortValue();
		String mk = blankToNull(make);
		String md = blankToNull(model);
		return new VehicleOptions(vehicles.makes(y), vehicles.models(mk, y), vehicles.engines(mk, md, y));
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
