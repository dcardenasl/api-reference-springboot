package com.dcardenasl.apireference.category;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CategoryRepository extends JpaRepository<Category, UUID>, JpaSpecificationExecutor<Category> {

    /** Matches the unique index on {@code lower(name)}. */
    @Query("select c from Category c where lower(c.name) = lower(:name)")
    Optional<Category> findByNameIgnoreCase(@Param("name") String name);

    /** True when at least one product belongs to the category (the products table is owned by the product package). */
    @Query(value = "select exists (select 1 from products where category_id = :id)", nativeQuery = true)
    boolean hasProducts(@Param("id") UUID id);
}
