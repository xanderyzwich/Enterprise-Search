package com.example.partsearch.postgres.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.example.partsearch.postgres.entity.SkuEntity;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SkuRepository extends JpaRepository<SkuEntity, Long> {

	/**
	 * The next batch of SKUs after {@code afterId}, in id order, with brand and category. Page
	 * through the table by passing the last id of the previous batch (keyset paging stays fast
	 * on a large table, where offset paging slows down).
	 */
	@Query("""
			select s from SkuEntity s
			join fetch s.brand
			join fetch s.category c
			left join fetch c.parent
			where s.id > :afterId
			order by s.id
			""")
	List<SkuEntity> nextBatch(@Param("afterId") long afterId, Pageable limit);

	/** SKUs with brand and category for the given ids, in no particular order. */
	@Query("""
			select s from SkuEntity s
			join fetch s.brand
			join fetch s.category
			where s.id in :ids
			""")
	List<SkuEntity> findAllWithDetails(@Param("ids") Collection<Long> ids);

	Optional<SkuEntity> findBySkuCode(String skuCode);

	@Query("select count(s) from SkuEntity s")
	long countAll();

}
