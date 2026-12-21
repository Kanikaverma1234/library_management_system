# Dashboard request diagnostics

```mermaid
flowchart TD
    A[Dashboard page] -->|GET dashboard endpoint with bearer access token| B[DashboardDiagnosticsFilter]
    B --> C[Spring Security JWT validation]
    C --> D{Authenticated and authorized?}
    D -->|No| E[401 or 403 response with request ID]
    D -->|Yes| F[ReportController]
    F --> G[ReportService scope and role checks]
    G --> H[Run library-scoped metric SQL queries]
    H --> I{Every query succeeds?}
    I -->|Yes| J[Aggregate real query results]
    J --> K[Success envelope with summary and request ID]
    I -->|No| L[Log sanitized exception, SQLSTATE and parameter-free SQL]
    L --> M[500 response with reference ID]
    K --> N[Development diagnostics panel for SUPER_ADMIN or LIBRARY_ADMIN]
    M --> N
```

In the `dev` profile, `app.diagnostics.dashboard-enabled` enables a request-scoped trace for the library and system dashboard endpoints. The trace reports the actual query stages and any observed failure; it does not substitute data or swallow errors. Diagnostic response details are restricted server-side to `SUPER_ADMIN` and `LIBRARY_ADMIN`. SQL bind values, authorization headers and tokens are not included.

The trace is diagnostic instrumentation, not proof of the live database schema or a live request result. To identify a production failure, correlate the response `requestId` with the backend log from the same running instance.
