package com.dcardenasl.apireference.product;

import java.util.UUID;

/** The optional filters of {@code listProducts} (Annex A.6); a null field does not filter. */
public record ProductFilter(UUID categoryId, Boolean active, Long minPriceCents, Long maxPriceCents) {}
