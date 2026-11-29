package com.brewbliss.config;
import com.brewbliss.domain.*;
import com.brewbliss.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.math.BigDecimal;
import java.util.Set;

@Configuration
public class DataInitializer {
    @Bean CommandLineRunner initialize(RoleRepository roles, UserRepository users,
            ProductCategoryRepository categories, ProductRepository products,
            InventoryRepository inventories, PasswordEncoder encoder,
            @Value("${app.seed-admin.email:admin@brewbliss.com}") String seedAdminEmail,
            @Value("${app.seed-admin.password:}") String seedAdminPassword) {
        return args -> {
            roles.findByName(Enums.RoleName.ROLE_CUSTOMER).orElseGet(() ->
                    roles.save(new Role(Enums.RoleName.ROLE_CUSTOMER)));
            Role admin = roles.findByName(Enums.RoleName.ROLE_ADMIN).orElseGet(() ->
                    roles.save(new Role(Enums.RoleName.ROLE_ADMIN)));
            if (!seedAdminPassword.isBlank() && !users.existsByEmail(seedAdminEmail)) {
                User u = new User(); u.setName("Brew & Bliss Admin"); u.setEmail(seedAdminEmail);
                u.setMobile("123453456"); u.setPassword(encoder.encode(seedAdminPassword)); u.setRoles(Set.of(admin));
                users.save(u);
            }
            if (categories.count() == 0) {
                String[][] seed = {
                        {"South Indian Filter Coffee","Homemade Coffee","450","Freshly brewed South Indian filter coffee"},
                        {"Ooty Assorted Chocolates","Ooty Handmade Chocolates","650","Handmade assorted chocolates from Ooty"},
                        {"Premium Filter Coffee Powder","Original Coffee Powders","380","Original premium roast coffee powder"}
                };
                for (String[] row : seed) {
                    ProductCategory category = new ProductCategory();
                    if (row[1].equals("Homemade Coffee")) category.setName("Homemade Coffee");
                    else if (row[1].equals("Ooty Handmade Chocolates")) category.setName("Ooty Handmade Chocolates");
                    else category.setName("Original Coffee Powders");
                    category = categories.save(category);
                    Product p = new Product(); p.setName(row[0]); p.setCategory(category);
                    p.setPrice(new BigDecimal(row[2])); p.setDescription(row[3]); p.setSku(row[0].toUpperCase().replace(" ","-"));
                    p.setFeatured(true); p.setBestseller(true); p.setActive(true);
                    p = products.save(p);
                    Inventory i = new Inventory(); i.setProduct(p); i.setAvailableQuantity(25); i.setMinimumStockLevel(5);
                    inventories.save(i);
                }
            }
        };
    }
}
