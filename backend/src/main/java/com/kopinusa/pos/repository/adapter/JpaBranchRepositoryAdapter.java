package com.kopinusa.pos.repository.adapter;

import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.repository.jpa.BranchJpaRepository;
import com.kopinusa.pos.repository.jpa.entity.BranchEntity;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaBranchRepositoryAdapter implements BranchRepository {

    private final BranchJpaRepository jpaRepository;

    public JpaBranchRepositoryAdapter(BranchJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public List<Branch> findAllActive() {
        return jpaRepository.findAllByActiveTrueOrderByNameAsc().stream().map(this::toDomain).toList();
    }

    @Override
    public List<Branch> findAll() {
        return jpaRepository.findAllByOrderByNameAsc().stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<Branch> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<Branch> findByCode(String code) {
        return jpaRepository.findByCode(code).map(this::toDomain);
    }

    @Override
    public void lockForUpdate(UUID id) {
        jpaRepository.lockRow(id);
    }

    @Override
    public Branch save(Branch branch) {
        BranchEntity entity = branch.id() != null
                ? jpaRepository.findById(branch.id()).orElseGet(BranchEntity::new)
                : new BranchEntity();
        entity.setCode(branch.code());
        entity.setName(branch.name());
        entity.setAddress(branch.address());
        entity.setPhone(branch.phone());
        entity.setTimezone(branch.timezone() != null ? branch.timezone() : "Asia/Jakarta");
        entity.setActive(branch.active());
        return toDomain(jpaRepository.save(entity));
    }

    @Override
    public long count() {
        return jpaRepository.count();
    }

    private Branch toDomain(BranchEntity e) {
        return new Branch(
                e.getId(), e.getCode(), e.getName(), e.getAddress(), e.getPhone(),
                e.getTimezone(), e.isActive(), e.getCreatedAt(), e.getUpdatedAt()
        );
    }
}
