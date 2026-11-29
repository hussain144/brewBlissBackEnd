package com.brewbliss.api;
import com.brewbliss.domain.Product;
import com.brewbliss.repository.ProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@RestController
@RequestMapping("/api")
public class ProductController {
    private final ProductRepository products;
    public ProductController(ProductRepository products) { this.products=products; }
    @GetMapping("/products")
    public List<Product> all() { return products.findByActiveTrue(); }
    @GetMapping("/products/{id}")
    public Product one(@PathVariable Long id) { return products.findById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found")); }
    @PostMapping("/admin/products")
    public Product create(@RequestBody Product product) { return products.save(product); }
    @PutMapping("/admin/products/{id}")
    public Product update(@PathVariable Long id, @RequestBody Product product) {
        product.setId(id); return products.save(product);
    }
    @DeleteMapping("/admin/products/{id}")
    public void delete(@PathVariable Long id) { products.deleteById(id); }
}
