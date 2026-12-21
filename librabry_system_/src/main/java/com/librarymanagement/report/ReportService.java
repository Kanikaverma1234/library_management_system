package com.librarymanagement.report;

import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.common.response.PaginatedResponse;
import com.librarymanagement.common.diagnostics.DashboardRequestTrace;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.security.LibraryAccessService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.Objects;
import java.util.UUID;

@Service
public class ReportService {

    private static final Logger logger = LoggerFactory.getLogger(ReportService.class);

    private final JdbcTemplate jdbcTemplate;
    private final LibraryService libraryService;
    private final LibraryAccessService accessService;
    private final ZoneId applicationZone;

    public ReportService(
            JdbcTemplate jdbcTemplate,
            LibraryService libraryService,
            LibraryAccessService accessService,
            @org.springframework.beans.factory.annotation.Value("${app.timezone:Asia/Kolkata}") String applicationZone
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.libraryService = libraryService;
        this.accessService = accessService;
        this.applicationZone = ZoneId.of(applicationZone);
    }

    @Transactional(readOnly = true)
    public DashboardSummary dashboard(UUID libraryId) {
        return DashboardRequestTrace.run(
                "ReportService",
                "Validate requested library and calculate dashboard metrics",
                () -> dashboardMetrics(libraryId)
        );
    }

    private DashboardSummary dashboardMetrics(UUID libraryId) {
        validateScope(libraryId);
        if (!accessService.hasAnyRole("SUPER_ADMIN", "LIBRARY_ADMIN", "RECEPTIONIST")) {
            throw new ApiException("Your role cannot access operational dashboard data.", ErrorCode.FORBIDDEN);
        }
        LocalDate today = LocalDate.now(applicationZone);
        LocalDate monthStart = today.withDayOfMonth(1);
        Instant todayStart = today.atStartOfDay(applicationZone).toInstant();
        Instant tomorrowStart = today.plusDays(1).atStartOfDay(applicationZone).toInstant();
        Instant monthStartInstant = monthStart.atStartOfDay(applicationZone).toInstant();
        BigDecimal todayCollections = scopedMoney("Collections received today", """
                select coalesce(sum(p.amount - p.refunded_amount), 0)
                from payments p
                where p.received_at >= ? and p.received_at < ?
                """, libraryId, "p.library_id", todayStart, tomorrowStart);
        BigDecimal monthCollections = scopedMoney("Collections received this month", """
                select coalesce(sum(p.amount - p.refunded_amount), 0)
                from payments p
                where p.received_at >= ? and p.received_at < ?
                """, libraryId, "p.library_id", monthStartInstant, tomorrowStart);
        long totalCandidates = scopedCount("Total candidates", "select count(*) from candidates", libraryId);
        long activeCandidates = scopedCount("Active candidates",
                "select count(*) from candidates where status = 'ACTIVE'", libraryId);
        long currentlyCheckedInCandidates = scopedCount("Currently checked-in candidates",
                "select count(*) from attendances where status = 'CHECKED_IN'", libraryId);
        long totalStaff = scopedCount("Total active staff", """
                        select count(distinct u.id)
                        from users u
                        join user_roles ur on ur.user_id = u.id
                        join roles r on r.id = ur.role_id
                        where u.account_status = 'ACTIVE'
                          and r.name in ('LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT')
                        """, libraryId, "u.library_id");
        long totalFloors = scopedCount("Total floors", "select count(*) from library_floors", libraryId);
        long activeFloors = scopedCount("Active floors",
                "select count(*) from library_floors where status = 'ACTIVE'", libraryId);
        long totalRooms = scopedCount("Total rooms", "select count(*) from rooms", libraryId);
        long activeRooms = scopedCount("Active rooms",
                "select count(*) from rooms where status = 'ACTIVE'", libraryId);
        long activeAllocations = scopedCount("Active seat allocations",
                "select count(*) from seat_allocations where status = 'ACTIVE'", libraryId);
        long todayAttendance = scopedCount("Attendance records today",
                "select count(*) from attendances where attendance_date = ?",
                libraryId, "library_id", Date.valueOf(today));
        long todayCheckOuts = scopedCount("Check-outs today", """
                select count(*) from attendances
                where checked_out_at >= ? and checked_out_at < ?
                """, libraryId, "library_id", todayStart, tomorrowStart);
        long pendingPayments = scopedCount("Subscriptions with a pending balance", """
                select count(*) from candidate_subscriptions where remaining_balance > 0
                """, libraryId);
        long totalSeats = scopedCount("Total seats", "select count(*) from seats", libraryId);
        long occupiedSeats = scopedCount("Occupied seats", """
                select count(*)
                from seat_allocations allocation
                join attendances attendance
                  on attendance.candidate_id = allocation.candidate_id and attendance.status = 'CHECKED_IN'
                where allocation.status = 'ACTIVE'
                """, libraryId, "allocation.library_id");
        long availableSeats = scopedCount("Available seats", """
                select count(*) from seats s
                where s.status = 'AVAILABLE'
                  and not exists (
                      select 1 from seat_allocations allocation
                      where allocation.seat_id = s.id and allocation.status = 'ACTIVE'
                  )
                """, libraryId, "s.library_id");
        long activeSubscriptions = scopedCount("Active subscriptions",
                "select count(*) from candidate_subscriptions where status in ('ACTIVE', 'GRACE')", libraryId);
        long expiredSubscriptions = scopedCount("Expired subscriptions",
                "select count(*) from candidate_subscriptions where status = 'EXPIRED'", libraryId);
        long trialCandidates = scopedCount("Active trials",
                "select count(*) from candidate_trials where status = 'ACTIVE' and expires_at > now()", libraryId);
        BigDecimal outstandingPayments = scopedMoney("Outstanding subscription balance",
                "select coalesce(sum(remaining_balance), 0) from candidate_subscriptions",
                libraryId, "library_id");
        BigDecimal totalRefunds = scopedMoney("Total payment refunds", """
                        select coalesce(sum(r.amount), 0) from payment_refunds r
                        join payments p on p.id = r.payment_id
                        """, libraryId, "p.library_id");
        return DashboardRequestTrace.run(
                "Dashboard aggregation",
                "Assemble successful metric query results into DashboardSummary",
                () -> new DashboardSummary(
                        totalCandidates, activeCandidates, currentlyCheckedInCandidates,
                        totalStaff, totalFloors, activeFloors, totalRooms, activeRooms,
                        activeAllocations, todayAttendance, totalSeats, occupiedSeats, availableSeats,
                        activeSubscriptions, expiredSubscriptions, trialCandidates,
                        todayCollections, monthCollections, outstandingPayments, totalRefunds,
                        todayAttendance, todayCheckOuts, pendingPayments
                )
        );
    }

