package com.brewbliss.repository;
import com.brewbliss.domain.Role;
import com.brewbliss.domain.Enums;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface RoleRepository extends JpaRepository<Role, Long> {
    Optional<Role> findByName(Enums.RoleName name);
}
