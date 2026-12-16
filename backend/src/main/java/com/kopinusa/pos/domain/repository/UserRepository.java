package com.kopinusa.pos.domain.repository;

import com.kopinusa.pos.domain.enums.UserRole;
import com.kopinusa.pos.domain.model.User;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository {
    Optional<User> findByUsername(String username);
    Optional<User> findById(UUID id);
    Optional<User> findFirstByRoleAndActiveTrue(UserRole role);
    User save(User user);
    long count();
}
