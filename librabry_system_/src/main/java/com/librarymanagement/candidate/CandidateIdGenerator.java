package com.librarymanagement.candidate;

import com.librarymanagement.library.Library;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import java.util.UUID;

@Component
public class CandidateIdGenerator {

    private static final String NEXT_SEQUENCE_SQL = """
            INSERT INTO candidate_sequences (library_id, sequence_year, last_value)
            VALUES (?, ?, 1)
            ON CONFLICT (library_id, sequence_year)
            DO UPDATE SET last_value = candidate_sequences.last_value + 1
            RETURNING last_value
            """;

    private final JdbcTemplate jdbcTemplate;

    public CandidateIdGenerator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public String next(Library library) {
        int year = LocalDate.now(ZoneId.of(library.getTimezone())).getYear();
        Long sequence = jdbcTemplate.queryForObject(
                NEXT_SEQUENCE_SQL,
                Long.class,
                library.getId(),
                year
        );
        if (sequence == null) {
            throw new IllegalStateException("Candidate ID sequence update returned no value.");
        }
        return library.getLibraryCode().toUpperCase(Locale.ROOT)
                + year
                + String.format(Locale.ROOT, "%06d", sequence);
    }
}
