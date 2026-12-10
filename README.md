# e-Academics

**Full-stack campus workspace, anti-proxy OTP attendance engine, and academic governance platform for engineering colleges.**

e-Academics unifies student & faculty onboarding, live OTP attendance tracking, class timetables, datewise attendance analytics, verified social campus profiles, and an isolated administrator console (`/e-apple`) in one cohesive web and mobile-first experience.

<p align="center">
  <img src="assets/screenshots/student-home-desktop.png" alt="e-Academics Student Home Dashboard (Desktop)" width="100%" />
</p>

---

## Highlights

- **Dual Campus & Admin Governance:** Normal users sign in on the main portal (`/`, `/#login`, `/#register`) via Email/Password or Google OAuth2 (`profile=google`), while campus operators authenticate separately on the dedicated `/e-apple` console backed by isolated `Admin` accounts and audit logs.
- **Role-Based Onboarding & Verification:** New users choose between **Student** (College, Branch, Roll Number, Registration Number, Batch Session, Semester) and **Faculty** (Employee Code, Department, Designation). Faculty requests require Admin approval before faculty tools unlock.
- **Post-Verification Academic Lock:** Once a student or faculty profile is marked `VERIFIED`, core academic identity fields (**College**, **Branch/Department**, **Roll Number**, **Registration Number**, **Batch Session**, and **Semester**) are locked on both the frontend (`ProfileTab`, `StudentEnrollmentCard`) and backend (`AccountAccessService`, `StudentService`), while social profile fields (`displayName`, `username`, `phoneNumber`, `headline`, `bio`, `location`, `coverImageUrl`) remain editable.
- **Live OTP & Headcount Attendance:** Faculty launch **Regular** or **Extra Class** OTP sessions (with optional timetable slot creation and GPS location capture), automatically focus the live session card, reconcile physical headcount, verify pending check-ins, and close sessions with optional automatic absentee marking.
- **Datewise Reports & Student History:** Faculty can inspect any datewise session report across semesters with complete **Present** vs **Not Present** student rosters and export CSVs; students get a filterable (`All` / `Present` / `Absent`) datewise history grouped by day.
- **Resilient Session Restoration:** 15-day campus JWT sessions (`localStorage`) auto-recover across backend cold starts with automatic retry loops and an animated **Syncing Campus** state.

---

## Visual Tour — Desktop & Mobile

### 1. Authentication, Onboarding & Session Sync

| Desktop Login | Desktop 3-Step Registration |
| :---: | :---: |
| <img src="assets/screenshots/login-desktop.png" alt="Login Desktop" width="480" /> | <img src="assets/screenshots/signup-desktop.png" alt="Sign Up Desktop" width="480" /> |

| Mobile Login | Mobile Workspace Sync Loader |
| :---: | :---: |
| <img src="assets/screenshots/login-mobile.png" alt="Login Mobile" width="240" /> | <img src="assets/screenshots/loader-mobile.png" alt="Loading Workspace Mobile" width="240" /> |

- **Google OAuth2 Account Linking:** Signing in with a verified Google account automatically links to an existing Email/Password account with the same email rather than creating duplicate profiles.
- **3-Step Email Flow:** Validates email, personal credentials (`@username`, mobile `+E.164`, password), and campus track before provisioning the workspace.

---

### 2. Student Dashboard, Quick Hub & Datewise Attendance

<p align="center">
  <img src="assets/screenshots/student-home-desktop.png" alt="Student Dashboard Desktop" width="100%" />
</p>

| Mobile Hero & Live OTP Check-In | Mobile Live Record & Explore Hub | Mobile Datewise Attendance History |
| :---: | :---: | :---: |
| <img src="assets/screenshots/student-home-mobile.png" alt="Student Home Mobile" width="235" /> | <img src="assets/screenshots/student-explore-mobile.png" alt="Student Explore Hub Mobile" width="235" /> | <img src="assets/screenshots/student-classes-mobile.png" alt="Student Datewise History Mobile" width="235" /> |

- **Instant OTP Check-In:** Ongoing sessions appear directly on the home feed for immediate 6-digit OTP submission.
- **Live Record & Shortcuts:** Displays live overall attendance percentage with quick access to **Subjects**, **Reports**, **Timetable**, **Profile**, and upcoming **Explore Hub** modules (*Messages*, *Community*, *Syllabus*, *Connect*).
- **Grouped Attendance History:** Filter attendance records across `All`, `Present`, and `Absent` grouped date-by-date with `Regular` vs `Extra Class` badges.

---

### 3. Faculty Live Attendance Control & Class Rosters

| Desktop Live OTP Session & Verification | Mobile Student Verification & Datewise Roster |
| :---: | :---: |
| <img src="assets/screenshots/faculty-live-desktop.png" alt="Faculty Live Session Desktop" width="520" /> | <img src="assets/screenshots/faculty-reports-mobile.png" alt="Faculty Session Reports Mobile" width="235" /> |

- **Live OTP Deck:** Displays active 6-digit OTPs, one-click OTP rotation (`Fresh OTP`), physical classroom headcount tracking with live variance calculation, pending student check-in approval (`Verify` / `Present`), and session close/cancel controls.
- **Department Student Verification:** Verify pending students in your department (or inspect audit logs), permanently locking their academic enrollment identity.
- **Datewise Session Roster Drill-Down:** Tap any closed or live session to view complete **Present** vs **Not Present** student lists filtered by semester and export reports as CSV.

---

### 4. Dedicated Campus Profile (`ProfileTab`)

