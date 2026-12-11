# Cross-Domain Google OAuth Fix & Deployment Notes

**Issue:** Google OAuth login worked on desktop Microsoft Edge but failed on Brave and mobile browsers after moving the backend to a separate domain (`api.surakshaai.org`) from the frontend (`e-academics.onslate.in`).  
**Resolution Commits:** `693186e` (Java 21 buildpack config) and `13d66e5` (cookie-free one-time code handoff).

---

## 1. Environment Context

- **Frontend Origin:** `https://e-academics.onslate.in`
- **Backend Origin:** `https://api.surakshaai.org`
- **Auth Modes:**
  - Email/password login + authenticated `/api/**` calls use stateless JWTs sent via `Authorization: Bearer <token>` (stored in `localStorage`).
  - Google Sign-In uses Spring Security OAuth2/OIDC (`google` Spring profile) followed by a frontend token exchange at `POST /api/auth/token`.

---

## 2. Observed Symptoms

1. **Email/password login and authenticated API calls worked** on Edge, Brave, and mobile devices.
2. **Google Sign-In worked on desktop Edge**, but **failed on Brave and mobile browsers** during sign-in completion.
3. Prior to the auth fix, deploying the backend also surfaced two configuration issues:
   - Heroku Buildpack required `java.runtime.version=21` in `server/system.properties` (root of the `/server` build context) rather than inside `server/src/main/resources/application.properties`.
   - Changing the backend URL required checking CORS gateway behavior (`AUTH_GATEWAY_CORS`) and frontend build env naming (`VITE_API_ORIGIN`).

---

## 3. Root Cause Analysis (What Was Wrong)

### A. Cross-Site Third-Party Cookie Blocking in Google OAuth Handoff

Previously, `GoogleLoginHandoff` completed Google OAuth like this:

1. Browser navigated top-level to `https://api.surakshaai.org/oauth2/authorization/google` -> Google -> `https://api.surakshaai.org/login/oauth2/code/google`.
2. `GoogleLoginHandoff` invalidated the OAuth session, minted a JWT, created a **new `HttpSession`** (`JSESSIONID` cookie on `api.surakshaai.org`), stored the JWT inside that session, and redirected the browser to `https://e-academics.onslate.in/#google-complete`.
3. The React app (`exchangeGoogleSession()` in `client/src/features/auth/services/googleAuth.js`) then executed two `fetch(..., { credentials: 'include' })` requests from `e-academics.onslate.in` to `api.surakshaai.org`:
   - `GET /api/auth/csrf` to fetch a Spring Security CSRF token tied to the `HttpSession`.
   - `POST /api/auth/token` sending both the `JSESSIONID` cookie and the `X-CSRF-TOKEN` header.

**Why this broke on Brave and mobile even with `AUTH_COOKIE_SAME_SITE=none` and `AUTH_COOKIE_SECURE=true`:**

- `onslate.in` and `surakshaai.org` are **two different registrable root domains** (cross-site).
- Sending `JSESSIONID` via `fetch(..., { credentials: 'include' })` from `e-academics.onslate.in` to `api.surakshaai.org` makes `JSESSIONID` a **third-party cookie**.
- **Brave Shields** (`Block cross-site cookies` enabled by default) and **mobile browsers (iOS Safari ITP / mobile Brave)** block third-party cookies on cross-site `fetch` requests regardless of `SameSite=None; Secure`.
- Desktop **Edge** (default Tracking Prevention) allowed `SameSite=None` cookies for `api.surakshaai.org` because it is not on a tracker list, making the flow appear to work on Edge while failing with `401` / missing session on Brave and mobile browsers.

### B. Related Deployment & Configuration Pitfalls

