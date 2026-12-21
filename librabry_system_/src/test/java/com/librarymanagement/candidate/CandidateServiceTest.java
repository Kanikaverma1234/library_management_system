package com.librarymanagement.candidate;

import com.librarymanagement.audit.AuditService;
import com.librarymanagement.library.Library;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.security.LibraryAccessService;
import com.librarymanagement.subscription.TrialService;
import com.librarymanagement.users.AccountStatus;
import com.librarymanagement.users.Role;
import com.librarymanagement.users.RoleRepository;
import com.librarymanagement.users.User;
import com.librarymanagement.users.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CandidateServiceTest {

    private CandidateRepository candidateRepository;
    private UserRepository userRepository;
    private RoleRepository roleRepository;
    private LibraryService libraryService;
    private CandidateIdGenerator candidateIdGenerator;
    private PasswordEncoder passwordEncoder;
    private TrialService trialService;
    private CandidateService candidateService;

    @BeforeEach
    void setUp() {
        candidateRepository = mock(CandidateRepository.class);
        userRepository = mock(UserRepository.class);
        roleRepository = mock(RoleRepository.class);
        libraryService = mock(LibraryService.class);
        candidateIdGenerator = mock(CandidateIdGenerator.class);
        passwordEncoder = mock(PasswordEncoder.class);
        trialService = mock(TrialService.class);
        candidateService = new CandidateService(
                candidateRepository,
                userRepository,
                roleRepository,
                libraryService,
                mock(LibraryAccessService.class),
                candidateIdGenerator,
                mock(CandidatePhotoStorageService.class),
                passwordEncoder,
                trialService,
                mock(AuditService.class)
        );
    }

    @Test
    void registrationCreatesCandidateLoginWithGeneratedIdAndEncodedPassword() {
        UUID libraryId = UUID.randomUUID();
        Library library = Library.create(
                "LIB", "Main Library", null, null, null,
                LocalTime.of(8, 0), LocalTime.of(21, 0), "Asia/Kolkata"
        );
        Role candidateRole = mock(Role.class);
        when(candidateRole.getId()).thenReturn(UUID.randomUUID());
        when(candidateRole.getName()).thenReturn("CANDIDATE");
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(library);
        when(userRepository.existsByEmailIgnoreCase("reader@example.test")).thenReturn(false);
        when(candidateIdGenerator.next(library)).thenReturn("LIB2026000001");
        when(userRepository.existsByUsernameIgnoreCase("LIB2026000001")).thenReturn(false);
        when(roleRepository.findByName("CANDIDATE")).thenReturn(Optional.of(candidateRole));
        when(passwordEncoder.encode("long-password-123")).thenReturn("$2a$encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(candidateRepository.save(any(Candidate.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CandidateResponse response = candidateService.register(
                libraryId,
                new CandidateRegistrationRequest(
                        "Reader One",
                        "Reader@example.test",
                        "+91 9876543210",
                        "Library Road",
                        null,
                        null,
                        null,
                        "long-password-123"
                )
        );

        assertEquals("LIB2026000001", response.candidateId());
        assertEquals(CandidateStatus.ACTIVE, response.status());
        verify(passwordEncoder).encode("long-password-123");
        verify(trialService).startForNewCandidate(any(Candidate.class));
        verify(userRepository).save(argThat(user ->
                user.getPasswordHash().equals("$2a$encoded")
                        && user.getEmail().equals("reader@example.test")
                        && user.getUsername().equals("LIB2026000001")
                        && user.getAccountStatus() == AccountStatus.ACTIVE
        ));
    }

    @Test
    void blockingCandidateAlsoDisablesTheLoginAccount() {
        UUID libraryId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        Candidate candidate = Candidate.create(
                libraryId, userId, "LIB2026000001", "Reader", "reader@example.test",
                "+91 9876543210", "Library Road", null, null, null,
                java.time.LocalDateTime.now()
        );
        User user = User.create(
                libraryId, candidate.getCandidateCode(), candidate.getEmail(), "hash",
                candidate.getFullName(), candidate.getPhoneNumber()
        );
        when(candidateRepository.findByIdAndLibraryId(candidateId, libraryId)).thenReturn(Optional.of(candidate));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        candidateService.updateStatus(libraryId, candidateId, CandidateStatus.BLOCKED);

        assertEquals(CandidateStatus.BLOCKED, candidate.getStatus());
        assertEquals(AccountStatus.SUSPENDED, user.getAccountStatus());
    }
}
