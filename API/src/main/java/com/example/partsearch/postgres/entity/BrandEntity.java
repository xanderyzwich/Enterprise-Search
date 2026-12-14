package com.example.partsearch.postgres.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A row of the {@code brand} table. Read only: Flyway owns the schema, the API never writes it. */
@Entity
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "brand")
public class BrandEntity {

	@Id
	private Long id;

	private String name;

	/** {@code OEM} or {@code AFTERMARKET}. */
	@Column(name = "type")
	private String type;

}
