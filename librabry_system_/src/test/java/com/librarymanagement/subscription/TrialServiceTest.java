package com.librarymanagement.subscription;

import com.librarymanagement.candidate.Candidate;
import com.librarymanagement.common.exception.ApiException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class TrialServiceTest {

    @Test
    void preventsCandidateFromReceivingASecondTrial() {
        CandidateTrialRepository repository = mock(CandidateTrialRepository.class);
        TrialService service = new TrialService(repository);
        Candidate candidate = Candidate.create(
                UUID.randomUUID(), UUID.randomUUID(), "CANDIDATE-1",
                "Reader", "reader@example.test", "123456789", "Address",
                null, null, null, LocalDateTime.now()
        );
        when(repository.findTrialByCandidateId(candidate.getId()))
                .thenReturn(Optional.of(CandidateTrial.start(candidate.getId(), candidate.getLibraryId(),
                        java.time.Instant.now())));

        assertThrows(ApiException.class, () -> service.startForNewCandidate(candidate));
        verify(repository, never()).save(any());
    }
}
