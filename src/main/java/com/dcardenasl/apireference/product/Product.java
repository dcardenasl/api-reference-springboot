package com.dcardenasl.apireference.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "products")
public class Product {

    @Id
    private UUID id;

    @Column(nullable = false, length = 40)
    private String sku;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 2000)
    private String description;

    @Column(name = "price_cents", nullable = false)
    private long priceCents;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(nullable = false)
    private int stock;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Product() {}

    public Product(
            String sku,
            String name,
            String description,
            long priceCents,
            UUID categoryId,
            int stock,
            boolean active,
            Instant now) {
        this.id = UUID.randomUUID();
        this.sku = sku;
        this.name = name;
        this.description = description;
        this.priceCents = priceCents;
        this.categoryId = categoryId;
        this.stock = stock;
        this.active = active;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public long getPriceCents() {
        return priceCents;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public int getStock() {
        return stock;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void changeSku(String sku) {
        this.sku = sku;
    }

    public void changeName(String name) {
        this.name = name;
    }

    public void changeDescription(String description) {
        this.description = description;
    }

    public void changePriceCents(long priceCents) {
        this.priceCents = priceCents;
    }

    public void changeCategoryId(UUID categoryId) {
        this.categoryId = categoryId;
    }

    public void changeStock(int stock) {
        this.stock = stock;
    }

    public void changeActive(boolean active) {
        this.active = active;
    }

    /** Stamps a successful update. */
    public void touch(Instant now) {
        this.updatedAt = now;
    }
}
