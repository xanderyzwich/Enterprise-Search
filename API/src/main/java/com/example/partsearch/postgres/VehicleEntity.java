package com.example.partsearch.postgres;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

/** A row of the {@code vehicle} table: one make, model, generation, year and engine. */
@Entity
@Immutable
@Table(name = "vehicle")
public class VehicleEntity {

	@Id
	private Long id;

	private String make;

	private String model;

	private String generation;

	private short year;

	private String engine;

	protected VehicleEntity() {
	}

	public Long getId() {
		return id;
	}

	public String getMake() {
		return make;
	}

	public String getModel() {
		return model;
	}

	public String getGeneration() {
		return generation;
	}

	public short getYear() {
		return year;
	}

	public String getEngine() {
		return engine;
	}

}
