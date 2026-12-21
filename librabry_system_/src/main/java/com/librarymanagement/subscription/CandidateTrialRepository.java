package com.librarymanagement.subscription;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;
import java.time.Instant;

public interface CandidateTrialRepository extends JpaRepository<CandidateTrial, UUID> {

    @Query("select t from CandidateTrial t where t.candidateId = :candidateId")
    Optional<CandidateTrial> findTrialByCandidateId(UUID candidateId);

    java.util.List<CandidateTrial> findByStatusAndExpiresAtLessThanEqual(TrialStatus status, Instant at);

    java.util.List<CandidateTrial> findByStatusAndExpiresAtGreaterThanEqualAndExpiresAtLessThan(
            TrialStatus status, Instant from, Instant to
    );
}
