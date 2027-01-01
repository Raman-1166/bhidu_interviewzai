# Bhidu Backend (Spring Boot 3 + Java 21)

REST API and static file host (locally serves `../frontend`) for **Bhidu AI Interviewer**.

## Environment variables

| Variable | Required | Default | Description |
| --- | --- | --- | --- |
| `OPENROUTER_API_KEY` | Yes (for interviews) | empty | OpenRouter API key (sent via `Authorization: Bearer` header; keep out of frontend and Git) |
| `OPENROUTER_MODEL` | No | `nvidia/nemotron-3.5-lightning:free` | OpenRouter model ID |
| `OPENROUTER_BASE_URL` | No | `https://openrouter.ai/api/v1` | OpenRouter API base URL |
| `OPENROUTER_TIMEOUT_SECONDS` | No | `45` | HTTP connect/read timeout |
| `OPENROUTER_MAX_RETRIES` | No | `2` | Retries on HTTP `429`, `5xx`, timeouts, and invalid JSON |
| `OPENROUTER_SITE_URL` | No | empty | Optional `HTTP-Referer` header for OpenRouter |
| `OPENROUTER_APP_TITLE` | No | `Bhidu AI Interviewer` | Optional `X-Title` header for OpenRouter |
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

- `controller/StatusController` — `GET /api/status` health/key-check endpoint (never calls OpenRouter).
- `controller/InterviewController` — `/api/interviews` start, answer, finish, and report routes.
- `service/OpenRouterClient` — `RestClient` wrapper with Bearer auth, JSON-mode fallback, timeouts, `429`/`5xx` backoff, and invalid-JSON retries.
- `service/PromptBuilder` — resume section parsing, Bhidu persona prompts, structured JSON schemas, and untrusted-data delimiters.
- `service/InterviewService` — turn orchestration outside DB transactions, hidden evaluation persistence, 5–15 limits, and per-IP sliding-window limiter.
- `service/ReportService` — idempotent report generation, score clamping, fallback alignment, and JSON persistence.
- `model/` & `repository/` — JPA entities and Spring Data repositories for `interview`, `turn`, and `report`.
- `exception/` — typed `AiException` / `InterviewException` mapped to clean JSON `{ code, message, timestamp }` responses by `GlobalExceptionHandler`.

## Commands

```powershell
# Run tests (uses H2 in MySQL mode + stub OpenRouter server)
mvn test

# Build executable JAR
mvn package -DskipTests

# Run locally
mvn spring-boot:run
```
