package com.brewbliss.api;
import com.brewbliss.domain.Inventory;
import com.brewbliss.repository.InventoryRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/inventory")
public class InventoryController {
    private final InventoryRepository inventories;
    public InventoryController(InventoryRepository inventories) { this.inventories=inventories; }
    @GetMapping public java.util.List<Inventory> all() { return inventories.findAll(); }
    @PostMapping("/adjust")
    @Transactional
    public Inventory adjust(@RequestBody Map<String,Object> request) {
        Long productId = Long.valueOf(request.get("productId").toString());
        int quantity = Integer.parseInt(request.get("quantity").toString());
        Inventory inventory = inventories.findByProductId(productId).orElseThrow();
        inventory.setAvailableQuantity(Math.max(0, inventory.getAvailableQuantity() + quantity));
        inventory.setReservedQuantity(Math.max(0, inventory.getReservedQuantity()));
        return inventories.save(inventory);
    }
}
