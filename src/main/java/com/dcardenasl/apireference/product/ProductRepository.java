package com.dcardenasl.apireference.product;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {

    /** Matches the unique index on {@code lower(sku)}. */
    @Query("select p from Product p where lower(p.sku) = lower(:sku)")
    Optional<Product> findBySkuIgnoreCase(@Param("sku") String sku);
}
