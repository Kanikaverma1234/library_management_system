package com.librarymanagement.library;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LibraryRepository extends JpaRepository<Library, UUID> {

    boolean existsByLibraryCodeIgnoreCase(String libraryCode);

    Page<Library> findByStatus(LibraryStatus status, Pageable pageable);

    Page<Library> findByNameContainingIgnoreCaseOrLibraryCodeContainingIgnoreCase(
            String name,
            String libraryCode,
            Pageable pageable
    );

    Page<Library> findByStatusAndNameContainingIgnoreCaseOrStatusAndLibraryCodeContainingIgnoreCase(
            LibraryStatus nameStatus,
            String name,
            LibraryStatus codeStatus,
            String libraryCode,
            Pageable pageable
    );

    List<Library> findAllByStatus(LibraryStatus status, Pageable pageable);

    Optional<Library> findByIdAndStatus(UUID id, LibraryStatus status);
}
