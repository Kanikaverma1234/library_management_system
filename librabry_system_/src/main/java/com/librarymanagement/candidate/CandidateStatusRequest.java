package com.librarymanagement.candidate;

import jakarta.validation.constraints.NotNull;

public record CandidateStatusRequest(@NotNull CandidateStatus status) {
}
