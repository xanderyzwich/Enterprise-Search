package com.example.partsearch.service;

import com.example.partsearch.elasticsearch.index.PartIndex;
import com.example.partsearch.elasticsearch.index.entity.PartDocument;
import com.example.partsearch.postgres.entity.SkuEntity;
import com.example.partsearch.postgres.entity.VehicleEntity;
import com.example.partsearch.postgres.repository.SkuRepository;
import com.example.partsearch.service.dto.IndexResult;
import com.example.partsearch.service.dto.Part;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Builds the search index from Postgres. Postgres is the source of truth, so the index can
 * always be thrown away and rebuilt. The same method serves the first load and every reindex.
 */
@Service
@Slf4j
public class IndexService {

	private static final DateTimeFormatter VERSION = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

	static final int BATCH_SIZE = 1000;

	private final SkuRepository skus;

	private final PartIndex index;

	private final TransactionTemplate readOnly;

	private final CategoryMatcher categoryMatcher;

	public IndexService(SkuRepository skus, PartIndex index, PlatformTransactionManager transactions,
			CategoryMatcher categoryMatcher) {

		this.skus = skus;
		this.index = index;
		this.categoryMatcher = categoryMatcher;
		this.readOnly = new TransactionTemplate(transactions);
		this.readOnly.setReadOnly(true);
	}

	/**
	 * Writes every SKU into a new versioned index, then moves the alias to it. If anything
	 * fails, the new index is deleted and the alias stays where it was.
	 */
	public synchronized IndexResult rebuild() {
		long start = System.nanoTime();
		String name = PartIndex.INDEX_PREFIX + VERSION.format(LocalDateTime.now());
		log.info("Building index {}", name);
		index.create(name);
		try {
			long written = 0;
			long afterId = 0;
			while (true) {
				long cursor = afterId;
				Batch batch = readOnly.execute(status -> loadBatch(cursor));
				if (batch.documents().isEmpty()) {
					break;
				}
				index.write(name, batch.documents());
				written += batch.documents().size();
				afterId = batch.lastId();
				log.debug("Indexed {} documents", written);
			}

			if (written == 0) {
				throw new IllegalStateException("The catalog is empty: nothing to index. Load it with setup.sh.");
			}

			index.refresh(name);
			long stored = index.count(name);
			if (stored != written) {
				throw new IllegalStateException(
						"Index " + name + " holds " + stored + " documents, but " + written + " were written");
			}

			index.switchAliasTo(name);
			// The catalog may have new categories: read them again.
			categoryMatcher.refresh();

			IndexResult result = new IndexResult(name, written, java.time.Duration.ofNanos(System.nanoTime() - start));
			log.info("Index {} is live behind alias {}: {} documents in {} ms", name, PartIndex.ALIAS, written,
					result.took().toMillis());
			return result;
		}
		catch (RuntimeException e) {
			log.error("Building index {} failed, deleting it. The alias was not changed.", name, e);
			index.delete(name);
			throw e;
		}
	}

	/** True when the alias does not exist or points at nothing. */
	public boolean isMissing() {
		return index.currentIndex().isEmpty();
	}

	private record Batch(List<PartDocument> documents, long lastId) {
	}

	private Batch loadBatch(long afterId) {
		List<SkuEntity> rows = skus.nextBatch(afterId, PageRequest.ofSize(BATCH_SIZE));
		List<PartDocument> documents = rows.stream()
				.map(IndexService::toPart)
				.map(IndexService::toDocument)
				.toList();
		long lastId = rows.isEmpty() ? afterId : rows.get(rows.size() - 1).getId();
		return new Batch(documents, lastId);
	}

	/** Table rows to the business view of a part. */
	static Part toPart(SkuEntity sku) {
		var category = sku.getCategory();
		String group = category.getParent() != null ? category.getParent().getName() : category.getName();
		List<Part.Fit> fits = sku.getVehicles().stream()
				.sorted(Comparator.comparing(VehicleEntity::getMake).thenComparing(VehicleEntity::getModel)
						.thenComparingInt(VehicleEntity::getYear).thenComparing(VehicleEntity::getEngine))
				.map(v -> new Part.Fit(v.getMake(), v.getModel(), v.getGeneration(), v.getYear(), v.getEngine()))
				.toList();
		Map<String, String> attributes = sku.getAttributes() == null ? Map.of() : sku.getAttributes();
		return new Part(sku.getId(), sku.getSkuCode(), sku.getName(), sku.getDescription(),
				sku.getBrand().getName(), "OEM".equals(sku.getBrand().getType()), category.getName(), group,
				category.getPath(), sku.getPrice(), "ACTIVE".equals(sku.getStatus()), sku.isUniversal(), attributes,
				sku.getInterchangeGroupId(), fits);
	}

	/** The business view of a part to the shape of the search document. */
	static PartDocument toDocument(Part part) {
		String attributesText = part.attributes().values().stream()
				.collect(Collectors.joining(" "));

		List<PartDocument.Fitment> fitment = part.fits().stream()
				.map(f -> new PartDocument.Fitment(f.make(), f.model(), f.generation(), f.year(), f.engine()))
				.toList();

		return new PartDocument(part.id(), part.skuCode(), part.name(), part.description(), part.brand(),
				part.brandIsOem() ? "OEM" : "AFTERMARKET", part.category(), part.categoryGroup(), part.categoryPath(),
				part.attributes(), attributesText, part.price(), part.active() ? "ACTIVE" : "DISCONTINUED",
				part.universal(), part.interchangeGroupId(), fitment);
	}

}
