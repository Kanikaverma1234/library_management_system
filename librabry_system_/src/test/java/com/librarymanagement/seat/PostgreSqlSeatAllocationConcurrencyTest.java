package com.librarymanagement.seat;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class PostgreSqlSeatAllocationConcurrencyTest {

    @Test
    void databaseConstraintAllowsOnlyOneConcurrentActiveAllocationPerSeat() throws Exception {
        String url = System.getenv("PHASE6_TEST_DATABASE_URL");
        assumeTrue(url != null && !url.isBlank(),
                "Set PHASE6_TEST_DATABASE_URL to an isolated PostgreSQL test database to run this integration test.");
        String username = System.getenv("PHASE6_TEST_DATABASE_USERNAME");
        String password = System.getenv("PHASE6_TEST_DATABASE_PASSWORD");
        assumeTrue(username != null && password != null,
                "Set PHASE6_TEST_DATABASE_USERNAME and PHASE6_TEST_DATABASE_PASSWORD.");

        UUID libraryId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        UUID seatId = UUID.randomUUID();
        UUID candidateOne = UUID.randomUUID();
        UUID candidateTwo = UUID.randomUUID();
        UUID userOne = UUID.randomUUID();
        UUID userTwo = UUID.randomUUID();
        String suffix = UUID.randomUUID().toString().replace("-", "");

        try (Connection setup = DriverManager.getConnection(url, username, password)) {
            assumeTrue(hasVersionFour(setup), "V4 must be applied to the isolated PostgreSQL test database.");
            insertLibrary(setup, libraryId, "LIB" + suffix);
            insertUser(setup, userOne, libraryId, "one-" + suffix);
            insertUser(setup, userTwo, libraryId, "two-" + suffix);
            insertCandidate(setup, candidateOne, userOne, libraryId, "one-" + suffix);
            insertCandidate(setup, candidateTwo, userTwo, libraryId, "two-" + suffix);
            insertRoom(setup, roomId, libraryId, "room-" + suffix);
            insertSeat(setup, seatId, roomId, libraryId, "seat-" + suffix);

            CountDownLatch start = new CountDownLatch(1);
            ExecutorService executor = Executors.newFixedThreadPool(2);
            try {
                Future<Boolean> first = executor.submit(() ->
                        attemptAllocation(url, username, password, start, libraryId, candidateOne, seatId));
                Future<Boolean> second = executor.submit(() ->
                        attemptAllocation(url, username, password, start, libraryId, candidateTwo, seatId));
                start.countDown();
                boolean firstInserted = first.get();
                boolean secondInserted = second.get();
                assertNotEquals(firstInserted, secondInserted,
                        "The partial unique index must reject one of two concurrent allocations.");
            } finally {
                executor.shutdownNow();
            }
        } finally {
            cleanup(url, username, password, libraryId, seatId, roomId,
                    candidateOne, candidateTwo, userOne, userTwo);
        }
    }

    private boolean attemptAllocation(
            String url, String username, String password, CountDownLatch start,
            UUID libraryId, UUID candidateId, UUID seatId
    ) throws Exception {
        start.await();
        try (Connection connection = DriverManager.getConnection(url, username, password);
             PreparedStatement statement = connection.prepareStatement("""
                     insert into seat_allocations
                         (id, library_id, candidate_id, seat_id, status, allocated_at)
                     values (?, ?, ?, ?, 'ACTIVE', ?)
                     """)) {
            statement.setObject(1, UUID.randomUUID());
            statement.setObject(2, libraryId);
            statement.setObject(3, candidateId);
            statement.setObject(4, seatId);
            statement.setObject(5, OffsetDateTime.ofInstant(Instant.now(), ZoneOffset.UTC));
            statement.executeUpdate();
            return true;
        } catch (SQLException ex) {
            if ("23505".equals(ex.getSQLState())) {
                return false;
            }
            throw ex;
        }
    }

    private boolean hasVersionFour(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("""
                     select exists (
                         select 1 from flyway_schema_history
                         where version = '4' and success = true
                     )
                     """)) {
            return result.next() && result.getBoolean(1);
        }
    }

    private void insertLibrary(Connection c, UUID id, String code) throws SQLException {
        try (PreparedStatement s = c.prepareStatement(
                "insert into libraries (id, library_code, name, status, timezone) values (?, ?, ?, 'ACTIVE', 'Asia/Kolkata')")) {
            s.setObject(1, id);
            s.setString(2, code);
            s.setString(3, code);
            s.executeUpdate();
        }
    }

    private void insertUser(Connection c, UUID id, UUID libraryId, String suffix) throws SQLException {
        try (PreparedStatement s = c.prepareStatement(
                "insert into users (id, library_id, email, password_hash, full_name) values (?, ?, ?, 'test-hash', 'Test User')")) {
            s.setObject(1, id);
            s.setObject(2, libraryId);
            s.setString(3, suffix + "@example.test");
            s.executeUpdate();
        }
    }

    private void insertCandidate(Connection c, UUID id, UUID userId, UUID libraryId, String suffix)
            throws SQLException {
        try (PreparedStatement s = c.prepareStatement("""
                insert into candidates
                    (id, library_id, user_id, candidate_code, full_name, email, phone_number, address)
                values (?, ?, ?, ?, 'Test Candidate', ?, '1000000000', 'Test Address')
                """)) {
            s.setObject(1, id);
            s.setObject(2, libraryId);
            s.setObject(3, userId);
            s.setString(4, "C" + suffix);
            s.setString(5, "candidate-" + suffix + "@example.test");
            s.executeUpdate();
        }
    }

    private void insertRoom(Connection c, UUID id, UUID libraryId, String name) throws SQLException {
        try (PreparedStatement s = c.prepareStatement(
                "insert into rooms (id, library_id, name, status) values (?, ?, ?, 'ACTIVE')")) {
            s.setObject(1, id);
            s.setObject(2, libraryId);
            s.setString(3, name);
            s.executeUpdate();
        }
    }

    private void insertSeat(Connection c, UUID id, UUID roomId, UUID libraryId, String number)
            throws SQLException {
        try (PreparedStatement s = c.prepareStatement("""
                insert into seats (id, library_id, room_id, seat_number, seat_type, status)
                values (?, ?, ?, ?, 'STANDARD', 'AVAILABLE')
                """)) {
            s.setObject(1, id);
            s.setObject(2, libraryId);
            s.setObject(3, roomId);
            s.setString(4, number);
            s.executeUpdate();
        }
    }

    private void cleanup(
            String url, String username, String password, UUID libraryId, UUID seatId, UUID roomId,
            UUID candidateOne, UUID candidateTwo, UUID userOne, UUID userTwo
    ) throws SQLException {
        try (Connection c = DriverManager.getConnection(url, username, password)) {
            for (String sql : new String[]{
                    "delete from seat_allocations where seat_id = ?",
                    "delete from seats where id = ?",
                    "delete from rooms where id = ?",
                    "delete from candidates where id in (?, ?)",
                    "delete from users where id in (?, ?)",
                    "delete from libraries where id = ?"
            }) {
                try (PreparedStatement s = c.prepareStatement(sql)) {
                    switch (sql) {
                        case "delete from seat_allocations where seat_id = ?" -> s.setObject(1, seatId);
                        case "delete from seats where id = ?" -> s.setObject(1, seatId);
                        case "delete from rooms where id = ?" -> s.setObject(1, roomId);
                        case "delete from candidates where id in (?, ?)" -> {
                            s.setObject(1, candidateOne);
                            s.setObject(2, candidateTwo);
                        }
                        case "delete from users where id in (?, ?)" -> {
                            s.setObject(1, userOne);
                            s.setObject(2, userTwo);
                        }
                        default -> s.setObject(1, libraryId);
                    }
                    s.executeUpdate();
                }
            }
        }
    }
}
