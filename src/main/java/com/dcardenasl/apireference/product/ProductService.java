package com.dcardenasl.apireference.product;

import com.dcardenasl.apireference.audit.AuditEntityType;
import com.dcardenasl.apireference.audit.AuditService;
import com.dcardenasl.apireference.category.CategoryService;
import com.dcardenasl.apireference.common.error.ApiException;
import com.dcardenasl.apireference.common.error.FieldError;
import com.dcardenasl.apireference.common.web.ListQuery;
import jakarta.persistence.criteria.Predicate;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Products (Annex A.6). Every write audits itself in the same transaction (SB-D08). A sku is unique ignoring case
 * (409) and a product must point to an existing category (422 {@code unknown_reference} on {@code category_id}).
 */
@Service
public class ProductService {

    /** Sorts accepted by {@code listProducts}. */
    public static final Set<String> SORT_FIELDS = Set.of("name", "price_cents", "created_at");

    public static final String DEFAULT_SORT = "-created_at";

    private final ProductRepository products;
    private final CategoryService categories;
    private final AuditService audit;
    private final Clock clock;

    public ProductService(ProductRepository products, CategoryService categories, AuditService audit, Clock clock) {
        this.products = products;
        this.categories = categories;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<ProductView> list(ListQuery query, ProductFilter filter) {
        return products.findAll(matching(query, filter), query.pageable()).map(ProductView::of);
    }

    /**
     * For the export feature: one page of products, oldest first, optionally by category and active flag. Pages by
     * keyset: only rows after {@code after} in (created_at, id) order (null for the first page), so a delete while
     * the export runs never skips or repeats a row.
     */
    @Transactional(readOnly = true)
    public Slice<Product> listForExport(UUID categoryId, Boolean active, Product after, int size) {
        Sort order = Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"));
        return products.findAll(exportFilter(categoryId, active, after), PageRequest.of(0, size, order));
    }

    @Transactional(readOnly = true)
    public ProductView get(UUID id) {
        return ProductView.of(find(id));
    }

    @Transactional
    public ProductView create(UUID actorId, ProductRequests.Create request) {
        requireCategory(request.categoryId());
        requireFreeSku(request.sku(), null);
        Product product = new Product(
                request.sku(),
                request.name(),
                request.description(),
                request.priceCents(),
                request.categoryId(),
                request.stockOrDefault(),
                request.activeOrDefault(),
                clock.instant());
        save(product);
        audit.recordCreate(actorId, AuditEntityType.PRODUCT, product.getId(), snapshot(product));
        return ProductView.of(product);
    }

    @Transactional
    public ProductView update(UUID actorId, UUID id, ProductRequests.Update request) {
        Product product = find(id);
        if (request.categoryId() != null) {
            requireCategory(request.categoryId());
        }
        if (request.sku() != null) {
            requireFreeSku(request.sku(), product.getId());
        }
        Map<String, Object> before = snapshot(product);
        if (request.sku() != null) {
            product.changeSku(request.sku());
        }
        if (request.name() != null) {
            product.changeName(request.name());
        }
        if (request.description() != null) {
            product.changeDescription(request.description().value());
        }
        if (request.priceCents() != null) {
            product.changePriceCents(request.priceCents());
        }
        if (request.categoryId() != null) {
            product.changeCategoryId(request.categoryId());
        }
        if (request.stock() != null) {
            product.changeStock(request.stock());
        }
        if (request.active() != null) {
            product.changeActive(request.active());
        }
        product.touch(clock.instant());
        save(product);
        ProductView view = ProductView.of(product);
        audit.recordUpdate(actorId, AuditEntityType.PRODUCT, id, before, snapshot(product));
        return view;
    }

    @Transactional
    public void delete(UUID actorId, UUID id) {
        Product product = find(id);
        Map<String, Object> deleted = snapshot(product);
        products.delete(product);
        products.flush();
        audit.recordDelete(actorId, AuditEntityType.PRODUCT, id, deleted);
    }

    private Product find(UUID id) {
        return products.findById(id).orElseThrow(() -> ApiException.notFound("Product not found."));
    }

    private void requireCategory(UUID categoryId) {
        if (!categories.exists(categoryId)) {
            throw unknownCategory();
        }
    }

    /** 409 when another product already has the sku, ignoring case. */
    private void requireFreeSku(String sku, UUID owner) {
        products.findBySkuIgnoreCase(sku).ifPresent(existing -> {
            if (!existing.getId().equals(owner)) {
                throw skuTaken();
            }
        });
    }

    /**
     * Writes now so that a race surfaces here and not at commit: on the unique sku index it is a 409, and on the
     * category foreign key (the category was deleted meanwhile) it is a 422.
     */
    private void save(Product product) {
        try {
            products.saveAndFlush(product);
        } catch (DataIntegrityViolationException e) {
            if (!categories.exists(product.getCategoryId())) {
                throw unknownCategory();
            }
            throw skuTaken();
        }
    }

    private static ApiException skuTaken() {
        return ApiException.conflict("A product with this sku already exists.");
    }

    private static ApiException unknownCategory() {
        return ApiException.validation("category_id", FieldError.UNKNOWN_REFERENCE);
    }

    /** The fields of a product as the audit trail records them: API names. */
    private static Map<String, Object> snapshot(Product product) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("id", product.getId().toString());
        fields.put("sku", product.getSku());
        fields.put("name", product.getName());
        fields.put("description", product.getDescription());
        fields.put("price_cents", product.getPriceCents());
        fields.put("category_id", product.getCategoryId().toString());
        fields.put("stock", product.getStock());
        fields.put("active", product.isActive());
        fields.put("created_at", product.getCreatedAt().toString());
        fields.put("updated_at", product.getUpdatedAt().toString());
        return fields;
    }

    private static Specification<Product> exportFilter(UUID categoryId, Boolean active, Product after) {
        return (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (after != null) {
                all.add(cb.or(
                        cb.greaterThan(root.<java.time.Instant>get("createdAt"), after.getCreatedAt()),
                        cb.and(
                                cb.equal(root.get("createdAt"), after.getCreatedAt()),
                                cb.greaterThan(root.<UUID>get("id"), after.getId()))));
            }
            if (categoryId != null) {
                all.add(cb.equal(root.get("categoryId"), categoryId));
            }
            if (active != null) {
                all.add(cb.equal(root.get("active"), active));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
    }

    private static Specification<Product> matching(ListQuery query, ProductFilter filter) {
        String pattern = query.likePattern();
        return (root, cq, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (filter.categoryId() != null) {
                all.add(cb.equal(root.get("categoryId"), filter.categoryId()));
            }
            if (filter.active() != null) {
                all.add(cb.equal(root.get("active"), filter.active()));
            }
            if (filter.minPriceCents() != null) {
                all.add(cb.greaterThanOrEqualTo(root.<Long>get("priceCents"), filter.minPriceCents()));
            }
            if (filter.maxPriceCents() != null) {
                all.add(cb.lessThanOrEqualTo(root.<Long>get("priceCents"), filter.maxPriceCents()));
            }
            if (pattern != null) {
                all.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern, '\\'),
                        cb.like(cb.lower(root.get("sku")), pattern, '\\'),
                        cb.like(cb.lower(root.get("description")), pattern, '\\')));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
    }
}
