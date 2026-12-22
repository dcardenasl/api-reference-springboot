package com.dcardenasl.apireference.category;

import com.dcardenasl.apireference.audit.AuditEntityType;
import com.dcardenasl.apireference.audit.AuditService;
import com.dcardenasl.apireference.common.error.ApiException;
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
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Categories (Annex A.6). Every write audits itself in the same transaction (SB-D08). A name is unique ignoring
 * case, and a category that still has products cannot be deleted.
 */
@Service
public class CategoryService {

    /** Sorts accepted by {@code listCategories}. */
    public static final Set<String> SORT_FIELDS = Set.of("name", "created_at");

    public static final String DEFAULT_SORT = "name";

    private final CategoryRepository categories;
    private final AuditService audit;
    private final Clock clock;

    public CategoryService(CategoryRepository categories, AuditService audit, Clock clock) {
        this.categories = categories;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<CategoryView> list(ListQuery query) {
        return categories.findAll(matching(query), query.pageable()).map(CategoryView::of);
    }

    /** For the product feature: whether a category with this id exists. Joins the caller's transaction. */
    @Transactional(readOnly = true)
    public boolean exists(UUID id) {
        return categories.existsById(id);
    }

    @Transactional(readOnly = true)
    public CategoryView get(UUID id) {
        return CategoryView.of(find(id));
    }

    @Transactional
    public CategoryView create(UUID actorId, CategoryRequests.Create request) {
        requireFreeName(request.name(), null);
        Category category = new Category(request.name(), request.description(), clock.instant());
        save(category);
        audit.recordCreate(actorId, AuditEntityType.CATEGORY, category.getId(), snapshot(category));
        return CategoryView.of(category);
    }

    @Transactional
    public CategoryView update(UUID actorId, UUID id, CategoryRequests.Update request) {
        Category category = find(id);
        if (request.name() != null) {
            requireFreeName(request.name(), category.getId());
        }
        Map<String, Object> before = snapshot(category);
        if (request.name() != null) {
            category.changeName(request.name());
        }
        if (request.description() != null) {
            category.changeDescription(request.description().value());
        }
        category.touch(clock.instant());
        save(category);
        CategoryView view = CategoryView.of(category);
        audit.recordUpdate(actorId, AuditEntityType.CATEGORY, id, before, snapshot(category));
        return view;
    }

    @Transactional
    public void delete(UUID actorId, UUID id) {
        Category category = find(id);
        if (categories.hasProducts(id)) {
            throw hasProducts();
        }
        Map<String, Object> deleted = snapshot(category);
        try {
            categories.delete(category);
            categories.flush();
        } catch (DataIntegrityViolationException productAddedMeanwhile) {
            throw hasProducts();
        }
        audit.recordDelete(actorId, AuditEntityType.CATEGORY, id, deleted);
    }

    private Category find(UUID id) {
        return categories.findById(id).orElseThrow(() -> ApiException.notFound("Category not found."));
    }

    /** 409 when another category already has the name, ignoring case. */
    private void requireFreeName(String name, UUID owner) {
        categories.findByNameIgnoreCase(name).ifPresent(existing -> {
            if (!existing.getId().equals(owner)) {
                throw nameTaken();
            }
        });
    }

    /** Writes now so that a race on the unique name index surfaces here as a 409 and not at commit. */
    private void save(Category category) {
        try {
            categories.saveAndFlush(category);
        } catch (DataIntegrityViolationException e) {
            throw nameTaken();
        }
    }

    private static ApiException nameTaken() {
        return ApiException.conflict("A category with this name already exists.");
    }

    private static ApiException hasProducts() {
        return ApiException.conflict("The category still has products.");
    }

    /** The fields of a category as the audit trail records them: API names. */
    private static Map<String, Object> snapshot(Category category) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("id", category.getId().toString());
        fields.put("name", category.getName());
        fields.put("description", category.getDescription());
        fields.put("created_at", category.getCreatedAt().toString());
        fields.put("updated_at", category.getUpdatedAt().toString());
        return fields;
    }

    private static Specification<Category> matching(ListQuery query) {
        String pattern = query.likePattern();
        return (root, cq, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (pattern != null) {
                all.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern, '\\'),
                        cb.like(cb.lower(root.get("description")), pattern, '\\')));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
    }
}
