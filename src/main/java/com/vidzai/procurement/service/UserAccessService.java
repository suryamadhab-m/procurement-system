package com.vidzai.procurement.service;

import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;

/**
 * Shared permission checks. Until JWT login (Milestone 4), the acting user
 * comes from the X-User-Id header and is checked here.
 */
@Service
public class UserAccessService {

    private final UserRepository userRepository;

    public UserAccessService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** The user, or 404 if the ID does not exist; 403 if the user is deactivated. */
    @Transactional(readOnly = true)
    public User requireUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User with ID " + userId + " does not exist"));
        if (!user.isActive()) {
            throw new ForbiddenActionException("User " + user.getFullName() + " is deactivated");
        }
        return user;
    }

    /** The user if they have at least one of the roles, otherwise 403. */
    @Transactional(readOnly = true)
    public User requireAnyRole(Long userId, String... roleNames) {
        User user = requireUser(userId);
        boolean allowed = Arrays.stream(roleNames).anyMatch(user::hasRole);
        if (!allowed) {
            throw new ForbiddenActionException("This action needs one of these roles: " + String.join(", ", roleNames));
        }
        return user;
    }

    @Transactional(readOnly = true)
    public boolean hasRole(Long userId, String roleName) {
        return requireUser(userId).hasRole(roleName);
    }
}