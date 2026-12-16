package com.kopinusa.pos.repository.jpa;

import com.kopinusa.pos.domain.enums.UserRole;
import com.kopinusa.pos.repository.jpa.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserJpaRepository extends JpaRepository<UserEntity, UUID> {
    Optional<UserEntity> findByUsername(String username);
    Optional<UserEntity> findFirstByRoleAndActiveTrueOrderByUsernameAsc(UserRole role);
}
