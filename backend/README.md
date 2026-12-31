# Bhidu Backend (Spring Boot 3 + Java 21)

REST API and static file host (locally serves `../frontend`) for **Bhidu AI Interviewer**.

## Environment variables

| Variable | Required | Default | Description |
| --- | --- | --- | --- |
| `GEMINI_API_KEY` | Yes (for interviews) | empty | Google AI Studio key (supports `AQ.` and `AIza` keys; sent via `x-goog-api-key` header) |
| `GEMINI_MODEL` | No | `gemini-3.5-flash-lite` | Gemini model name |
| `GEMINI_BASE_URL` | No | `https://generativelanguage.googleapis.com/v1beta` | Gemini API base URL |
| `GEMINI_TIMEOUT_SECONDS` | No | `30` | HTTP connect/read timeout |
| `GEMINI_MAX_RETRIES` | No | `2` | Retries on HTTP `429`, `5xx`, timeouts, and invalid JSON |
| `DB_URL` | Yes | empty | JDBC URL, e.g. `jdbc:mysql://HOST:PORT/defaultdb?sslMode=REQUIRED` |
| `DB_USER` | Yes | empty | MySQL username |
| `DB_PASSWORD` | Yes | empty | MySQL password |
| `PORT` | No | `8080` | Server port |
| `MIN_QUESTIONS` | No | `5` | Server-enforced minimum turns |
| `MAX_QUESTIONS` | No | `15` | Server-enforced maximum turns |
| `INTERVIEWS_PER_HOUR` | No | `10` | Per-visitor interview start limit |
| `INTERVIEWS_PER_EDGE_PER_HOUR` | No | `60` | Ceiling per unspoofable edge IP when `PROXY_MODE=vercel-render` and `PROXY_SHARED_SECRET` is unset |
| `PROXY_MODE` | No | `direct` | `direct` (local), `render` (Render/Cloudflare direct), or `vercel-render` (Vercel rewrite → Render) |
| `PROXY_SHARED_SECRET` | No | empty | Optional shared secret (`X-Bhidu-Proxy-Secret`) to cryptographically trust `X-Vercel-Forwarded-For` |

## Package overview

- `controller/StatusController` — `GET /api/status` health/key-check endpoint (never calls Gemini).
- `controller/InterviewController` — `/api/interviews` start, answer, finish, and report routes.
- `service/GeminiClient` — `RestClient` wrapper with header auth, `thought: true` filtering, timeouts, `429`/`5xx` backoff, and invalid-JSON retries.
- `service/PromptBuilder` — resume section parsing, Bhidu persona prompts, structured JSON schemas, and untrusted-data delimiters.
- `service/InterviewService` — turn orchestration outside DB transactions, hidden evaluation persistence, 5–15 limits, and per-IP sliding-window limiter.
- `service/ReportService` — idempotent report generation, score clamping, fallback alignment, and JSON persistence.
- `model/` & `repository/` — JPA entities and Spring Data repositories for `interview`, `turn`, and `report`.
- `exception/` — typed `GeminiException` / `InterviewException` mapped to clean JSON `{ code, message, timestamp }` responses by `GlobalExceptionHandler`.

## Commands

```powershell
# Run tests (uses H2 in MySQL mode + stub Gemini server)
mvn test

# Build executable JAR
mvn package -DskipTests

# Run locally
mvn spring-boot:run
```