| Area | Issue | Clarification / Fix |
| :--- | :--- | :--- |
| **Java 21 Buildpack** | `java.runtime.version=21` was placed in `server/src/main/resources/application.properties`. | Heroku Buildpack reads `system.properties` at the build context root (`server/system.properties`). Moved in commit `693186e`. |
| **Frontend API Env** | Env var referenced as `vite_cross_origin`. | Frontend only reads `import.meta.env.VITE_API_ORIGIN` at Vite build time (`client/src/features/auth/services/googleAuth.js`). |
| **CORS Origin vs Backend URL** | Confusion over whether changing the backend URL changes CORS allowed origins. | `AUTH_FRONTEND_ORIGIN` validates the **frontend** origin (`https://e-academics.onslate.in`), not the backend URL. |
| **Gateway CORS Flag** | `SecurityConfig.isGatewayManagedCors` suppresses Spring's `Access-Control-Allow-*` headers when `AUTH_GATEWAY_CORS=true` (or when `X_ZOHO_CATALYST_LISTEN_PORT` is set). | When moving off a CORS-injecting gateway (such as Catalyst ZGS), `AUTH_GATEWAY_CORS` must be `false` or unset so Spring emits CORS headers directly. |
| **OAuth Callback & Env** | Moving backend origin changes Google's callback target. | `AUTH_BACKEND_ORIGIN` (`https://api.surakshaai.org`) and Google Cloud Console Authorized Redirect URI (`https://api.surakshaai.org/login/oauth2/code/google`) must match the new backend origin. |

---

## 4. What Was Changed (Cookie-Free One-Time Code Handoff)

The Google OAuth handoff was redesigned in commit `13d66e5` so the frontend-to-backend token exchange requires **zero cookies** and **zero cross-site credentials**.

### Flow After the Fix

```text
1. Browser (top-level) -> https://api.surakshaai.org/oauth2/authorization/google
2. Google OAuth        -> https://api.surakshaai.org/login/oauth2/code/google
   (First-party navigation on api.surakshaai.org; OAuth state validated normally)
3. GoogleLoginHandoff:
   - Invalidates temporary OAuth HttpSession (does NOT create a new HttpSession)
   - Issues JWT and binds it to a 256-bit SecureRandom one-time code (60s TTL)
   - Redirects to https://e-academics.onslate.in/#google-complete=<code>
4. Frontend (useGoogleSession + googleAuth.js):
   - Extracts code from URL hash and immediately clears hash via history.replaceState
   - Calls POST https://api.surakshaai.org/api/auth/token with JSON {"code": "..."}
     (no credentials: 'include', no JSESSIONID cookie, no /api/auth/csrf call)
5. AuthController + GoogleLoginHandoff:
   - Atomically removes and consumes the code, returning { accessToken, tokenType: "Bearer" }
   - Subsequent attempts or invalid/expired codes return 401 Unauthorized
```

### Modified Files (`13d66e5`)

| File | Change |
| :--- | :--- |
| `server/src/main/java/com/eacademics/server/security/GoogleLoginHandoff.java` | Replaced `HttpSession` storage with an in-memory `ConcurrentHashMap<String, Pending>` keyed by a 32-byte (`256`-bit) `SecureRandom` Base64URL code with 60s TTL, expired-entry pruning, a `10,000` entry safety cap, atomic one-time `consume(String code)`, and redirect to `frontendOrigin + "/#google-complete=" + code`. |
| `server/src/main/java/com/eacademics/server/controllers/AuthController.java` | Removed `GET /api/auth/csrf`; updated `POST /api/auth/token` to accept optional JSON body `TokenExchangeRequest(String code)` and return `401` (`Cache-Control: no-store`) when invalid/expired/reused or `200 OK` (`Cache-Control: no-store`) with `TokenResponse`. |
| `server/src/main/java/com/eacademics/server/config/GoogleLoginConfig.java` | Removed `/api/auth/csrf` from `securityMatcher`, exempted `/api/auth/token` from cookie-backed CSRF checks (`csrf.ignoringRequestMatchers("/api/auth/token")`), allowed `GET, POST, OPTIONS` and `Content-Type` header on `/api/auth/**`, and removed `cors.setAllowCredentials(true)`. |
| `client/src/features/auth/services/googleAuth.js` | Added `parseGoogleCallback(hash)` supporting `#google-complete=<code>`, `#google-complete`, and `#google-failed`; updated `exchangeGoogleSession(code)` to send a credential-free `POST /api/auth/token` JSON request without fetching `/api/auth/csrf`. |
| `client/src/features/auth/hooks/useGoogleSession.js` | Updated `resumeSession()` to parse `window.location.hash` via `parseGoogleCallback` and pass `callback.code` to `exchangeGoogleSession`. |
| `client/src/features/auth/AuthRoutes.jsx` | Replaced exact hash match with `Boolean(parseGoogleCallback(window.location.hash))` so saved-token restoration does not race `#google-complete=<code>`. |
| `server/src/test/java/com/eacademics/server/GoogleOAuthFlowTests.java` | Updated CORS preflight test and OAuth handoff test to verify no `HttpSession` is left on handoff, JSON code exchange works without cookies, and code reuse or unknown codes return `401`. |

