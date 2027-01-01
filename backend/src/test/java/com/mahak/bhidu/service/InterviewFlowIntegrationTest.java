package com.mahak.bhidu.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahak.bhidu.dto.AnswerRequest;
import com.mahak.bhidu.dto.StartRequest;
import com.mahak.bhidu.exception.InterviewException;
import com.mahak.bhidu.model.Interview;
import com.mahak.bhidu.model.Turn;
import com.mahak.bhidu.repository.InterviewRepository;
import com.mahak.bhidu.repository.ReportRepository;
import com.mahak.bhidu.repository.TurnRepository;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class InterviewFlowIntegrationTest {

    private static final String SAMPLE_RESUME = """
            Candidate Name
            Skills: Java 21, Spring Boot, REST APIs, MySQL, Git, HTML, CSS, JavaScript
            Projects:
            Task Tracker — Built a Spring Boot and MySQL REST API with JPA pagination and validation.
            Certifications:
            AWS Cloud Practitioner
            Experience:
            Backend Intern at Demo Tech — Built API endpoints and fixed SQL query bottlenecks.
            """;

    private static HttpServer stubGemini;
    private static final AtomicBoolean STUB_DONE_FLAG = new AtomicBoolean(true);
    private static final AtomicBoolean STUB_FOLLOW_UP = new AtomicBoolean(false);
    private static final AtomicInteger STUB_STATUS = new AtomicInteger(200);
    private static final AtomicInteger GEMINI_CALLS = new AtomicInteger(0);
    private static volatile String STUB_NEXT_QUESTION = "";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @DynamicPropertySource
    static void registerStubGemini(DynamicPropertyRegistry registry) throws IOException {
        stubGemini = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        stubGemini.createContext("/", exchange -> {
            int callNo = GEMINI_CALLS.incrementAndGet();
            int forcedStatus = STUB_STATUS.get();
            if (forcedStatus != 200) {
                String errJson = "{\"error\":{\"message\":\"Simulated upstream error\"}}";
                byte[] errBytes = errJson.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(forcedStatus, errBytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(errBytes);
                }
                return;
            }
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String responseJson;
            if (body.contains("interview_transcript")) {
                String reportJson = """
                        {
                          "overall": 78,
                          "technical": 75,
                          "communication": 82,
                          "relevance": 80,
                          "summary": "Solid foundation with clear structure.",
                          "strengths": ["Clear communication", "Good project ownership"],
                          "gaps": ["Add measurable outcomes"],
                          "improvements": ["Use STAR structure for stories"],
                          "nextSteps": ["Revise SQL indexing", "Practice two project stories aloud"],
                          "questions": [
                            {"score": 7, "feedback": "Good intro", "better": "Keep it focused on your top project."},
                            {"score": 8, "feedback": "Solid API answer", "better": "Mention validation and error handling."}
                          ]
                        }
                        """;
                responseJson = wrapCandidate(reportJson);
            } else if (body.contains("reaction")) {
                boolean done = STUB_DONE_FLAG.get();
                boolean needFu = STUB_FOLLOW_UP.get();
                String fu = needFu ? "Can you explain your own contribution in more detail?" : "";
                String nextQ = STUB_NEXT_QUESTION.isEmpty()
                        ? "Walk me through design choice %d in your project from your resume?".formatted(callNo)
                        : STUB_NEXT_QUESTION;
                String inner = """
                        {"score":7,"reaction":"okay","feedback":"Good clarity","gap":"Add a concrete metric","nextQuestion":"%s","needsFollowUp":%s,"followUpQuestion":"%s","closingMessage":"%s","done":%s}
                        """.formatted(nextQ, needFu, fu, done ? "Thanks for joining today! Your report is on the way." : "", done).trim();
                responseJson = wrapCandidate(inner);
            } else {
                String startInner = """
                        {"domain":"Java Backend","question":"Hi, I am Bhidu. Please introduce yourself."}
                        """.trim();
                responseJson = wrapCandidate(startInner);
            }
            byte[] bytes = responseJson.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        stubGemini.start();
        registry.add("openrouter.base-url", () -> "http://127.0.0.1:" + stubGemini.getAddress().getPort() + "/api/v1");
    }

    private static String wrapCandidate(String text) {
        try {
            return MAPPER.writeValueAsString(
                    java.util.Map.of("choices", List.of(
                            java.util.Map.of("message", java.util.Map.of("role", "assistant", "content", text)))));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @AfterAll
    static void stopStub() {
        if (stubGemini != null) {
            stubGemini.stop(0);
        }
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private InterviewRepository interviewRepository;

    @Autowired
    private TurnRepository turnRepository;

    @Autowired
    private ReportRepository reportRepository;

    @Autowired
    private InterviewService interviewService;

    @Autowired
    private ReportService reportService;

    @BeforeEach
    void resetState() {
        GEMINI_CALLS.set(0);
        STUB_DONE_FLAG.set(true);
        STUB_FOLLOW_UP.set(false);
        STUB_STATUS.set(200);
        STUB_NEXT_QUESTION = "";
        interviewService.clearRateLimits();
        reportRepository.deleteAll();
        turnRepository.deleteAll();
        interviewRepository.deleteAll();
    }

    @Test
    void enforcesMinimumFiveQuestionsAndHidesEvaluationDuringInterview() throws Exception {
        STUB_DONE_FLAG.set(true);

        ResponseEntity<String> startRes = postJson(
                "/api/interviews",
                new StartRequest(SAMPLE_RESUME, "2 years"),
                "203.0.113.10");
        assertEquals(HttpStatus.CREATED, startRes.getStatusCode());

        JsonNode startJson = MAPPER.readTree(startRes.getBody());
        long id = startJson.path("id").asLong();
        assertTrue(id > 0);
        assertEquals("Java Backend", startJson.path("domain").asText());
        assertEquals("Hi, I am Bhidu. Please introduce yourself.", startJson.path("question").asText());
        assertFalse(startJson.has("done"));
        assertFalse(startJson.has("score"));
        assertEquals("Java Backend", interviewRepository.findById(id).orElseThrow().getDomain());

        // Turns 1..4: Gemini tries done=true, but Java must force done=false until turn 5.
        for (int i = 1; i <= 4; i++) {
            ResponseEntity<String> ansRes = postJson(
                    "/api/interviews/" + id + "/answers",
                    new AnswerRequest("My answer number " + i),
                    "203.0.113.10");
            assertEquals(HttpStatus.OK, ansRes.getStatusCode());
            JsonNode ansJson = MAPPER.readTree(ansRes.getBody());
            assertFalse(ansJson.path("done").asBoolean(), "Turn " + i + " must not end early");
            assertFalse(ansJson.path("question").asText().isBlank());
            assertEquals("okay", ansJson.path("reaction").asText());
            assertEquals("partial", ansJson.path("verdict").asText());
            assertEquals("Good clarity", ansJson.path("feedback").asText());
            assertFalse(ansJson.has("closingMessage"));
            assertFalse(ansJson.has("review"));
            assertFalse(ansJson.has("score"));
            assertFalse(ansJson.has("gap"));
        }

        // Turn 5: now done=true from Gemini is honored.
        ResponseEntity<String> fifthRes = postJson(
                "/api/interviews/" + id + "/answers",
                new AnswerRequest("My behavioural answer"),
                "203.0.113.10");
        assertEquals(HttpStatus.OK, fifthRes.getStatusCode());
        JsonNode fifthJson = MAPPER.readTree(fifthRes.getBody());
        assertTrue(fifthJson.path("done").asBoolean());
        assertEquals("okay", fifthJson.path("reaction").asText());
        assertEquals("partial", fifthJson.path("verdict").asText());
        assertEquals("Good clarity", fifthJson.path("feedback").asText());
        assertEquals("Thanks for joining today! Your report is on the way.", fifthJson.path("closingMessage").asText());
        assertFalse(fifthJson.has("review"));
        assertFalse(fifthJson.has("score"));
        assertFalse(fifthJson.has("gap"));
        assertFalse(fifthJson.has("question"));

        Interview saved = interviewRepository.findById(id).orElseThrow();
        assertEquals(Interview.STATUS_READY_FOR_REPORT, saved.getStatus());

        List<Turn> turns = turnRepository.findByInterviewIdOrderBySeqAsc(id);
        assertEquals(5, turns.size());
        for (Turn turn : turns) {
            assertEquals(7, turn.getScore());
            assertEquals("Good clarity", turn.getFeedback());
            assertEquals("Add a concrete metric", turn.getGap());
            assertNotNull(turn.getAnswer());
        }

        // Answering again after end fails cleanly with 409 domain exception.
        InterviewException ended = assertThrows(
                InterviewException.class,
                () -> interviewService.submitAnswer(id, new AnswerRequest("One more")));
        assertEquals(409, ended.getStatus());
    }

    @Test
    void enforcesMaximumFifteenQuestionsEvenWhenModelNeverStops() throws Exception {
        STUB_DONE_FLAG.set(false);

        ResponseEntity<String> startRes = postJson(
                "/api/interviews",
                new StartRequest(SAMPLE_RESUME, "Fresher"),
                "203.0.113.11");
        assertEquals(HttpStatus.CREATED, startRes.getStatusCode());
        long id = MAPPER.readTree(startRes.getBody()).path("id").asLong();

        for (int i = 1; i <= 14; i++) {
            ResponseEntity<String> res = postJson(
                    "/api/interviews/" + id + "/answers",
                    new AnswerRequest("Answer " + i),
                    "203.0.113.11");
            assertEquals(HttpStatus.OK, res.getStatusCode());
            assertFalse(MAPPER.readTree(res.getBody()).path("done").asBoolean());
        }

        ResponseEntity<String> fifteenth = postJson(
                "/api/interviews/" + id + "/answers",
                new AnswerRequest("Answer 15"),
                "203.0.113.11");
        assertEquals(HttpStatus.OK, fifteenth.getStatusCode());
        JsonNode fifteenthJson = MAPPER.readTree(fifteenth.getBody());
        assertTrue(fifteenthJson.path("done").asBoolean());
        assertTrue(fifteenthJson.path("closingMessage").asText().contains("Thank you"));

        assertEquals(15, turnRepository.countByInterviewId(id));
        assertEquals(Interview.STATUS_READY_FOR_REPORT, interviewRepository.findById(id).orElseThrow().getStatus());
        assertNull(fifteenthJson.get("question"));
    }

    @Test
    void rejectsInvalidStartPayloadAndMissingInterviewAndRateLimitsPerIp() {
        ResponseEntity<String> bad = postJson(
                "/api/interviews",
                new StartRequest("too short", "Fresher"),
                "203.0.113.12");
        assertEquals(HttpStatus.BAD_REQUEST, bad.getStatusCode());

        InterviewException missing = assertThrows(
                InterviewException.class,
                () -> interviewService.submitAnswer(999999L, new AnswerRequest("hello")));
        assertEquals(404, missing.getStatus());

        for (int i = 0; i < 10; i++) {
            interviewService.startInterview(new StartRequest(SAMPLE_RESUME, "1"), "203.0.113.99");
        }
        InterviewException limited = assertThrows(
                InterviewException.class,
                () -> interviewService.startInterview(new StartRequest(SAMPLE_RESUME, "1"), "203.0.113.99"));
        assertEquals(429, limited.getStatus());
    }

    @Test
    void generatesPersistsAndReusesReportIdempotently() throws Exception {
        STUB_DONE_FLAG.set(true);
        long id = MAPPER.readTree(
                postJson("/api/interviews", new StartRequest(SAMPLE_RESUME, "2 years"), "203.0.113.20").getBody())
                .path("id").asLong();

        // Cannot generate report before any answer is submitted.
        InterviewException noAnswers = assertThrows(InterviewException.class, () -> reportService.finishAndGenerateReport(id));
        assertEquals(409, noAnswers.getStatus());
        assertEquals("NO_ANSWERS", noAnswers.getCode());

        // Cannot fetch report before it exists.
        InterviewException notGenerated = assertThrows(InterviewException.class, () -> reportService.getSavedReport(id));
        assertEquals(404, notGenerated.getStatus());

        for (int i = 1; i <= 5; i++) {
            postJson("/api/interviews/" + id + "/answers", new AnswerRequest("Answer " + i), "203.0.113.20");
        }
        int callsBeforeFinish = GEMINI_CALLS.get();

        ResponseEntity<String> finishRes = restTemplate.postForEntity("/api/interviews/" + id + "/finish", null, String.class);
        assertEquals(HttpStatus.OK, finishRes.getStatusCode());
        JsonNode reportJson = MAPPER.readTree(finishRes.getBody());
        assertEquals(78, reportJson.path("overall").asInt());
        assertEquals(75, reportJson.path("technical").asInt());
        assertEquals(82, reportJson.path("communication").asInt());
        assertEquals(80, reportJson.path("relevance").asInt());
        assertEquals(2, reportJson.path("strengths").size());
        assertEquals(1, reportJson.path("gaps").size());
        assertEquals(1, reportJson.path("improvements").size());
        assertEquals(2, reportJson.path("nextSteps").size());
        assertEquals(5, reportJson.path("questions").size());
        assertEquals("Hi, I am Bhidu. Please introduce yourself.", reportJson.path("questions").get(0).path("question").asText());
        assertEquals("Answer 1", reportJson.path("questions").get(0).path("answer").asText());
        assertEquals(7, reportJson.path("questions").get(4).path("score").asInt());
        assertEquals("Good clarity", reportJson.path("questions").get(4).path("feedback").asText());

        assertEquals(Interview.STATUS_COMPLETED, interviewRepository.findById(id).orElseThrow().getStatus());
        assertTrue(reportRepository.findByInterviewId(id).isPresent());
        assertEquals(callsBeforeFinish + 1, GEMINI_CALLS.get());

        // Calling /finish again returns the saved report without another Gemini call.
        ResponseEntity<String> repeatFinish = restTemplate.postForEntity("/api/interviews/" + id + "/finish", null, String.class);
        assertEquals(HttpStatus.OK, repeatFinish.getStatusCode());
        assertEquals(callsBeforeFinish + 1, GEMINI_CALLS.get());

        // GET /report returns the exact saved report.
        ResponseEntity<String> getRes = restTemplate.getForEntity("/api/interviews/" + id + "/report", String.class);
        assertEquals(HttpStatus.OK, getRes.getStatusCode());
        assertEquals(78, MAPPER.readTree(getRes.getBody()).path("overall").asInt());
    }

    @Test
    void returnsStructuredHttpErrorsFromGlobalExceptionHandler() throws Exception {
        // 400 validation error
        ResponseEntity<String> badReq = postJson("/api/interviews", new StartRequest("short", "Fresher"), "203.0.113.30");
        assertEquals(HttpStatus.BAD_REQUEST, badReq.getStatusCode());
        assertEquals("VALIDATION_ERROR", MAPPER.readTree(badReq.getBody()).path("code").asText());

        // 404 missing interview
        ResponseEntity<String> missing = postJson("/api/interviews/987654/answers", new AnswerRequest("hi"), "203.0.113.30");
        assertEquals(HttpStatus.NOT_FOUND, missing.getStatusCode());
        assertEquals("INTERVIEW_NOT_FOUND", MAPPER.readTree(missing.getBody()).path("code").asText());

        // 502 invalid API key from Gemini
        STUB_STATUS.set(403);
        ResponseEntity<String> badKey = postJson("/api/interviews", new StartRequest(SAMPLE_RESUME, "Fresher"), "203.0.113.31");
        assertEquals(HttpStatus.BAD_GATEWAY, badKey.getStatusCode());
        assertEquals("INVALID_API_KEY", MAPPER.readTree(badKey.getBody()).path("code").asText());

        // 429 rate limited from Gemini
        STUB_STATUS.set(429);
        ResponseEntity<String> rateLimited = postJson("/api/interviews", new StartRequest(SAMPLE_RESUME, "Fresher"), "203.0.113.32");
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, rateLimited.getStatusCode());
        assertEquals("RATE_LIMITED", MAPPER.readTree(rateLimited.getBody()).path("code").asText());
    }

    @Test
    void fakeXForwardedForCannotBypassRateLimitInDirectMode() throws Exception {
        // Test profile uses bhidu.proxy.mode=direct, so rotating X-Forwarded-For must still share the same socket IP bucket.
        for (int i = 0; i < 10; i++) {
            ResponseEntity<String> res = postJson(
                    "/api/interviews",
                    new StartRequest(SAMPLE_RESUME, "Fresher"),
                    "10.20.30." + i);
            assertEquals(HttpStatus.CREATED, res.getStatusCode());
        }
        ResponseEntity<String> blocked = postJson(
                "/api/interviews",
                new StartRequest(SAMPLE_RESUME, "Fresher"),
                "10.20.30.250");
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, blocked.getStatusCode());
        assertEquals("INTERVIEW_RATE_LIMITED", MAPPER.readTree(blocked.getBody()).path("code").asText());
    }

    @Test
    void mapsScoresToExactAvatarReactions() {
        assertEquals("great", InterviewService.reactionForScore(10));
        assertEquals("great", InterviewService.reactionForScore(8));
        assertEquals("okay", InterviewService.reactionForScore(7));
        assertEquals("okay", InterviewService.reactionForScore(5));
        assertEquals("think", InterviewService.reactionForScore(4));
        assertEquals("think", InterviewService.reactionForScore(0));

        assertEquals("good", InterviewService.verdictForAnswer("Detailed answer", 9, true));
        assertEquals("good", InterviewService.verdictForAnswer("Detailed answer", 8, true));
        assertEquals("partial", InterviewService.verdictForAnswer("Incomplete answer", 6, true));
        assertEquals("weak", InterviewService.verdictForAnswer("Wrong answer", 3, true));
        assertEquals("weak", InterviewService.verdictForAnswer("I don't know", 6, true));
        assertEquals("weak", InterviewService.verdictForAnswer("no idea", 7, true));
        assertEquals("weak", InterviewService.verdictForAnswer("(no answer)", 5, true));
        assertEquals("partial", InterviewService.verdictForAnswer("Some answer", null, false));

        Interview iv = new Interview("Skills: Java", "Fresher", "Java Backend", Interview.STATUS_IN_PROGRESS);
        Turn t1 = new Turn(iv, 1, "What is polymorphism in Java?");
        assertTrue(InterviewService.isDuplicateQuestion("what is polymorphism in java", List.of(t1)));
        assertFalse(InterviewService.isDuplicateQuestion("What is a HashMap in Java?", List.of(t1)));
    }

    @Test
    void respectsExplicitDomainWhenSelected() throws Exception {
        ResponseEntity<String> startRes = postJson(
                "/api/interviews",
                new StartRequest(SAMPLE_RESUME, "2 years", "Frontend Developer"),
                "203.0.113.45");
        assertEquals(HttpStatus.CREATED, startRes.getStatusCode());
        JsonNode startJson = MAPPER.readTree(startRes.getBody());
        long id = startJson.path("id").asLong();
        // Now that frontend.json exists, "Frontend Developer" canonicalizes cleanly to the "Frontend" bank.
        assertEquals("Frontend", startJson.path("domain").asText());
        assertEquals("Frontend", interviewRepository.findById(id).orElseThrow().getDomain());

        // Start one interview in each of the 5 banked domains with full mode (0 AI calls on Q1) and check Technical common-first Q1.
        int callsBefore = GEMINI_CALLS.get();
        List<String> allDomains = List.of("Java Backend", "Frontend", "Python", "Data Analyst", "AI/ML");
        for (int i = 0; i < allDomains.size(); i++) {
            String domain = allDomains.get(i);
            ResponseEntity<String> res = postJson(
                    "/api/interviews",
                    new StartRequest(SAMPLE_RESUME, "Fresher", domain, "", "all-dom-" + i, "full"),
                    "203.0.113." + (80 + i));
            assertEquals(HttpStatus.CREATED, res.getStatusCode(), domain);
            JsonNode j = MAPPER.readTree(res.getBody());
            assertEquals(domain, j.path("domain").asText());
            assertEquals("Introduction", j.path("round").asText());
            assertFalse(j.path("question").asText().isBlank());
        }
        assertEquals(callsBefore, GEMINI_CALLS.get());
    }

    @Test
    void javaBackendTracksTopicsAvoidsRepeatsFallsBackOnProjectFailureAndReportsUncovered() throws Exception {
        // Session 1 with clientId=user-abc-1
        STUB_DONE_FLAG.set(false);
        ResponseEntity<String> s1 = postJson(
                "/api/interviews",
                new StartRequest(SAMPLE_RESUME, "2 years", "Java Backend", "", "user-abc-1"),
                "203.0.113.50");
        assertEquals(HttpStatus.CREATED, s1.getStatusCode());
        long id1 = MAPPER.readTree(s1.getBody()).path("id").asLong();

        // Turn 1 -> next is Q2 (BANK slot: medium question from first topic)
        JsonNode a1 = MAPPER.readTree(postJson("/api/interviews/" + id1 + "/answers", new AnswerRequest("Intro answer"), "203.0.113.50").getBody());
        String q2Topic = a1.path("currentTopic").asText();
        String q2Text = a1.path("question").asText();
        assertFalse(q2Topic.isBlank());

        // Turn 2 -> next is Q3 (PROJECT slot): simulate OpenRouter failure -> answer saved unscored & falls back to JSON bank!
        STUB_STATUS.set(503);
        ResponseEntity<String> a2Res = postJson("/api/interviews/" + id1 + "/answers", new AnswerRequest("My Core Java answer"), "203.0.113.50");
        STUB_STATUS.set(200);
        assertEquals(HttpStatus.OK, a2Res.getStatusCode());
        JsonNode a2 = MAPPER.readTree(a2Res.getBody());
        assertFalse(a2.path("done").asBoolean());
        assertFalse(a2.path("question").asText().isBlank());
        assertFalse(a2.path("notice").asText().isBlank());
        assertFalse(q2Topic.equals(a2.path("currentTopic").asText()));

        // Turn 2 was saved unscored (never lost, never 0)
        Turn turn2 = turnRepository.findByInterviewIdOrderBySeqAsc(id1).get(1);
        assertEquals("My Core Java answer", turn2.getAnswer());
        assertNull(turn2.getScore());

        // Finish report now and verify uncoveredTopics + unscored turn exclusion
        ResponseEntity<String> fin = restTemplate.postForEntity("/api/interviews/" + id1 + "/finish", null, String.class);
        assertEquals(HttpStatus.OK, fin.getStatusCode());
        JsonNode rep = MAPPER.readTree(fin.getBody());
        assertTrue(rep.path("topicScores").isArray());
        assertTrue(rep.path("weakTopics").isArray());
        assertTrue(rep.path("uncoveredTopics").size() >= 19);
        // Unscored turn2 topic must NOT appear in weakTopics as 0
        for (JsonNode weak : rep.path("weakTopics")) {
            assertFalse(q2Topic.equals(weak.asText()));
        }

        // Verify OpenRouter low-request optimization: Q1 for full/technical/hr/behavioural on a banked domain needs 0 AI calls!
        int callsBefore = GEMINI_CALLS.get();
        ResponseEntity<String> s3 = postJson(
                "/api/interviews",
                new StartRequest(SAMPLE_RESUME, "Fresher", "Java Backend", "", "user-low-1", "full"),
                "203.0.113.52");
        assertEquals(HttpStatus.CREATED, s3.getStatusCode());
        assertEquals(callsBefore, GEMINI_CALLS.get());
        ResponseEntity<String> s2 = postJson(
                "/api/interviews",
                new StartRequest(SAMPLE_RESUME, "2 years", "Java Backend", "", "user-abc-1"),
                "203.0.113.51");
        long id2 = MAPPER.readTree(s2.getBody()).path("id").asLong();
        JsonNode s2a1 = MAPPER.readTree(postJson("/api/interviews/" + id2 + "/answers", new AnswerRequest("Intro again"), "203.0.113.51").getBody());
        assertFalse(q2Text.equals(s2a1.path("question").asText()));
    }

    @Test
    void singleTopicPracticeStaysOnSelectedTopicAndDomainsEndpointListsCatalog() throws Exception {
        ResponseEntity<String> domainsRes = restTemplate.getForEntity("/api/domains", String.class);
        assertEquals(HttpStatus.OK, domainsRes.getStatusCode());
        JsonNode domains = MAPPER.readTree(domainsRes.getBody());
        assertEquals(5, domains.size());
        for (int i = 0; i < 5; i++) {
            assertTrue(domains.get(i).path("hasBank").asBoolean(), domains.get(i).path("name").asText() + " should have bank");
            assertTrue(domains.get(i).path("topics").size() >= 11);
        }
        assertEquals("Java Backend", domains.get(0).path("name").asText());
        assertEquals(21, domains.get(0).path("topics").size());

        STUB_DONE_FLAG.set(false);
        ResponseEntity<String> startRes = postJson(
                "/api/interviews",
                new StartRequest(SAMPLE_RESUME, "Fresher", "Java Backend", "Spring Boot", "user-sb-1"),
                "203.0.113.60");
        assertEquals(HttpStatus.CREATED, startRes.getStatusCode());
        JsonNode startJson = MAPPER.readTree(startRes.getBody());
        long id = startJson.path("id").asLong();
        assertEquals("Spring Boot", startJson.path("focusTopic").asText());

        for (int i = 1; i <= 4; i++) {
            JsonNode ans = MAPPER.readTree(postJson("/api/interviews/" + id + "/answers", new AnswerRequest("Answer " + i), "203.0.113.60").getBody());
            assertEquals("Spring Boot", ans.path("currentTopic").asText());
        }
    }

    @Test
    void fullInterviewRotatesRoundsLimitsFollowUpToOneAndScoresByRound() throws Exception {
        STUB_DONE_FLAG.set(true); // Must NOT stop early in continuous round mode!
        STUB_FOLLOW_UP.set(false);

        ResponseEntity<String> startRes = postJson(
                "/api/interviews",
                new StartRequest(SAMPLE_RESUME, "Fresher", "Java Backend", "", "user-full-1", "full"),
                "203.0.113.70");
        assertEquals(HttpStatus.CREATED, startRes.getStatusCode());
        JsonNode start = MAPPER.readTree(startRes.getBody());
        long id = start.path("id").asLong();
        assertEquals("Introduction", start.path("round").asText());

        List<String> expectedRounds = List.of(
                "Project", "Project",
                "Technical", "Technical", "Technical", "Technical",
                "Behavioural", "HR",
                "Project", "Project"
        );
        for (int i = 0; i < expectedRounds.size(); i++) {
            // Trigger vague-answer follow-up on the first Project answer only — verify at most ONE follow-up!
            if (i == 1) {
                STUB_FOLLOW_UP.set(true);
                JsonNode fu = MAPPER.readTree(postJson("/api/interviews/" + id + "/answers", new AnswerRequest("It was good"), "203.0.113.70").getBody());
                assertFalse(fu.path("done").asBoolean());
                assertTrue(fu.path("followUp").asBoolean());
                assertEquals("Project", fu.path("round").asText());

                // Second consecutive needsFollowUp=true MUST be ignored!
                JsonNode afterFu = MAPPER.readTree(postJson("/api/interviews/" + id + "/answers", new AnswerRequest("Still short"), "203.0.113.70").getBody());
                assertFalse(afterFu.path("done").asBoolean());
                assertFalse(afterFu.path("followUp").asBoolean());
                assertEquals(expectedRounds.get(i), afterFu.path("round").asText());
                STUB_FOLLOW_UP.set(false);
                continue;
            }
            JsonNode next = MAPPER.readTree(postJson("/api/interviews/" + id + "/answers", new AnswerRequest("Detailed answer " + i), "203.0.113.70").getBody());
            assertFalse(next.path("done").asBoolean());
            assertEquals(expectedRounds.get(i), next.path("round").asText(), "step " + i);
        }

        ResponseEntity<String> fin = restTemplate.postForEntity("/api/interviews/" + id + "/finish", null, String.class);
        assertEquals(HttpStatus.OK, fin.getStatusCode());
        JsonNode rep = MAPPER.readTree(fin.getBody());
        assertTrue(rep.path("roundScores").size() >= 4);
    }

    @Test
    void projectSlotRejectsGenericTechnicalQuestionAndLabelsFallbackAsTechnicalWithDifficulty() throws Exception {
        STUB_DONE_FLAG.set(false);
        STUB_FOLLOW_UP.set(false);
        STUB_NEXT_QUESTION = "Can you explain the difference between ArrayList and LinkedList in Java?";

        ResponseEntity<String> startRes = postJson(
                "/api/interviews",
                new StartRequest(SAMPLE_RESUME, "Fresher", "Java Backend", "", "user-proj-guard-1", "full"),
                "203.0.113.95");
        assertEquals(HttpStatus.CREATED, startRes.getStatusCode());
        long id = MAPPER.readTree(startRes.getBody()).path("id").asLong();

        // Answer Q1 (Introduction) -> Q2 is a Project slot, but model returns ArrayList vs LinkedList.
        // Server must reject it as a Project question, swap in a bank question, label round=Technical, and return difficulty.
        JsonNode q2 = MAPPER.readTree(postJson("/api/interviews/" + id + "/answers", new AnswerRequest("I am a Java backend fresher."), "203.0.113.95").getBody());
        assertEquals("Technical", q2.path("round").asText());
        assertEquals("easy", q2.path("difficulty").asText());
        assertFalse(q2.path("currentTopic").asText().equalsIgnoreCase("Projects"));

        // Answer Q2 -> finish and confirm it is scored under Technical, NOT Project!
        postJson("/api/interviews/" + id + "/answers", new AnswerRequest("Strings are immutable for security and hashing."), "203.0.113.95");
        JsonNode rep = MAPPER.readTree(restTemplate.postForEntity("/api/interviews/" + id + "/finish", null, String.class).getBody());
        boolean hasTechnical = false;
        boolean hasProject = false;
        for (JsonNode rs : rep.path("roundScores")) {
            if ("Technical".equalsIgnoreCase(rs.path("round").asText())) hasTechnical = true;
            if ("Project".equalsIgnoreCase(rs.path("round").asText())) hasProject = true;
        }
        assertTrue(hasTechnical, "Fallback question must be scored under Technical");
        assertFalse(hasProject, "Rejected generic technical question must NOT be scored under Project");
    }

    private ResponseEntity<String> postJson(String path, Object payload, String clientIp) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Forwarded-For", clientIp);
        return restTemplate.postForEntity(path, new HttpEntity<>(payload, headers), String.class);
    }
}
