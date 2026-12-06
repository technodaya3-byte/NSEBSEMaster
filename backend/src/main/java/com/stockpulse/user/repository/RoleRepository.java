package com.stockpulse.user.repository;

import com.stockpulse.user.domain.Role;
import com.stockpulse.user.domain.RoleName;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, UUID> {

    Optional<Role> findByName(RoleName name);
}
