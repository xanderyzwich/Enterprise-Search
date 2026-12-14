package com.example.partsearch.postgres.repository;

import com.example.partsearch.postgres.entity.CategoryEntity;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** The category tree: a group (such as Filters) holds leaf categories (such as Oil Filters). */
public interface CategoryRepository extends JpaRepository<CategoryEntity, Long> {

	/** The names of the leaf categories, the ones parts belong to. */
	@Query("select c.name from CategoryEntity c where c.parent is not null order by c.name")
	List<String> leafNames();

}
