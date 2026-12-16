package com.kopinusa.pos.usecase.auth;

import com.kopinusa.pos.domain.enums.UserRole;
import com.kopinusa.pos.domain.exception.ResourceNotFoundException;
import com.kopinusa.pos.domain.exception.UnauthorizedException;
import com.kopinusa.pos.domain.model.Branch;
import com.kopinusa.pos.domain.model.User;
import com.kopinusa.pos.domain.repository.BranchRepository;
import com.kopinusa.pos.domain.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AuthUseCase {

    private final UserRepository userRepository;
    private final BranchRepository branchRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthUseCase(
            UserRepository userRepository,
            BranchRepository branchRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.branchRepository = branchRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public record AuthUserResult(User user, Branch assignedBranch) {
    }

    public AuthUserResult login(String username, String password) {
        User user = userRepository.findByUsername(username.trim())
                .filter(User::active)
                .orElseThrow(() -> new UnauthorizedException("INVALID_CREDENTIALS", "Invalid username or password"));

        if (!passwordEncoder.matches(password, user.passwordHash())) {
            throw new UnauthorizedException("INVALID_CREDENTIALS", "Invalid username or password");
        }

        return new AuthUserResult(user, resolveBranch(user.branchId()));
    }

    public AuthUserResult demoLogin(UserRole role, String username) {
        User user;
        if (username != null && !username.isBlank()) {
            user = userRepository.findByUsername(username.trim())
                    .filter(User::active)
                    .filter(u -> u.role() == role)
                    .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "Demo user not found"));
        } else {
            user = userRepository.findFirstByRoleAndActiveTrue(role)
                    .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "Demo user not found for role"));
        }

        return new AuthUserResult(user, resolveBranch(user.branchId()));
    }

    public AuthUserResult getCurrentUser(UUID userId) {
        User user = userRepository.findById(userId)
                .filter(User::active)
                .orElseThrow(() -> new UnauthorizedException("UNAUTHORIZED", "User account is inactive or missing"));
        return new AuthUserResult(user, resolveBranch(user.branchId()));
    }

    private Branch resolveBranch(UUID branchId) {
        if (branchId == null) {
            return null;
        }
        return branchRepository.findById(branchId).orElse(null);
    }
}
