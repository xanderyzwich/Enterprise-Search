package com.example.partsearch.postgres;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

/** A row of the {@code brand} table. Read only: Flyway owns the schema, the API never writes it. */
@Entity
@Immutable
@Table(name = "brand")
public class BrandEntity {

	@Id
	private Long id;

	private String name;

	@Column(name = "type")
	private String type;

	protected BrandEntity() {
	}

	public Long getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	/** {@code OEM} or {@code AFTERMARKET}. */
	public String getType() {
		return type;
	}

}
