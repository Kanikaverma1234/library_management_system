package com.librarymanagement.candidate;

import com.librarymanagement.audit.AuditService;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.common.response.PaginatedResponse;
import com.librarymanagement.library.Library;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.security.LibraryAccessService;
import com.librarymanagement.subscription.TrialService;
import com.librarymanagement.users.AccountStatus;
import com.librarymanagement.users.Role;
import com.librarymanagement.users.RoleRepository;
import com.librarymanagement.users.User;
import com.librarymanagement.users.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class CandidateService {

    private final CandidateRepository candidateRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final LibraryService libraryService;
    private final LibraryAccessService libraryAccessService;
    private final CandidateIdGenerator candidateIdGenerator;
    private final CandidatePhotoStorageService photoStorageService;
    private final PasswordEncoder passwordEncoder;
    private final TrialService trialService;
    private final AuditService auditService;

    public CandidateService(
            CandidateRepository candidateRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            LibraryService libraryService,
            LibraryAccessService libraryAccessService,
            CandidateIdGenerator candidateIdGenerator,
            CandidatePhotoStorageService photoStorageService,
            PasswordEncoder passwordEncoder,
            TrialService trialService,
            AuditService auditService
    ) {
        this.candidateRepository = candidateRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.libraryService = libraryService;
        this.libraryAccessService = libraryAccessService;
        this.candidateIdGenerator = candidateIdGenerator;
        this.photoStorageService = photoStorageService;
        this.passwordEncoder = passwordEncoder;
        this.trialService = trialService;
        this.auditService = auditService;
    }

    @Transactional
    public CandidateResponse register(UUID libraryId, CandidateRegistrationRequest request) {
        Library library = libraryService.requireActiveLibrary(libraryId);
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException("Email is already registered.", ErrorCode.DUPLICATE);
        }
        validateDateOfBirth(request.dateOfBirth(), ZoneId.of(library.getTimezone()));

        String candidateCode = candidateIdGenerator.next(library);
        if (userRepository.existsByUsernameIgnoreCase(candidateCode)) {
            throw new ApiException("Generated candidate ID already exists; retry registration.", ErrorCode.CONFLICT);
        }
        Role candidateRole = roleRepository.findByName("CANDIDATE")
                .orElseThrow(() -> new ApiException("Candidate role is not configured.", ErrorCode.CONFLICT));

        String fullName = request.fullName().trim();
        String phoneNumber = request.phoneNumber().trim();
        User user = User.create(
                libraryId,
                candidateCode,
                email,
                passwordEncoder.encode(request.password()),
                fullName,
                phoneNumber
        );
        user.addRole(candidateRole);
        userRepository.save(user);

        Candidate candidate = Candidate.create(
                libraryId,
                user.getId(),
                candidateCode,
                fullName,
                email,
                phoneNumber,
                request.address().trim(),
                request.dateOfBirth(),
                LibraryService.normalize(request.gender()),
                LibraryService.normalize(request.emergencyContact()),
                LocalDateTime.now(ZoneId.of(library.getTimezone()))
        );
        Candidate savedCandidate = candidateRepository.save(candidate);
        trialService.startForNewCandidate(savedCandidate);
        auditService.record("CANDIDATE", savedCandidate.getId(), libraryId,
                "REGISTERED", "Candidate registration completed.");
        return CandidateResponse.from(savedCandidate);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<CandidateResponse> search(
            UUID libraryId,
            CandidateStatus status,
            String search,
            Pageable pageable
    ) {
        libraryService.requireLibrary(libraryId);
        Page<Candidate> result = candidateRepository.search(
                libraryId, status, LibraryService.normalize(search), pageable
        );
        return new PaginatedResponse<>(
                result.getContent().stream().map(CandidateResponse::from).toList(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public CandidateResponse get(UUID libraryId, UUID candidateId) {
        return CandidateResponse.from(requireCandidate(libraryId, candidateId));
    }

    @Transactional(readOnly = true)
    public CandidateResponse getCurrent() {
        return CandidateResponse.from(requireCurrentCandidate());
    }

    @Transactional
    public CandidateResponse updateCurrent(CandidateUpdateRequest request) {
        Candidate candidate = requireCurrentCandidate();
        return update(candidate, request);
    }

    @Transactional
    public CandidateResponse update(UUID libraryId, UUID candidateId, CandidateUpdateRequest request) {
        return update(requireCandidate(libraryId, candidateId), request);
    }

    @Transactional
    public CandidateResponse updateStatus(UUID libraryId, UUID candidateId, CandidateStatus status) {
        Candidate candidate = requireCandidate(libraryId, candidateId);
        User user = requireCandidateUser(candidate);
        candidate.setStatus(status);
        user.setAccountStatus(toAccountStatus(status));
        auditService.record("CANDIDATE", candidate.getId(), libraryId,
                "STATUS_CHANGED", "Candidate status changed to " + status.name() + ".");
        return CandidateResponse.from(candidate);
    }

    @Transactional
    public CandidateResponse uploadPhoto(UUID libraryId, UUID candidateId, MultipartFile photo) {
        Candidate candidate = requireCandidate(libraryId, candidateId);
        return storePhoto(candidate, photo);
    }

    @Transactional
    public CandidateResponse uploadCurrentPhoto(MultipartFile photo) {
        return storePhoto(requireCurrentCandidate(), photo);
    }

    @Transactional(readOnly = true)
    public CandidatePhotoStorageService.StoredPhoto currentPhoto() {
        return readPhoto(requireCurrentCandidate());
    }

    @Transactional(readOnly = true)
    public CandidatePhotoStorageService.StoredPhoto photo(UUID libraryId, UUID candidateId) {
        return readPhoto(requireCandidate(libraryId, candidateId));
    }

    public boolean isCurrentUser(UUID candidateId) {
        return candidateRepository.findById(candidateId)
                .map(candidate -> candidate.getUserId().equals(libraryAccessService.currentUserId()))
                .orElse(false);
    }

    private CandidateResponse update(Candidate candidate, CandidateUpdateRequest request) {
        String email = normalizeEmail(request.email());
        if (!candidate.getEmail().equalsIgnoreCase(email)
                && userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException("Email is already registered.", ErrorCode.DUPLICATE);
        }
        Library library = libraryService.requireLibrary(candidate.getLibraryId());
        validateDateOfBirth(request.dateOfBirth(), ZoneId.of(library.getTimezone()));

        String fullName = request.fullName().trim();
        String phoneNumber = request.phoneNumber().trim();
        candidate.update(
                fullName,
                email,
                phoneNumber,
                request.address().trim(),
                request.dateOfBirth(),
                LibraryService.normalize(request.gender()),
                LibraryService.normalize(request.emergencyContact())
        );
        requireCandidateUser(candidate).updateProfile(email, fullName, phoneNumber);
        auditService.record("CANDIDATE", candidate.getId(), candidate.getLibraryId(),
                "PROFILE_UPDATED", "Candidate profile updated.");
        return CandidateResponse.from(candidate);
    }

    private CandidateResponse storePhoto(Candidate candidate, MultipartFile photo) {
        String storedPhoto = photoStorageService.store(photo);
        candidate.setPhotoPath(storedPhoto);
        return CandidateResponse.from(candidate);
    }

    private CandidatePhotoStorageService.StoredPhoto readPhoto(Candidate candidate) {
        if (candidate.getPhotoPath() == null) {
            throw new ApiException("Candidate photograph not found.", ErrorCode.NOT_FOUND);
        }
        return photoStorageService.read(candidate.getPhotoPath());
    }

    private Candidate requireCurrentCandidate() {
        return candidateRepository.findByUserId(libraryAccessService.currentUserId())
                .orElseThrow(() -> new ApiException("Candidate profile not found.", ErrorCode.NOT_FOUND));
    }

    private Candidate requireCandidate(UUID libraryId, UUID candidateId) {
        return candidateRepository.findByIdAndLibraryId(candidateId, libraryId)
                .orElseThrow(() -> new ApiException("Candidate not found.", ErrorCode.NOT_FOUND));
    }

    private User requireCandidateUser(Candidate candidate) {
        return userRepository.findById(candidate.getUserId())
                .orElseThrow(() -> new ApiException("Candidate login account not found.", ErrorCode.CONFLICT));
    }

    private AccountStatus toAccountStatus(CandidateStatus status) {
        return switch (status) {
            case ACTIVE -> AccountStatus.ACTIVE;
            case INACTIVE -> AccountStatus.INACTIVE;
            case BLOCKED -> AccountStatus.SUSPENDED;
        };
    }

    private void validateDateOfBirth(LocalDate dateOfBirth, ZoneId libraryZone) {
        if (dateOfBirth != null && dateOfBirth.isAfter(LocalDate.now(libraryZone))) {
            throw new ApiException("Date of birth cannot be in the future.", ErrorCode.VALIDATION_ERROR);
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
