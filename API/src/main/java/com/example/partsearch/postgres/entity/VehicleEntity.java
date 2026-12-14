package com.example.partsearch.postgres.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A row of the {@code vehicle} table: one make, model, generation, year and engine. */
@Entity
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "vehicle")
public class VehicleEntity {

	@Id
	private Long id;

	private String make;

	private String model;

	private String generation;

	private short year;

	private String engine;
}
