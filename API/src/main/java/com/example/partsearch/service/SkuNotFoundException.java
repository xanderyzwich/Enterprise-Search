package com.example.partsearch.service;

public class SkuNotFoundException extends RuntimeException {

	public SkuNotFoundException(String skuCode) {
		super("No part with number " + skuCode);
	}

}
