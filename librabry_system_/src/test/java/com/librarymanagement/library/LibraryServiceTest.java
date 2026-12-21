package com.librarymanagement.library;

import com.librarymanagement.audit.AuditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class LibraryServiceTest {

    private LibraryRepository libraryRepository;
    private LibraryService libraryService;

    @BeforeEach
    void setUp() {
        libraryRepository = mock(LibraryRepository.class);
        libraryService = new LibraryService(libraryRepository, mock(AuditService.class));
    }

    @Test
    void activeLibrarySearchDoesNotUseNullableSearchPredicate() {
        PageRequest pageable = PageRequest.of(0, 100);
        when(libraryRepository.findByStatus(LibraryStatus.ACTIVE, pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        var result = libraryService.search(null, LibraryStatus.ACTIVE, pageable);

        assertEquals(0, result.totalElements());
        verify(libraryRepository).findByStatus(LibraryStatus.ACTIVE, pageable);
        verifyNoMoreInteractions(libraryRepository);
    }

    @Test
    void filteredSearchAppliesStatusToBothNameAndCodeMatches() {
        PageRequest pageable = PageRequest.of(0, 20);
        when(libraryRepository.findByStatusAndNameContainingIgnoreCaseOrStatusAndLibraryCodeContainingIgnoreCase(
                LibraryStatus.ACTIVE, "supreme", LibraryStatus.ACTIVE, "supreme", pageable
        )).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        libraryService.search(" supreme ", LibraryStatus.ACTIVE, pageable);

        verify(libraryRepository).findByStatusAndNameContainingIgnoreCaseOrStatusAndLibraryCodeContainingIgnoreCase(
                LibraryStatus.ACTIVE, "supreme", LibraryStatus.ACTIVE, "supreme", pageable
        );
        verifyNoMoreInteractions(libraryRepository);
    }
}
