package com.librarymanagement.config;

import com.librarymanagement.users.Role;
import com.librarymanagement.users.User;
import com.librarymanagement.users.RoleRepository;
import com.librarymanagement.users.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class BootstrapAdmin implements ApplicationRunner {

    private final String email;
    private final String password;
    private final String name;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public BootstrapAdmin(
            @Value("${app.bootstrap-admin.email:}") String email,
            @Value("${app.bootstrap-admin.password:}") String password,
            @Value("${app.bootstrap-admin.name:}") String name,
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.email = email.trim();
        this.password = password;
        this.name = name.trim();
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        boolean emailConfigured = !email.isBlank();
        boolean passwordConfigured = password != null && !password.isBlank();
        boolean nameConfigured = !name.isBlank();

        if (!emailConfigured && !passwordConfigured && !nameConfigured) {
            return;
        }
        if (!emailConfigured || !passwordConfigured || !nameConfigured) {
            throw new IllegalStateException(
                    "BOOTSTRAP_ADMIN_EMAIL, BOOTSTRAP_ADMIN_PASSWORD, and BOOTSTRAP_ADMIN_NAME must be set together."
            );
        }
        if (password.length() < 12) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD must contain at least 12 characters.");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }

        Role superAdminRole = roleRepository.findByName("SUPER_ADMIN")
                .orElseThrow(() -> new IllegalStateException("SUPER_ADMIN role was not seeded by Flyway."));

        User bootstrapAdmin = User.create(
                null,
                null,
                email,
                passwordEncoder.encode(password),
                name,
                null
        );
        bootstrapAdmin.addRole(superAdminRole);
        userRepository.save(bootstrapAdmin);
    }
}
