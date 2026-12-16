package com.kopinusa.pos.repository.adapter;

import com.kopinusa.pos.domain.enums.UserRole;
import com.kopinusa.pos.domain.model.User;
import com.kopinusa.pos.domain.repository.UserRepository;
import com.kopinusa.pos.repository.jpa.UserJpaRepository;
import com.kopinusa.pos.repository.jpa.entity.UserEntity;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaUserRepositoryAdapter implements UserRepository {

    private final UserJpaRepository jpaRepository;

    public JpaUserRepositoryAdapter(UserJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return jpaRepository.findByUsername(username).map(this::toDomain);
    }

    @Override
    public Optional<User> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<User> findFirstByRoleAndActiveTrue(UserRole role) {
        return jpaRepository.findFirstByRoleAndActiveTrueOrderByUsernameAsc(role).map(this::toDomain);
    }

    @Override
    public User save(User user) {
        UserEntity entity = user.id() != null
                ? jpaRepository.findById(user.id()).orElseGet(UserEntity::new)
                : new UserEntity();
        entity.setBranchId(user.branchId());
        entity.setUsername(user.username());
        entity.setEmail(user.email());
        entity.setFullName(user.fullName());
        entity.setPasswordHash(user.passwordHash());
        entity.setRole(user.role());
        entity.setSupervisorPinHash(user.supervisorPinHash());
        entity.setActive(user.active());
        return toDomain(jpaRepository.save(entity));
    }

    @Override
    public long count() {
        return jpaRepository.count();
    }

    private User toDomain(UserEntity e) {
        return new User(
                e.getId(), e.getBranchId(), e.getUsername(), e.getEmail(), e.getFullName(),
                e.getPasswordHash(), e.getRole(), e.getSupervisorPinHash(),
                e.isActive(), e.getCreatedAt(), e.getUpdatedAt()
        );
    }
}
