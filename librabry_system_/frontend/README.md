# Smart Library frontend

The React/Vite application lives inside this Spring Boot project. It calls relative `/api/**` URLs, proxies those calls to the local backend during development, and builds static assets into `../src/main/resources/static`.

## Run and build

From `frontend/`:

```powershell
npm install
npm run dev
npm run build
```

Start Spring Boot separately when using Vite development mode. The Vite proxy targets `http://localhost:8080` by default; `VITE_DEV_API_TARGET` can override that development target. The production frontend uses only same-origin relative URLs.

The app uses React Router `HashRouter`. This keeps client-side routes in the URL fragment so Spring does not have to forward arbitrary requests to `index.html`; unknown `/api/**` paths remain backend 404s.

## Authentication

- Login sends `{ "identifier", "password" }` to `POST /api/auth/login`.
- JWT access and refresh tokens are held only in JavaScript memory and sent by the shared Axios client. The access token is refreshed through the backend's existing `POST /api/auth/refresh` endpoint, and logout calls `POST /api/auth/logout`.
- Tokens are not persisted to local or session storage. Reloading the page requires signing in again. Since the backend returns bearer tokens to JavaScript rather than using HttpOnly cookies, an XSS issue could still access in-memory tokens; a future HttpOnly-cookie design would reduce that risk.
- `GET /api/auth/me` provides the actual user ID, library ID and roles. Candidate details come from the candidate-owned `/api/candidates/me` endpoint.
- Authorization is still enforced by Spring Security. Frontend guards only hide pages the user cannot access.
- Staff sign in at `#/login`; candidates sign in separately at `#/candidate-login` using the Candidate ID issued at registration and their initial password. The API authenticates that ID as the candidate username. The candidate form generates a cryptographically random initial password, sends it only in the registration request, and holds it in page memory for staff to share; it is not saved in browser storage.
- The staff workspace is designed for one active library and is branded `Supreme Library`. Super-admin sign-in loads the sole active library from the backend, without relying on its display name or inventing a library ID; it reports a setup error if no active library or multiple active libraries are returned.
- A super-admin can sign in before any library exists. In that case the app keeps the authenticated session and opens Library setup so the first library can be created; it does not treat an empty library table as failed authentication.
- The main application uses the same forest-green and warm-neutral palette as the public home page.
- The public home page reads configured address, phone, email and hours from `GET /api/public/library`. Only these library contact fields are exposed; the endpoint requires exactly one active library.

## Backend API integration map

All JSON responses use the backend `ApiResponse` envelope (`success`, `message`, `data`, `errorCode`, `timestamp`). Candidate/library/room/seat/attendance/audit/report lists use `PaginatedResponse` (`items`, `page`, `pageSize`, `totalElements`, `totalPages`); payment search uses Spring `Page` (`content`, `number`, `totalPages`).

| Area | Used backend routes |
|---|---|
| Authentication | `POST /api/auth/login`, `POST /api/auth/refresh`, `POST /api/auth/logout`, `GET /api/auth/me` |
| Libraries | `GET/POST /api/libraries`, `GET/PUT/DELETE /api/libraries/{libraryId}` |
| Staff | `POST /api/admin/users`, `PUT /api/admin/users/{userId}/roles` |
| Candidates | `GET/POST /api/libraries/{libraryId}/candidates`; `GET/PUT /api/libraries/{libraryId}/candidates/{candidateId}`; `PATCH /api/libraries/{libraryId}/candidates/{candidateId}/status`; `POST /api/libraries/{libraryId}/candidates/{candidateId}/photo`; candidate-owned `GET/PUT /api/candidates/me`, `GET /api/candidates/me/photo`, `POST /api/candidates/me/photo` |
| Floors and rooms | `GET/POST /api/libraries/{libraryId}/floors`; `PUT/DELETE /api/libraries/{libraryId}/floors/{floorId}`; `GET/POST /api/libraries/{libraryId}/rooms`; `PUT/DELETE /api/libraries/{libraryId}/rooms/{roomId}` |
| Seats and allocations | `GET /api/libraries/{libraryId}/seats`; `POST /api/libraries/{libraryId}/seats/rooms/{roomId}`; `GET/PUT/DELETE /api/libraries/{libraryId}/seats/{seatId}`; `GET /api/libraries/{libraryId}/allocations/seats`; `POST /api/libraries/{libraryId}/allocations`; `POST /api/libraries/{libraryId}/allocations/{candidateId}/reassign`; `POST /api/libraries/{libraryId}/allocations/{candidateId}/release`; `GET /api/libraries/{libraryId}/candidates/{candidateId}/allocation` and `/allocation/history`; candidate-owned `GET /api/candidates/me/seat` |
| Attendance | Library endpoints: `POST /api/libraries/{libraryId}/attendance/check-in`, `POST /api/libraries/{libraryId}/attendance/{candidateId}/check-out`, `GET /api/libraries/{libraryId}/attendance`, `GET /api/libraries/{libraryId}/attendance/candidates/{candidateId}` and `/summary`; candidate-owned `GET /api/candidates/me/attendance` and `/summary` |
| Subscription plans and subscriptions | `GET/POST /api/subscription-plans`, `GET /api/subscription-plans/manage`, `PUT /api/subscription-plans/{planId}`; library plan list/manage/create/update under `/api/libraries/{libraryId}/subscription-plans`; candidate-specific library routes for activation, `/renew`, `/extend`, `/cancel`, `/current`, `/history`, `/events`, `/trial`; candidate-owned `/api/candidates/me/subscriptions/current`, `/history`, `/api/candidates/me/trial` |
| Payments and refunds | `POST /api/libraries/{libraryId}/candidates/{candidateId}/subscriptions/{subscriptionId}/payments`; library payment search, refund create/history and subscription financial summary; `/api/candidates/me/payments`, `/api/candidates/me/subscriptions/financial-summary`; staff and candidate receipt JSON/print routes |
| Notifications | `GET /api/notifications/me`, `/unread-count`, `PATCH /api/notifications/me/{notificationId}/read`, `/read-all`, `GET/PUT /api/notifications/me/preferences`, authorized `POST /api/libraries/{libraryId}/announcements` |
| Reports and audit | Library and system dashboard, `GET` paginated report and CSV export routes under `/api/libraries/{libraryId}/reports/{type}` and `/api/admin/reports/{type}`; library and system audit-log search under `/api/libraries/{libraryId}/audit-logs` and `/api/admin/audit-logs` |

## Backend limitations intentionally not papered over

- There is no staff list/detail API, so the Staff Access page supports account creation and role replacement for a known user ID only.
- There is no general authenticated-user profile/settings API. Candidate profile editing is supported by `/api/candidates/me`; staff profile settings are not shown.
- Receptionists cannot list floors/rooms or manage rooms through the existing API. The seat view therefore supports the seat filters/operations exposed to their role but does not fabricate room/floor data for them.
- There is no API for candidate-side seat history; the portal displays the active assignment only.
- Candidate registration includes the required initial password because that is part of the backend request contract. The backend does not currently expose a candidate password-change endpoint.
- Subscription lifecycle search across all candidates is not exposed as a direct API; users can inspect subscription records through candidate-specific history and the supported reports.
- `RESERVED` is not a backend seat status. The interface uses the actual `AVAILABLE`, `OCCUPIED`, `MAINTENANCE`, and `INACTIVE` values.

## Dependencies

React, React DOM, React Router, Axios, Bootstrap 5, Vite, and the Vite React plugin. No chart, icon, animation, or API-documentation library is used.
