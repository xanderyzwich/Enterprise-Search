package com.example.partsearch.postgres.repository;

import java.util.List;

import com.example.partsearch.postgres.entity.VehicleEntity;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * The distinct values of the vehicle table, for a form that is filled from the top down:
 * make, then model, then engine. A model year narrows every list. A null argument means "any".
 */
public interface VehicleRepository extends JpaRepository<VehicleEntity, Long> {

	@Query("""
			select distinct v.make from VehicleEntity v
			where (:year is null or v.year = :year)
			order by v.make
			""")
	List<String> makes(@Param("year") Short year);

	@Query("""
			select distinct v.model from VehicleEntity v
			where (:make is null or v.make = :make)
			  and (:year is null or v.year = :year)
			order by v.model
			""")
	List<String> models(@Param("make") String make, @Param("year") Short year);

	@Query("""
			select distinct v.engine from VehicleEntity v
			where (:make is null or v.make = :make)
			  and (:model is null or v.model = :model)
			  and (:year is null or v.year = :year)
			order by v.engine
			""")
	List<String> engines(@Param("make") String make, @Param("model") String model, @Param("year") Short year);

}
