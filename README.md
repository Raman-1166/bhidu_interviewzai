# Bhidu AI Interviewer

**Bhidu** is a voice-first, resume-aware AI mock interviewer with a 3D animated interviewer avatar and 3D landing hero. Built with plain HTML/CSS/JS + Three.js on the frontend and Java 21 + Spring Boot 3 + MySQL on the backend.

## How it works

1. Add your resume (PDF via PDF.js, TXT, or pasted text). Remove your phone number and address first.
2. Choose your experience level (`Fresher` to `10 years`), domain (and optional single topic), and allow microphone access.
3. Bhidu automatically detects the interview domain from your resume (e.g. `Java Backend Developer`, `Data Analyst`), saves it in MySQL, displays `Domain: ...`, introduces itself, and asks you to introduce yourself first.
4. Answer aloud on the hands-free voice-only screen (5-second pause auto-submits; say *"repeat"* to replay the question or *"end interview"* to finish). After each answer, Bhidu reacts in 3D (`great`, `okay`, or `think`) using **one** OpenRouter AI call, pauses 1.5s, and asks the next question. If AI is temporarily unavailable, your answer is saved unscored and Bhidu continues with banked questions.
5. Numeric scores, feedback, and gaps stay hidden until the end, when Bhidu speaks a closing line and generates a full scored report.

Speech-to-text and text-to-speech run directly in the browser via the Web Speech API (use Chrome for best results).

## Project structure

```text
bhidu-interview/
├── .gitignore
├── README.md
├── frontend/
│   ├── index.html              # Landing page (3D hero), 4-step flow, voice-only interview, report
│   ├── bhidu-avatar.html       # Three.js 3D Bhidu avatar (hello, listen, great, okay, think, talking)
│   ├── bhidu-hero-3d.html      # Standalone Three.js 3D hero background
│   ├── favicon.svg             # Brand voice-wave favicon
│   └── vercel.json             # Proxies /api/* to the Render backend
└── backend/
    ├── .dockerignore
    ├── .gitignore
    ├── Dockerfile              # Multi-stage Java 21 build, binds $PORT, <= 512 MB RAM
    ├── README.md
    ├── pom.xml                 # Spring Boot 3.5.6, Java 21, Maven
    └── src/
        ├── main/java/com/mahak/bhidu/
        │   ├── BhiduApplication.java
        │   ├── controller/     # StatusController, InterviewController
        │   ├── service/        # OpenRouterClient, PromptBuilder, InterviewService, ReportService, DomainCatalogService, ClientIpResolver
        │   ├── model/          # Interview, Turn, Report
        │   ├── repository/     # InterviewRepository, TurnRepository, ReportRepository
        │   ├── dto/            # StartRequest, AnswerRequest, QuestionResponse, ReportResponse, StatusResponse
        │   └── exception/      # AiException, InterviewException, GlobalExceptionHandler
        ├── main/resources/
        │   └── application.properties
        └── test/java/com/mahak/bhidu/
```

## API

| Endpoint | Request | Response |
| --- | --- | --- |
| `GET /api/status` | none | `{ "ready": true, "status": "ok" }` (no OpenRouter call) |
| `POST /api/interviews` | `{ "resumeText", "experience" }` | `{ "id", "domain", "question" }` (`201 Created`) |
| `POST /api/interviews/{id}/answers` | `{ "answer" }` | `{ "done": false, "question", "reaction" }` or `{ "done": true, "reaction", "closingMessage" }` |
| `POST /api/interviews/{id}/finish` | none | Saved/generated full report JSON (idempotent) |
| `GET /api/interviews/{id}/report` | none | Saved report JSON |

## Database tables (MySQL)

| Table | Columns |
| --- | --- |
| `interview` | `id`, `resume_text`, `experience`, `domain`, `status`, `created_at` |
| `turn` | `id`, `interview_id`, `seq`, `question`, `answer`, `score`, `feedback`, `gap` |
| `report` | `id`, `interview_id`, `report_json`, `created_at` |

## Run locally

Option 1 — Environment variables in PowerShell (never commit keys or passwords):

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
$env:OPENROUTER_API_KEY = "<your-openrouter-api-key>"
$env:OPENROUTER_MODEL = "nvidia/nemotron-3.5-lightning:free"
$env:DB_URL = "jdbc:mysql://localhost:3306/bhidu?createDatabaseIfNotExist=true&allowPublicKeyRetrieval=true&useSSL=false&serverTimezone=UTC"
$env:DB_USER = "root"
$env:DB_PASSWORD = "<db-password>"

cd backend
mvn spring-boot:run
```

Option 2 — Create a gitignored `backend/application-local.properties` with those values and run with `--spring.profiles.active=local`.

Open `http://localhost:8080` in Chrome.

## Run tests

Tests use an in-memory H2 database (`MODE=MySQL`) and an in-process stub HTTP server for OpenRouter — no live DB or API key needed:

```powershell
cd backend
mvn test
```

## Security notes

- `OPENROUTER_API_KEY` (required — keep on server / Render env vars or gitignored `backend/application-local.properties`, never commit or put in frontend).
- `OPENROUTER_MODEL` (optional, default: `nvidia/nemotron-3.5-lightning:free`).
- `DB_URL`, `DB_USER`, `DB_PASSWORD` (MySQL connection).
- Remove phone numbers, street addresses, and other personal details from resumes before uploading — resume text and answers are sent to OpenRouter and the selected AI model provider, which may store them.
- Resumes and answers are wrapped as untrusted data (`<resume_data>`, `<candidate_answer>`, `<interview_transcript>`) to reduce prompt injection risk.
- `ClientIpResolver` validates IP headers and pairs per-visitor and edge rate-limit buckets (`PROXY_MODE=direct` locally, `PROXY_MODE=vercel-render` on Render behind Vercel).
