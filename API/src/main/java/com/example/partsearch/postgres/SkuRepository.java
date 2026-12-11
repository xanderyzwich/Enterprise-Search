package com.example.partsearch.postgres;

import java.util.List;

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

	@Query("select count(s) from SkuEntity s")
	long countAll();

}
