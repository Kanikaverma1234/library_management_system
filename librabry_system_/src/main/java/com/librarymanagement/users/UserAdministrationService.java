package com.librarymanagement.users;

import com.librarymanagement.audit.AuditService;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.security.LibraryAccessService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class UserAdministrationService {

    private static final Set<RoleName> LIBRARY_ADMIN_ASSIGNABLE_ROLES =
            Set.of(RoleName.RECEPTIONIST, RoleName.ACCOUNTANT);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final LibraryAccessService libraryAccessService;
    private final JdbcTemplate jdbcTemplate;
    private final AuditService auditService;

    public UserAdministrationService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            LibraryAccessService libraryAccessService,
            JdbcTemplate jdbcTemplate,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.libraryAccessService = libraryAccessService;
        this.jdbcTemplate = jdbcTemplate;
        this.auditService = auditService;
    }

    @Transactional
    public UserSummaryResponse createUser(CreateUserRequest request) {
        boolean superAdmin = libraryAccessService.isSuperAdmin();
        validateRoleAssignment(request.roles(), superAdmin);
        validateLibraryScope(request.libraryId(), request.roles(), superAdmin);

        String email = request.email().trim();
        String username = request.username() == null ? null : request.username().trim();
        if (userRepository.existsByEmailIgnoreCase(email)
                || (username != null && userRepository.existsByUsernameIgnoreCase(username))) {
            throw new ApiException("Email or username is already in use.", ErrorCode.DUPLICATE);
        }

        List<Role> roles = roleRepository.findByNameIn(
                request.roles().stream().map(Enum::name).toList()
        );
        if (roles.size() != request.roles().size()) {
            throw new ApiException("One or more requested roles are not configured.", ErrorCode.CONFLICT);
        }

        User user = User.create(
                request.libraryId(),
                username,
                email,
                passwordEncoder.encode(request.password()),
                request.fullName().trim(),
                request.phoneNumber()
        );
        roles.forEach(user::addRole);
        User savedUser = userRepository.save(user);
        auditService.record("USER", savedUser.getId(), savedUser.getLibraryId(),
                "CREATED", "Staff account created.");
        return toResponse(savedUser);
    }

    private void validateRoleAssignment(Set<RoleName> roles, boolean superAdmin) {
        if (roles.contains(RoleName.CANDIDATE)) {
            throw new ApiException(
                    "Candidate accounts must be created through candidate registration.",
                    ErrorCode.BAD_REQUEST
            );
        }
        if (!superAdmin && !LIBRARY_ADMIN_ASSIGNABLE_ROLES.containsAll(roles)) {
            throw new ApiException("Library administrators may assign only receptionist or accountant roles.",
                    ErrorCode.FORBIDDEN);
        }
    }

    private void validateLibraryScope(UUID libraryId, Set<RoleName> roles, boolean superAdmin) {
        boolean includesSuperAdmin = roles.contains(RoleName.SUPER_ADMIN);
        if (includesSuperAdmin) {
            if (!roles.equals(Set.of(RoleName.SUPER_ADMIN))) {
                throw new ApiException("SUPER_ADMIN must be assigned as the user's only role.", ErrorCode.BAD_REQUEST);
            }
            if (!superAdmin) {
                throw new ApiException(ErrorCode.FORBIDDEN);
            }
            if (libraryId != null) {
                throw new ApiException("Super administrators must not be assigned to a single library.",
                        ErrorCode.BAD_REQUEST);
            }
            return;
        }

        if (libraryId == null) {
            throw new ApiException("A library is required for library-scoped roles.", ErrorCode.BAD_REQUEST);
        }
        if (!libraryExists(libraryId)) {
            throw new ApiException("Library not found.", ErrorCode.NOT_FOUND);
        }
        if (!superAdmin && !libraryId.equals(libraryAccessService.currentLibraryId())) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }

    @Transactional
    public UserSummaryResponse replaceRoles(UUID userId, Set<RoleName> requestedRoles) {
        boolean superAdmin = libraryAccessService.isSuperAdmin();
        validateRoleAssignment(requestedRoles, superAdmin);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException("User not found.", ErrorCode.NOT_FOUND));
        if (user.getUserRoles().stream()
                .anyMatch(userRole -> userRole.getRole().getName().equals(RoleName.CANDIDATE.name()))) {
            throw new ApiException("Candidate roles are managed through candidate registration.",
                    ErrorCode.CONFLICT);
        }
        UUID targetLibraryId = requestedRoles.equals(Set.of(RoleName.SUPER_ADMIN))
                ? null
                : user.getLibraryId();
        validateLibraryScope(targetLibraryId, requestedRoles, superAdmin);

        List<Role> roles = roleRepository.findByNameIn(
                requestedRoles.stream().map(Enum::name).toList()
        );
        if (roles.size() != requestedRoles.size()) {
            throw new ApiException("One or more requested roles are not configured.", ErrorCode.CONFLICT);
        }

        user.assignLibrary(targetLibraryId);
        user.replaceRoles(Set.copyOf(roles));
        auditService.record("USER", user.getId(), targetLibraryId, "ROLES_UPDATED",
                "Staff account roles updated.");
        return toResponse(user);
    }

    private boolean libraryExists(UUID libraryId) {
        Boolean exists = jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM libraries WHERE id = ?)",
                Boolean.class,
                libraryId
        );
        return Boolean.TRUE.equals(exists);
    }

    private UserSummaryResponse toResponse(User user) {
        List<String> roles = user.getUserRoles().stream()
                .map(userRole -> userRole.getRole().getName())
                .sorted()
                .collect(Collectors.toList());
        return new UserSummaryResponse(
                user.getId(),
                user.getLibraryId(),
                user.getUsername(),
                user.getEmail(),
                user.getFullName(),
                user.getPhoneNumber(),
                user.getAccountStatus(),
                roles
        );
    }
}
