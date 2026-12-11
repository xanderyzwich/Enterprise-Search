package com.example.partsearch.postgres;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;

/** A row of the {@code inventory} table: stock here and in the warehouse. */
@Entity
@Immutable
@Table(name = "inventory")
public class InventoryEntity {

	@Id
	@Column(name = "sku_id")
	private Long skuId;

	@Column(name = "on_hand")
	private int onHand;

	private int warehouse;

	protected InventoryEntity() {
	}

	public Long getSkuId() {
		return skuId;
	}

	public int getOnHand() {
		return onHand;
	}

	public int getWarehouse() {
		return warehouse;
	}

}
