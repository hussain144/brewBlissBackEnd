package com.brewbliss.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "inventory")
public class Inventory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @OneToOne(optional = false) @JoinColumn(unique = true)
    private Product product;
    private int availableQuantity;
    private int reservedQuantity;
    private int minimumStockLevel = 5;
    private Instant updatedAt = Instant.now();
    public Long getId() { return id; }
    public Product getProduct() { return product; } public void setProduct(Product product) { this.product = product; }
    public int getAvailableQuantity() { return availableQuantity; } public void setAvailableQuantity(int availableQuantity) { this.availableQuantity = availableQuantity; }
    public int getReservedQuantity() { return reservedQuantity; } public void setReservedQuantity(int reservedQuantity) { this.reservedQuantity = reservedQuantity; }
    public int getMinimumStockLevel() { return minimumStockLevel; } public void setMinimumStockLevel(int minimumStockLevel) { this.minimumStockLevel = minimumStockLevel; }
    public Instant getUpdatedAt() { return updatedAt; }
}
