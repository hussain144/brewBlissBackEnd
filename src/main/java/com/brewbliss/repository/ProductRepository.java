package com.brewbliss.repository;
import com.brewbliss.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findByActiveTrue();
}