    @Transactional(readOnly = true)
    public DashboardCharts dashboardCharts(UUID libraryId, LocalDate from, LocalDate to) {
        validateScope(libraryId);
        if (!accessService.hasAnyRole("SUPER_ADMIN", "LIBRARY_ADMIN", "RECEPTIONIST")) {
            throw new ApiException("Your role cannot access operational dashboard data.", ErrorCode.FORBIDDEN);
        }
        LocalDate end = to == null ? LocalDate.now(applicationZone) : to;
        LocalDate start = from == null ? end.minusDays(29) : from;
        validateRange(start, end);

        List<DashboardCharts.RegistrationPoint> registrations = jdbcTemplate.query("""
                        select days.day::date as day, count(c.id) as registrations
                        from generate_series(?::date, ?::date, interval '1 day') days(day)
                        left join candidates c
                          on c.library_id = ? and c.registration_date = days.day::date
                        group by days.day
                        order by days.day
                        """,
                (rs, rowNum) -> new DashboardCharts.RegistrationPoint(
                        rs.getDate("day").toLocalDate(), rs.getLong("registrations")),
                Date.valueOf(start), Date.valueOf(end), libraryId
        );
        List<DashboardCharts.RevenuePoint> revenue = jdbcTemplate.query("""
                        with months as (
                            select generate_series(
                                date_trunc('month', ?::date),
                                date_trunc('month', ?::date),
                                interval '1 month'
                            )::date as month
                        )
                        select months.month, coalesce(sum(p.amount - p.refunded_amount), 0) as revenue
                        from months
                        left join payments p
                          on p.library_id = ?
                         and p.received_at >= (greatest(months.month, ?::date)::timestamp at time zone ?)
                         and p.received_at < (least(months.month + 1, ?::date + 1)::timestamp at time zone ?)
                        group by months.month
                        order by months.month
                        """,
                (rs, rowNum) -> new DashboardCharts.RevenuePoint(
                        rs.getDate("month").toLocalDate(), rs.getBigDecimal("revenue")),
                Date.valueOf(start), Date.valueOf(end), libraryId,
                Date.valueOf(start), applicationZone.getId(),
                Date.valueOf(end), applicationZone.getId()
        );
        List<DashboardCharts.AttendancePoint> attendance = jdbcTemplate.query("""
                        with days as (
                            select generate_series(?::date, ?::date, interval '1 day')::date as day
                        )
                        select days.day,
                               count(a.id) filter (where a.attendance_date = days.day) as check_ins,
                               count(a.id) filter (where a.checked_out_at is not null
                                   and (a.checked_out_at at time zone ?)::date = days.day) as check_outs
                        from days
                        left join attendances a
                          on a.library_id = ?
                         and (a.attendance_date = days.day
                              or (a.checked_out_at >= (days.day::timestamp at time zone ?)
                                  and a.checked_out_at < ((days.day + 1)::timestamp at time zone ?)))
                        group by days.day
                        order by days.day
                        """,
                (rs, rowNum) -> new DashboardCharts.AttendancePoint(
                        rs.getDate("day").toLocalDate(), rs.getLong("check_ins"), rs.getLong("check_outs")),
                Date.valueOf(start), Date.valueOf(end), applicationZone.getId(), libraryId,
                applicationZone.getId(), applicationZone.getId()
        );
        List<DashboardCharts.StatusCount> statuses = jdbcTemplate.query("""
                        select status, sum(count)::bigint as count
                        from (
                            select status, count(*) as count
                            from candidate_subscriptions
                            where library_id = ?
                            group by status
                            union all
                            select 'TRIAL' as status, count(*) as count
                            from candidate_trials
                            where library_id = ? and status = 'ACTIVE' and expires_at > current_timestamp
                        ) subscription_statuses
                        group by status
                        order by status
                        """,
                (rs, rowNum) -> new DashboardCharts.StatusCount(
                        rs.getString("status"), rs.getLong("count")),
                libraryId, libraryId
        );
        return new DashboardCharts(start, end, registrations, revenue, attendance, statuses);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<Map<String, Object>> operationalReport(
            UUID libraryId,
            ReportType type,
            LocalDate from,
            LocalDate to,
            int page,
            int size
    ) {
        validateReportRole(type);
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException("Page must be non-negative and size must be between 1 and 100.",
                    ErrorCode.VALIDATION_ERROR);
        }
        validateScope(libraryId);
        LocalDate start = from == null ? LocalDate.now(applicationZone).minusDays(30) : from;
        LocalDate end = to == null ? LocalDate.now(applicationZone) : to;
        validateRange(start, end);

        String query;
        String countQuery;
        Object[] args;
        switch (type) {
            case CANDIDATE_REGISTRATION -> {
                query = """
                        select id, candidate_code, full_name, email, phone_number, status, registration_date
                        from candidates
                        where (cast(? as uuid) is null or library_id = ?)
                          and registration_date >= ? and registration_date < ?
                        order by registration_date desc
                        """;
                countQuery = """
                        select count(*) from candidates
                        where (cast(? as uuid) is null or library_id = ?)
                          and registration_date >= ? and registration_date < ?
                        """;
                args = new Object[]{libraryId, libraryId, Date.valueOf(start), Date.valueOf(end.plusDays(1))};
            }
            case SUBSCRIPTION_EXPIRY -> {
                query = """
                        select s.id, s.candidate_id, c.candidate_code, c.full_name, s.status,
                               s.starts_at, s.expires_at, s.duration_days, s.price_snapshot
                        from candidate_subscriptions s
                        join candidates c on c.id = s.candidate_id and c.library_id = s.library_id
                        where (cast(? as uuid) is null or s.library_id = ?)
                          and s.status <> 'CANCELLED'
                          and s.expires_at >= ? and s.expires_at < ?
                        order by s.expires_at
                        """;
                countQuery = """
                        select count(*) from candidate_subscriptions s
                        where (cast(? as uuid) is null or s.library_id = ?)
                          and s.status <> 'CANCELLED'
                          and s.expires_at >= ? and s.expires_at < ?
                        """;
                args = new Object[]{
                        libraryId, libraryId,
                        start.atStartOfDay(applicationZone).toInstant(),
                        end.plusDays(1).atStartOfDay(applicationZone).toInstant()
                };
            }
            case ATTENDANCE -> {
                query = """
                        select a.id, a.candidate_id, c.candidate_code, c.full_name, a.attendance_date,
                               a.checked_in_at, a.checked_out_at, a.status,
                               case when a.checked_out_at is null then null
                                    else extract(epoch from (a.checked_out_at - a.checked_in_at)) end as seconds_spent
                        from attendances a
                        join candidates c on c.id = a.candidate_id and c.library_id = a.library_id
                        where (cast(? as uuid) is null or a.library_id = ?)
                          and a.attendance_date >= ? and a.attendance_date < ?
                        order by a.attendance_date desc, a.checked_in_at desc
                        """;
                countQuery = """
                        select count(*) from attendances
                        where (cast(? as uuid) is null or library_id = ?)
                          and attendance_date >= ? and attendance_date < ?
                        """;
                args = new Object[]{libraryId, libraryId, Date.valueOf(start), Date.valueOf(end.plusDays(1))};
            }
            case SEAT_OCCUPANCY -> {
                query = """
                        select s.id, s.room_id, r.floor_id, s.seat_number, s.seat_type, s.status,
                               a.candidate_id, c.candidate_code, c.full_name
                        from seats s
                        join rooms r on r.id = s.room_id and r.library_id = s.library_id
                        left join seat_allocations a on a.seat_id = s.id and a.status = 'ACTIVE'
                        left join candidates c on c.id = a.candidate_id and c.library_id = a.library_id
                        where (cast(? as uuid) is null or s.library_id = ?)
                        order by r.floor_id, r.name, s.seat_number
                        """;
                countQuery = "select count(*) from seats where (cast(? as uuid) is null or library_id = ?)";
                args = new Object[]{libraryId, libraryId};
            }
            case LIBRARY_PERFORMANCE -> {
                query = """
                        select l.id as library_id, l.library_code, l.name, l.status,
                               (select count(*) from candidates c where c.library_id = l.id) as candidates,
                               (select count(*) from seats s where s.library_id = l.id) as seats,
                               (select count(*) from attendances a where a.library_id = l.id
                                  and a.status = 'CHECKED_IN') as checked_in_candidates,
                               (select count(*) from candidate_subscriptions cs where cs.library_id = l.id
                                  and cs.status in ('ACTIVE', 'GRACE')) as active_subscriptions,
                               (select coalesce(sum(p.amount - p.refunded_amount), 0) from payments p
                                  where p.library_id = l.id) as net_collections,
                               (select coalesce(sum(cs.remaining_balance), 0) from candidate_subscriptions cs
                                  where cs.library_id = l.id) as outstanding_balance
                        from libraries l
                        where (cast(? as uuid) is null or l.id = ?)
                        order by l.name
                        """;
                countQuery = "select count(*) from libraries where (cast(? as uuid) is null or id = ?)";
                args = new Object[]{libraryId, libraryId};
            }
            case DAILY_COLLECTION -> {
                query = """
                        select (p.received_at at time zone ?)::date as collection_date,
                               count(*) as payment_count,
                               sum(p.amount) as gross_amount,
                               sum(p.refunded_amount) as refunded_amount,
                               sum(p.amount - p.refunded_amount) as net_amount
                        from payments p
                        where (cast(? as uuid) is null or p.library_id = ?)
                          and p.received_at >= ? and p.received_at < ?
                        group by collection_date order by collection_date desc
                        """;
                countQuery = """
                        select count(*) from (
                            select (received_at at time zone ?)::date
                            from payments where (cast(? as uuid) is null or library_id = ?)
                              and received_at >= ? and received_at < ?
                            group by 1
                        ) daily
                        """;
                args = new Object[]{
                        applicationZone.getId(), libraryId, libraryId,
                        start.atStartOfDay(applicationZone).toInstant(),
                        end.plusDays(1).atStartOfDay(applicationZone).toInstant()
                };
            }
            case MONTHLY_COLLECTION -> {
                query = """
                        select date_trunc('month', p.received_at at time zone ?)::date as collection_month,
                               count(*) as payment_count,
                               sum(p.amount) as gross_amount,
                               sum(p.refunded_amount) as refunded_amount,
                               sum(p.amount - p.refunded_amount) as net_amount
                        from payments p
                        where (cast(? as uuid) is null or p.library_id = ?)
                          and p.received_at >= ? and p.received_at < ?
                        group by collection_month order by collection_month desc
                        """;
                countQuery = """
                        select count(*) from (
                            select date_trunc('month', received_at at time zone ?)
                            from payments where (cast(? as uuid) is null or library_id = ?)
                              and received_at >= ? and received_at < ?
                            group by 1
                        ) monthly
                        """;
                args = new Object[]{
                        applicationZone.getId(), libraryId, libraryId,
                        start.atStartOfDay(applicationZone).toInstant(),
                        end.plusDays(1).atStartOfDay(applicationZone).toInstant()
                };
            }
            case PAYMENT_METHOD_BREAKDOWN -> {
                query = """
                        select p.payment_method, count(*) as payment_count,
                               sum(p.amount) as gross_amount, sum(p.refunded_amount) as refunded_amount,
                               sum(p.amount - p.refunded_amount) as net_amount
                        from payments p
                        where (cast(? as uuid) is null or p.library_id = ?)
                          and p.received_at >= ? and p.received_at < ?
                        group by p.payment_method order by p.payment_method
                        """;
                countQuery = """
                        select count(distinct payment_method) from payments
                        where (cast(? as uuid) is null or library_id = ?)
                          and received_at >= ? and received_at < ?
                        """;
                args = new Object[]{
                        libraryId, libraryId,
                        start.atStartOfDay(applicationZone).toInstant(),
                        end.plusDays(1).atStartOfDay(applicationZone).toInstant()
                };
            }
            case REFUND -> {
                query = """
                        select r.id, r.payment_id, p.receipt_number, p.candidate_id,
                               c.candidate_code, c.full_name, r.amount, r.reason, r.reference,
                               r.processed_by, r.processed_at
                        from payment_refunds r
                        join payments p on p.id = r.payment_id
                        join candidates c on c.id = p.candidate_id and c.library_id = p.library_id
                        where (cast(? as uuid) is null or p.library_id = ?)
                          and r.processed_at >= ? and r.processed_at < ?
                        order by r.processed_at desc
                        """;
                countQuery = """
                        select count(*) from payment_refunds r
                        join payments p on p.id = r.payment_id
                        where (cast(? as uuid) is null or p.library_id = ?)
                          and r.processed_at >= ? and r.processed_at < ?
                        """;
                args = new Object[]{
                        libraryId, libraryId,
                        start.atStartOfDay(applicationZone).toInstant(),
                        end.plusDays(1).atStartOfDay(applicationZone).toInstant()
                };
            }
            case OUTSTANDING_BALANCE -> {
                query = """
                        select s.id as subscription_id, s.candidate_id, c.candidate_code, c.full_name,
                               s.price_snapshot as total_amount, s.amount_paid, s.amount_refunded,
                               s.remaining_balance, s.payment_status, s.status as subscription_status,
                               s.expires_at
                        from candidate_subscriptions s
                        join candidates c on c.id = s.candidate_id and c.library_id = s.library_id
                        where (cast(? as uuid) is null or s.library_id = ?) and s.remaining_balance > 0
                        order by s.remaining_balance desc, s.expires_at
                        """;
                countQuery = """
                        select count(*) from candidate_subscriptions
                        where (cast(? as uuid) is null or library_id = ?) and remaining_balance > 0
                        """;
                args = new Object[]{libraryId, libraryId};
            }
            case SUBSCRIPTION_REVENUE -> {
                query = """
                        select s.id as subscription_id, c.candidate_code, c.full_name, p.name as plan_name,
                               s.price_snapshot as subscription_amount, s.amount_paid, s.amount_refunded,
                               s.remaining_balance, s.payment_status, s.starts_at, s.expires_at
                        from candidate_subscriptions s
                        join candidates c on c.id = s.candidate_id and c.library_id = s.library_id
                        join subscription_plans p on p.id = s.plan_id
                        where (cast(? as uuid) is null or s.library_id = ?)
                          and s.starts_at >= ? and s.starts_at < ?
                        order by s.starts_at desc
                        """;
                countQuery = """
                        select count(*) from candidate_subscriptions
                        where (cast(? as uuid) is null or library_id = ?)
                          and starts_at >= ? and starts_at < ?
                        """;
                args = new Object[]{
                        libraryId, libraryId,
                        start.atStartOfDay(applicationZone).toInstant(),
                        end.plusDays(1).atStartOfDay(applicationZone).toInstant()
                };
            }
            default -> throw new ApiException("Unsupported report type.", ErrorCode.BAD_REQUEST);
        }

        Object[] queryArgs = append(args, size, (long) page * size);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                query + " limit ? offset ?",
                jdbcParameters(queryArgs)
        );
        Long total = jdbcTemplate.queryForObject(countQuery, Long.class, jdbcParameters(args));
        long totalElements = total == null ? 0 : total;
        return new PaginatedResponse<>(
                rows,
                page,
                size,
                totalElements,
                (totalElements + size - 1) / size
        );
    }

    @Transactional(readOnly = true)
    public String exportCsv(UUID libraryId, ReportType type, LocalDate from, LocalDate to) {
        validateReportRole(type);
        PaginatedResponse<Map<String, Object>> firstPage =
                operationalReport(libraryId, type, from, to, 0, 100);
        if (firstPage.totalElements() > 10_000) {
            throw new ApiException("CSV export is limited to 10,000 rows.", ErrorCode.VALIDATION_ERROR);
        }
        List<Map<String, Object>> rows = new ArrayList<>(firstPage.items());
        int pages = (int) firstPage.totalPages();
        for (int page = 1; page < pages; page++) {
            rows.addAll(operationalReport(libraryId, type, from, to, page, 100).items());
        }
        if (rows.isEmpty()) {
            return "";
        }
        List<String> headers = new ArrayList<>(rows.getFirst().keySet());
        StringBuilder csv = new StringBuilder();
        csv.append(headers.stream().map(this::csvCell).collect(java.util.stream.Collectors.joining(",")))
                .append("\r\n");
        for (Map<String, Object> row : rows) {
            csv.append(headers.stream().map(header -> csvCell(row.get(header)))
                    .collect(java.util.stream.Collectors.joining(","))).append("\r\n");
        }
        return csv.toString();
    }

    private void validateScope(UUID libraryId) {
        if (libraryId == null) {
            if (!accessService.isSuperAdmin()) {
                throw new ApiException("System-wide reporting requires SUPER_ADMIN access.", ErrorCode.FORBIDDEN);
            }
        } else {
            if (!accessService.canAccess(libraryId)) {
                throw new ApiException("You cannot access this library.", ErrorCode.FORBIDDEN);
            }
            libraryService.requireLibrary(libraryId);
        }
    }

    private void validateReportRole(ReportType type) {
        boolean allowed = switch (type) {
            case DAILY_COLLECTION, MONTHLY_COLLECTION, PAYMENT_METHOD_BREAKDOWN, REFUND,
                    OUTSTANDING_BALANCE, SUBSCRIPTION_REVENUE ->
                    accessService.hasAnyRole("SUPER_ADMIN", "LIBRARY_ADMIN", "ACCOUNTANT");
            case ATTENDANCE, SEAT_OCCUPANCY ->
                    accessService.hasAnyRole("SUPER_ADMIN", "LIBRARY_ADMIN", "RECEPTIONIST");
            case CANDIDATE_REGISTRATION ->
                    accessService.hasAnyRole("SUPER_ADMIN", "LIBRARY_ADMIN", "RECEPTIONIST");
            case SUBSCRIPTION_EXPIRY ->
                    accessService.hasAnyRole("SUPER_ADMIN", "LIBRARY_ADMIN", "RECEPTIONIST", "ACCOUNTANT");
            case LIBRARY_PERFORMANCE -> accessService.hasAnyRole("SUPER_ADMIN", "LIBRARY_ADMIN");
        };
        if (!allowed) {
            throw new ApiException("Your role cannot access this report.", ErrorCode.FORBIDDEN);
        }
    }

    private long scopedCount(String metric, String sql, UUID libraryId) {
        return scopedCount(metric, sql, libraryId, "library_id");
    }

    private long scopedCount(String metric, String sql, UUID libraryId, String libraryColumn, Object... parameters) {
        String query = libraryId == null ? sql : sql + (containsWhereClause(sql) ? " and " : " where ")
                + libraryColumn + " = ?";
        Object[] arguments = libraryId == null ? parameters : append(parameters, libraryId);
        try {
            Long result = DashboardRequestTrace.run(
                    "PostgreSQL query",
                    metric + ": " + query,
                    () -> jdbcTemplate.queryForObject(query, Long.class, jdbcParameters(arguments))
            );
            return result == null ? 0 : result;
        } catch (DataAccessException exception) {
            logDashboardQueryFailure(metric, libraryId, query, exception);
            throw exception;
        }
    }

    private BigDecimal scopedMoney(String metric, String sql, UUID libraryId, String libraryColumn, Object... args) {
        String query = libraryId == null ? sql
                : sql + (containsWhereClause(sql) ? " and " : " where ") + libraryColumn + " = ?";
        Object[] queryArgs = libraryId == null ? args : append(args, libraryId);
        try {
            BigDecimal result = DashboardRequestTrace.run(
                    "PostgreSQL query",
                    metric + ": " + query,
                    () -> money(query, queryArgs)
            );
            return result == null ? BigDecimal.ZERO : result;
        } catch (DataAccessException exception) {
            logDashboardQueryFailure(metric, libraryId, query, exception);
            throw exception;
        }
    }

    private void logDashboardQueryFailure(String metric, UUID libraryId, String sql, DataAccessException exception) {
        DashboardRequestTrace.FailureDetails details = DashboardRequestTrace.failureDetails(exception);
        DashboardRequestTrace.Trace trace = DashboardRequestTrace.current();
        logger.error(
                "Dashboard query failed requestId={} path={} libraryId={} roles={} operation={} exceptionClass={} rootCauseClass={} sqlState={} errorMessage={} sql={}",
                trace == null ? null : trace.requestId(),
                trace == null ? null : trace.path(),
                libraryId,
                trace == null ? List.of() : trace.roles(),
                metric,
                details.exceptionClass(),
                details.rootCauseClass(),
                details.sqlState(),
                details.message(),
                sql
        );
    }

    private BigDecimal money(String sql, Object... args) {
        BigDecimal result = jdbcTemplate.queryForObject(sql, BigDecimal.class, jdbcParameters(args));
        return result == null ? BigDecimal.ZERO : result;
    }

    private boolean containsWhereClause(String sql) {
        return java.util.regex.Pattern.compile("(?i)\\bwhere\\b").matcher(sql).find();
    }

    private Object[] jdbcParameters(Object... args) {
        return java.util.Arrays.stream(args)
                .map(value -> value instanceof Instant instant
                        ? OffsetDateTime.ofInstant(instant, ZoneOffset.UTC)
                        : value)
                .toArray();
    }

    private String csvCell(Object value) {
        if (value == null) {
            return "";
        }
        String text = Objects.toString(value);
        if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    private void validateRange(LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new ApiException("The report date range is invalid.", ErrorCode.VALIDATION_ERROR);
        }
        if (to.toEpochDay() - from.toEpochDay() > 3660) {
            throw new ApiException("The report date range cannot exceed ten years.", ErrorCode.VALIDATION_ERROR);
        }
    }

    private Object[] append(Object[] values, Object... extra) {
        Object[] result = java.util.Arrays.copyOf(values, values.length + extra.length);
        System.arraycopy(extra, 0, result, values.length, extra.length);
        return result;
    }
}
