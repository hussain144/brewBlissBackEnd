package com.brewbliss.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "products")
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String name;
    @Column(length = 2000)
    private String description;
    @Column(nullable = false)
    private BigDecimal price;
    private BigDecimal discountPrice;
    private String imageUrl;
    private String sku;
    private boolean featured;
    private boolean bestseller;
    private boolean active = true;
    private Instant updatedAt = Instant.now();
    @ManyToOne(optional = false)
    private ProductCategory category;
    public Long getId() { return id; } public void setId(Long id) { this.id = id; }
    public String getName() { return name; } public void setName(String name) { this.name = name; }
    public String getDescription() { return description; } public void setDescription(String description) { this.description = description; }
    public BigDecimal getPrice() { return price; } public void setPrice(BigDecimal price) { this.price = price; }
    public BigDecimal getDiscountPrice() { return discountPrice; } public void setDiscountPrice(BigDecimal discountPrice) { this.discountPrice = discountPrice; }
    public String getImageUrl() { return imageUrl; } public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getSku() { return sku; } public void setSku(String sku) { this.sku = sku; }
    public boolean isFeatured() { return featured; } public void setFeatured(boolean featured) { this.featured = featured; }
    public boolean isBestseller() { return bestseller; } public void setBestseller(boolean bestseller) { this.bestseller = bestseller; }
    public boolean isActive() { return active; } public void setActive(boolean active) { this.active = active; }
    public ProductCategory getCategory() { return category; } public void setCategory(ProductCategory category) { this.category = category; }
}