<p align="center">
  <img src="assets/screenshots/profile-desktop.png" alt="Campus Profile Desktop" width="100%" />
</p>

- Social-inspired full profile page displaying attendance metrics, batch session pill, verified account badge, **Bio & Focus**, **Account Details**, and **Campus Track**.
- Once verified by faculty/admin, **College** and **Branch** fields are locked (`disabled` on UI and enforced via `LOCKED_ACADEMIC_FIELD` on `PUT /api/account/profile`).

---

### 5. Isolated Campus Admin Console (`/e-apple`)

<p align="center">
  <img src="assets/screenshots/admin-desktop.png" alt="e-Campus Admin Governance Portal Desktop" width="100%" />
</p>

- Minimal, high-density operator dashboard accessible at `/e-apple` with an isolated JWT lifecycle (`8h` default TTL).
- Overview counters for registered accounts, departments, academic years/semesters, faculty access requests, pending student verifications, live sessions, and immutable admin audit logs.

---

## Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Frontend** | React `19`, Vite `8`, CSS custom properties & keyframe motion, inline SVG icon system, `oxlint` |
| **Backend** | Java `21`, Spring Boot `4.2.0`, Spring Security (Stateless JWT Resource Server + OAuth2 Client), Spring Data JPA, Spring Validation |
| **Database** | PostgreSQL (multi-schema design including `users` and `academics`) |
| **Build & CI/CD** | Maven Wrapper (`mvnw` / `mvnw.cmd`), `catalyst-pipelines.yml` (automated test + package + deploy) |

---

## Project Structure

```text
e-Academics/
├── assets/
│   └── screenshots/              # Desktop & mobile UI captures used in documentation
├── client/                       # React + Vite frontend
│   ├── .env.example
│   ├── package.json
│   └── src/
│       ├── components/           # Shared SVG Icon primitive
│       ├── features/
│       │   ├── admin/            # Isolated /e-apple console (Overview, Users, Academics, People, Sessions)
│       │   ├── auth/             # Login, 3-step Register, OAuth2 callback & WorkspaceLoader
│       │   └── home/             # Student & Faculty home feed, Classes, Routine, Connect, ProfileTab
│       ├── layouts/              # Branded dot-grid auth shell
│       └── services/             # HTTP client pointing at VITE_API_ORIGIN
├── server/                       # Spring Boot backend
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/eacademics/server/
│       │   ├── config/           # SecurityConfig, GoogleLoginConfig, admin/SuperAdminBootstrapRunner
│       │   ├── controllers/      # REST APIs + admin/ controllers
│       │   ├── dto/              # Request & response records
│       │   ├── entity/           # JPA entities (Account, Profile, Student, Faculty, AttendanceSession, etc.)
│       │   ├── enums/            # Verification status & attendance enums
│       │   ├── exception/        # Structured exception handlers
│       │   ├── repository/       # Spring Data JPA repositories
│       │   ├── security/         # JWT encoder/decoder & auth principal helpers
│       │   └── services/         # Business logic & verification locks
│       ├── main/resources/
│       │   ├── application.properties
│       │   └── application-google.properties
│       └── test/java/com/eacademics/server/
└── catalyst-pipelines.yml        # CI/CD test, package & deployment definition
```

---

## Getting Started Locally

### Prerequisites
- **Java 21** (or use Maven with JDK 21)
- **Node.js 20+** and **npm**
- **PostgreSQL** database with the required schemas provisioned

### 1. Backend (`server/`)

Configure environment variables (e.g., inside `server/.env`, which is gitignored):

| Variable | Purpose |
| :--- | :--- |
| `DB_URL` | PostgreSQL JDBC connection string |
| `DB_USERNAME` | PostgreSQL username |
| `DB_PASSWORD` | PostgreSQL password |
| `JWT_SECRET_BASE64` | Base64-encoded HMAC secret for signing JWTs |
| `ATTENDANCE_OTP_SECRET` | Secret used for HMAC-based session OTP generation |
| `PORT` | Server port (defaults cleanly to `8080` or `X_ZOHO_CATALYST_LISTEN_PORT`) |
| `CAMPUS_TOKEN_TTL` | Optional campus user JWT lifetime (default `15d`) |
| `ADMIN_TOKEN_TTL` | Optional admin operator JWT lifetime (default `8h`) |
| `GOOGLE_CLIENT_ID` | Google OAuth2 client ID (when running with the `google` Spring profile) |
| `GOOGLE_CLIENT_SECRET` | Google OAuth2 client secret |
| `AUTH_BACKEND_ORIGIN` | Public backend origin for OAuth2 redirect URI resolution behind proxies |
| `AUTH_COOKIE_SAME_SITE` | Session cookie `SameSite` policy during OAuth handshake (default `lax`) |
| `AUTH_COOKIE_SECURE` | `true` over HTTPS in production, `false` locally |

Run the backend locally (from `f:\e-Academics`):

```powershell
.\server\mvnw.cmd -f server/pom.xml spring-boot:run
```

### 2. Frontend (`client/`)

Copy `client/.env.example` to `client/.env` and point `VITE_API_ORIGIN` to your Spring Boot server (default `http://localhost:5000` when running on port 5000):

```env
VITE_API_ORIGIN=http://localhost:5000
```

Install dependencies and start Vite:

```powershell
npm --prefix client install
npm --prefix client run dev
```

---

## Verification & Checks

Run frontend linting and production bundle checks:

```powershell
npm --prefix client run lint
npm --prefix client run build
```

Run backend unit & integration test suites:

```powershell
.\server\mvnw.cmd -B -f server/pom.xml test
```
