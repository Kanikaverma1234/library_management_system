package com.librarymanagement.seat;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface SeatRepository extends JpaRepository<Seat, UUID> {

    @Query("""
            select s from Seat s
            where s.libraryId = :libraryId
              and (:roomId is null or s.roomId = :roomId)
              and (:status is null or s.status = :status)
              and (:search is null or lower(s.seatNumber) like lower(concat('%', :search, '%')))
            """)
    Page<Seat> search(
            @Param("libraryId") UUID libraryId,
            @Param("roomId") UUID roomId,
            @Param("status") SeatStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    Optional<Seat> findByIdAndLibraryId(UUID id, UUID libraryId);
    boolean existsByRoomIdAndSeatNumberIgnoreCase(UUID roomId, String seatNumber);
    boolean existsByRoomIdAndRowLabelAndBlockNumberAndColumnNumber(
            UUID roomId, String rowLabel, Integer blockNumber, Integer columnNumber
    );
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Seat s where s.id = :id and s.libraryId = :libraryId")
    Optional<Seat> lockByIdAndLibraryId(@Param("id") UUID id, @Param("libraryId") UUID libraryId);

    @Query("""
            select s from Seat s
            where s.libraryId = :libraryId
              and (:floorId is null or exists (
                  select r.id from Room r where r.id = s.roomId and r.floorId = :floorId
              ))
              and (:roomId is null or s.roomId = :roomId)
              and (:status is null or s.status = :status)
            """)
    Page<Seat> filterByLocation(
            @Param("libraryId") UUID libraryId,
            @Param("floorId") UUID floorId,
            @Param("roomId") UUID roomId,
            @Param("status") SeatStatus status,
            Pageable pageable
    );
    boolean existsByRoomIdAndStatusNot(UUID roomId, SeatStatus status);
}
