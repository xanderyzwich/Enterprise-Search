package com.example.partsearch.elasticsearch.index;

/**
 * The field names of the {@code parts} index. They must match {@code search/parts-index.json} and the
 * JSON names of {@link com.example.partsearch.elasticsearch.index.entity.PartDocument}.
 */
public final class IndexFields {

	public static final String ID = "id";
	public static final String SKU_CODE = "sku_code";
	public static final String SKU_CODE_PREFIX = "sku_code.prefix";
	public static final String NAME = "name";
	public static final String NAME_PREFIX = "name.prefix";
	public static final String DESCRIPTION = "description";
	public static final String BRAND = "brand";
	public static final String BRAND_TYPE = "brand_type";
	public static final String CATEGORY = "category";
	public static final String CATEGORY_GROUP = "category_group";
	public static final String CATEGORY_PATH = "category_path";
	public static final String ATTRIBUTES = "attributes";
	public static final String ATTRIBUTES_TEXT = "attributes_text";
	public static final String PRICE = "price";
	public static final String STATUS = "status";
	public static final String UNIVERSAL = "universal";
	public static final String INTERCHANGE_GROUP_ID = "interchange_group_id";
	public static final String FITMENT = "fitment";
	public static final String FITMENT_MAKE = "fitment.make";
	public static final String FITMENT_MODEL = "fitment.model";
	public static final String FITMENT_ENGINE = "fitment.engine";
	public static final String FITMENT_YEAR = "fitment.year";

	private IndexFields() {
	}

}
