package com.example.partsearch.postgres.entity;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.Immutable;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A row of the {@code sku} table, with its brand, category and the vehicles it fits. */
@Entity
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "sku")
public class SkuEntity {

	@Id
	private Long id;

	@Column(name = "sku_code")
	private String skuCode;

	private String name;

	private String description;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "brand_id")
	private BrandEntity brand;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "category_id")
	private CategoryEntity category;

	private BigDecimal price;

	private String status;

	private boolean universal;

	@JdbcTypeCode(SqlTypes.JSON)
	private Map<String, String> attributes;

	@Column(name = "interchange_group_id")
	private long interchangeGroupId;

	/**
	 * The fitment table. The batch size makes Hibernate load this for 500 SKUs in one query,
	 * not one query for each SKU.
	 */
	@ManyToMany(fetch = FetchType.LAZY)
	@JoinTable(name = "fitment", joinColumns = @JoinColumn(name = "sku_id"),
			inverseJoinColumns = @JoinColumn(name = "vehicle_id"))
	@BatchSize(size = 500)
	private Set<VehicleEntity> vehicles;
}
