package com.librarymanagement.candidate;

import com.librarymanagement.library.Library;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class CandidateIdGeneratorTest {

    @Test
    void obtainsNextIdWithAnAtomicPerLibraryYearUpsert() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(), any())).thenReturn(27L);
        CandidateIdGenerator generator = new CandidateIdGenerator(jdbcTemplate);
        Library library = Library.create(
                "LIB",
                "Main Library",
                null,
                null,
                null,
                LocalTime.of(8, 0),
                LocalTime.of(21, 0),
                "Asia/Kolkata"
        );

        String candidateId = generator.next(library);

        assertTrue(candidateId.matches("LIB\\d{4}000027"));
        verify(jdbcTemplate).queryForObject(
                argThat(sql -> sql.contains("ON CONFLICT (library_id, sequence_year)")
                        && sql.contains("RETURNING last_value")),
                eq(Long.class),
                eq(library.getId()),
                anyInt()
        );
    }
}