---

## 5. Security & Operational Considerations

- **Fragment isolation:** Placing the one-time code in the `#` fragment (`#google-complete=<code>`) ensures the code is never sent in HTTP requests to the static frontend host or in HTTP `Referer` headers, and `useGoogleSession.js` clears it from the browser bar immediately via `window.history.replaceState`.
- **Single-use & short TTL:** Codes are 256-bit random tokens, expire after 60 seconds, and are atomically removed (`ConcurrentHashMap.remove`) and cleared (`AtomicReference.getAndSet(null)`) on first consumption.
- **Stateless CSRF safety:** `/api/auth/token` does not read cookies or sessions and requires the unguessable 256-bit one-time `code` in the JSON body, eliminating CSRF exposure while removing cross-site cookie dependency.
- **Single-JVM assumption:** Pending handoff codes live in JVM memory (`ConcurrentHashMap`), matching the previous in-memory `HttpSession` behavior. Scaling the backend to multiple instances behind a load balancer without sticky sessions would require moving pending handoff codes and OAuth2 authorization requests to a shared store (such as Redis or PostgreSQL).

---

## 6. Verification Performed

Verified after the final edits on `13d66e5`:

- **Frontend lint:** `npm --prefix client run lint` — `0` errors (`7` pre-existing warnings).
- **Frontend build:** `npm --prefix client run build` (`vite build`) — `55` modules transformed, built cleanly in `829ms`.
- **Backend test suite:** `.\mvnw.cmd -B test` (from `server/`) — `Tests run: 29, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`).

---

## 7. Production Deployment Checklist

1. Deploy **both** backend (`api.surakshaai.org`) and frontend (`e-academics.onslate.in`) from `main` so both use `#google-complete=<code>` and JSON `POST /api/auth/token`.
2. Ensure frontend build environment sets `VITE_API_ORIGIN=https://api.surakshaai.org`.
3. Ensure backend environment sets:
   - `AUTH_FRONTEND_ORIGIN=https://e-academics.onslate.in`
   - `AUTH_BACKEND_ORIGIN=https://api.surakshaai.org`
   - `SPRING_PROFILES_ACTIVE=google`
   - `AUTH_GATEWAY_CORS=false` (or unset if no reverse proxy adds CORS headers)
   - `AUTH_COOKIE_SECURE=true` (for the top-level OAuth2 redirect session over HTTPS)
4. Ensure Google Cloud Console Authorized Redirect URI includes `https://api.surakshaai.org/login/oauth2/code/google`.
5. Rotate any secrets (`DB_PASSWORD`, `JWT_SECRET_BASE64`, `GOOGLE_CLIENT_SECRET`, `SUPER_ADMIN_PASSWORD_HASH`) that were previously pasted in plain text during troubleshooting.
