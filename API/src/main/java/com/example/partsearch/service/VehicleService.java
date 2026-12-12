package com.example.partsearch.service;

import com.example.partsearch.postgres.VehicleRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * The choices for the vehicle form. A list leaves out its own field and narrows by the other
 * fields, so picking a make shows only its models, and picking an engine shows only the
 * makes that have it. The values come from the {@code vehicle} table, so they match the
 * fitment filter of the search exactly.
 */
@Service
@RequiredArgsConstructor
public class VehicleService {

	private static final int FIRST_YEAR = 1900;

	private static final int LAST_YEAR = 2100;

	private final VehicleRepository vehicles;

	public VehicleOptions options(String make, String model, Integer year, String engine) {
		if (year != null && (year < FIRST_YEAR || year > LAST_YEAR)) {
			throw new IllegalArgumentException("year must be between " + FIRST_YEAR + " and " + LAST_YEAR);
		}
		Short y = year == null ? null : year.shortValue();
		String mk = blankToNull(make);
		String md = blankToNull(model);
		String en = blankToNull(engine);
		return new VehicleOptions(vehicles.makes(md, y, en), vehicles.models(mk, y, en), vehicles.engines(mk, md, y));
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
