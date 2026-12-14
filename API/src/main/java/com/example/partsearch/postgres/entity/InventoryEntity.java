package com.example.partsearch.postgres.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.Immutable;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A row of the {@code inventory} table: stock here and in the warehouse. */
@Entity
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "inventory")
public class InventoryEntity {

	@Id
	@Column(name = "sku_id")
	private Long skuId;

	@Column(name = "on_hand")
	private int onHand;

	private int warehouse;
}
