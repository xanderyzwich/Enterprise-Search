package com.example.partsearch.postgres;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.FetchType;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

/** A row of the {@code category} table (a tree: group, then leaf). */
@Entity
@Immutable
@Table(name = "category")
public class CategoryEntity {

	@Id
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "parent_id")
	private CategoryEntity parent;

	private String path;

	private String name;

	protected CategoryEntity() {
	}

	public Long getId() {
		return id;
	}

	public CategoryEntity getParent() {
		return parent;
	}

	/** For example {@code brakes/brake-pads}. */
	public String getPath() {
		return path;
	}

	public String getName() {
		return name;
	}

}
