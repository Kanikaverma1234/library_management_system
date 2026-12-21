package com.librarymanagement.candidate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

public interface CandidateRepository extends JpaRepository<Candidate, UUID> {

    @Query("""
            select c from Candidate c
            where c.libraryId = :libraryId
              and (:status is null or c.status = :status)
              and (:search is null or lower(c.fullName) like lower(concat('%', :search, '%'))
                   or lower(c.email) like lower(concat('%', :search, '%'))
                   or lower(c.phoneNumber) like lower(concat('%', :search, '%'))
                   or lower(c.candidateCode) like lower(concat('%', :search, '%')))
            """)
    Page<Candidate> search(
            @Param("libraryId") UUID libraryId,
            @Param("status") CandidateStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    Optional<Candidate> findByIdAndLibraryId(UUID candidateId, UUID libraryId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Candidate c where c.id = :candidateId and c.libraryId = :libraryId")
    Optional<Candidate> lockByIdAndLibraryId(
            @Param("candidateId") UUID candidateId,
            @Param("libraryId") UUID libraryId
    );
    Optional<Candidate> findByUserId(UUID userId);

    @Query("select c.userId from Candidate c where c.libraryId = :libraryId and c.status = "
            + "com.librarymanagement.candidate.CandidateStatus.ACTIVE")
    List<UUID> findActiveUserIdsByLibraryId(@Param("libraryId") UUID libraryId);
    boolean existsByLibraryIdAndEmailIgnoreCase(UUID libraryId, String email);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, UUID id);
    boolean existsByUserId(UUID userId);
}
