package com.example.partsearch.postgres;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * The distinct values of the vehicle table. Each method leaves out its own field and narrows
 * by the other three, so a chosen engine can narrow the models. A null argument means "any".
 */
public interface VehicleRepository extends JpaRepository<VehicleEntity, Long> {

	@Query("""
			select distinct v.make from VehicleEntity v
			where (:model is null or v.model = :model)
			  and (:year is null or v.year = :year)
			  and (:engine is null or v.engine = :engine)
			order by v.make
			""")
	List<String> makes(@Param("model") String model, @Param("year") Short year, @Param("engine") String engine);

	@Query("""
			select distinct v.model from VehicleEntity v
			where (:make is null or v.make = :make)
			  and (:year is null or v.year = :year)
			  and (:engine is null or v.engine = :engine)
			order by v.model
			""")
	List<String> models(@Param("make") String make, @Param("year") Short year, @Param("engine") String engine);

	@Query("""
			select distinct v.engine from VehicleEntity v
			where (:make is null or v.make = :make)
			  and (:model is null or v.model = :model)
			  and (:year is null or v.year = :year)
			order by v.engine
			""")
	List<String> engines(@Param("make") String make, @Param("model") String model, @Param("year") Short year);

}
