package com.librarymanagement.subscription;

import com.librarymanagement.candidate.Candidate;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class TrialService {

    private final CandidateTrialRepository trialRepository;

    public TrialService(CandidateTrialRepository trialRepository) {
        this.trialRepository = trialRepository;
    }

    @Transactional
    public TrialResponse startForNewCandidate(Candidate candidate) {
        if (trialRepository.findTrialByCandidateId(candidate.getId()).isPresent()) {
            throw new ApiException("Candidate has already received a free trial.", ErrorCode.CONFLICT);
        }
        CandidateTrial trial = CandidateTrial.start(candidate.getId(), candidate.getLibraryId(), Instant.now());
        return TrialResponse.from(trialRepository.save(trial));
    }

    @Transactional(readOnly = true)
    public TrialResponse get(UUID candidateId) {
        return trialRepository.findTrialByCandidateId(candidateId)
                .map(TrialResponse::from)
                .orElse(null);
    }
}
