package com.librarymanagement.subscription;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubscriptionPlanRepository extends JpaRepository<SubscriptionPlan, UUID> {

    List<SubscriptionPlan> findByLibraryIdAndActiveTrueOrderByDurationDaysAsc(UUID libraryId);
    List<SubscriptionPlan> findByLibraryIdOrderByDurationDaysAsc(UUID libraryId);
    List<SubscriptionPlan> findByLibraryIdIsNullAndActiveTrueOrderByDurationDaysAsc();
    List<SubscriptionPlan> findByLibraryIdIsNullOrderByDurationDaysAsc();
    Optional<SubscriptionPlan> findByIdAndActiveTrue(UUID id);
    boolean existsByLibraryIdAndNameIgnoreCase(UUID libraryId, String name);
    boolean existsByLibraryIdIsNullAndNameIgnoreCase(String name);
    boolean existsByLibraryIdAndNameIgnoreCaseAndIdNot(UUID libraryId, String name, UUID id);
    boolean existsByLibraryIdIsNullAndNameIgnoreCaseAndIdNot(String name, UUID id);
}
