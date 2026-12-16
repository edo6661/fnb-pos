package com.kopinusa.pos.usecase.security;

import com.kopinusa.pos.domain.enums.UserRole;
import com.kopinusa.pos.domain.exception.BusinessRuleException;
import com.kopinusa.pos.domain.exception.ForbiddenException;
import com.kopinusa.pos.domain.model.User;
import com.kopinusa.pos.domain.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * shared supervisor pin verifier for large discounts and transaction voids
 */
@Service
public class SupervisorPinVerifier {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public SupervisorPinVerifier(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public UUID verify(String rawPin, String requiredMessage) {
        if (rawPin == null || rawPin.isBlank()) {
            throw new BusinessRuleException("SUPERVISOR_PIN_REQUIRED", requiredMessage);
        }
        User owner = userRepository.findFirstByRoleAndActiveTrue(UserRole.OWNER)
                .orElseThrow(() -> new ForbiddenException("SUPERVISOR_NOT_FOUND", "No active supervisor found"));
        if (owner.supervisorPinHash() == null || !passwordEncoder.matches(rawPin.trim(), owner.supervisorPinHash())) {
            throw new ForbiddenException("INVALID_SUPERVISOR_PIN", "Invalid Supervisor PIN");
        }
        return owner.id();
    }
}
