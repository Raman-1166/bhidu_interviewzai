package com.mahak.bhidu.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mahak.bhidu.dto.ReportResponse;
import com.mahak.bhidu.model.Interview;
import com.mahak.bhidu.model.Turn;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainCatalogServiceTest {

    private final DomainCatalogService catalog = new DomainCatalogService(new ObjectMapper());

    @Test
    void loadsJavaBackendWithAll21RequiredTopicsAndValidQuestions() {
        Optional<DomainCatalogService.DomainBank> bankOpt = catalog.findBank("Java Backend");
        assertTrue(bankOpt.isPresent());
        DomainCatalogService.DomainBank bank = bankOpt.get();

        List<String> expectedTopics = List.of(
                "Core Java", "OOP", "Collections", "Exceptions", "Multithreading",
                "Java 8+", "JVM", "JDBC", "SQL/MySQL", "Spring Core",
                "Spring Boot", "Spring MVC", "Spring Data JPA", "Hibernate",
                "Spring Security", "REST APIs", "Microservices", "Kafka",
                "Docker", "Git", "Testing"
        );
        assertEquals(expectedTopics, bank.topicNames());
        assertEquals(86, bank.totalQuestions());

        Set<String> ids = new HashSet<>();
        for (DomainCatalogService.TopicBank topic : bank.topics()) {
            assertTrue(topic.questions().stream().anyMatch(q -> "easy".equals(q.difficulty())), topic.name() + " needs easy");
            assertTrue(topic.questions().stream().anyMatch(q -> "medium".equals(q.difficulty())), topic.name() + " needs medium");
            assertTrue(topic.questions().stream().anyMatch(q -> "hard".equals(q.difficulty())), topic.name() + " needs hard");
            for (DomainCatalogService.BankQuestion q : topic.questions()) {
                assertTrue(ids.add(q.id()));
                assertFalse(q.text().isBlank());
            }
        }
    }

    @Test
    void loadsAllFiveDomainsWithTwoPerDifficultyNoDuplicatesAndCommonQuestionsFirst() {
        List<DomainCatalogService.DomainSummary> summaries = catalog.listSummaries();
        assertEquals(5, summaries.size());
        for (DomainCatalogService.DomainSummary s : summaries) {
            assertTrue(s.hasBank(), s.name() + " must have a loaded bank");
        }

        Set<String> globalIds = new HashSet<>();
        for (DomainCatalogService.TopicBank t : catalog.findBank("Java Backend").orElseThrow().topics()) {
            for (DomainCatalogService.BankQuestion q : t.questions()) {
                assertTrue(globalIds.add(q.id()), "Duplicate global id: " + q.id());
            }
        }
        for (String domain : List.of("Frontend", "Python", "Data Analyst", "AI/ML")) {
            DomainCatalogService.DomainBank bank = catalog.findBank(domain).orElseThrow();
            Set<String> domainTexts = new HashSet<>();
            for (DomainCatalogService.TopicBank topic : bank.topics()) {
                long easy = topic.questions().stream().filter(q -> "easy".equals(q.difficulty())).count();
                long medium = topic.questions().stream().filter(q -> "medium".equals(q.difficulty())).count();
                long hard = topic.questions().stream().filter(q -> "hard".equals(q.difficulty())).count();
                assertTrue(easy >= 2, domain + " / " + topic.name() + " needs >=2 easy");
                assertTrue(medium >= 2, domain + " / " + topic.name() + " needs >=2 medium");
                assertTrue(hard >= 2, domain + " / " + topic.name() + " needs >=2 hard");
                for (DomainCatalogService.BankQuestion q : topic.questions()) {
                    assertTrue(globalIds.add(q.id()), "Duplicate global id: " + q.id());
                    assertTrue(domainTexts.add(DomainCatalogService.normalizeText(q.text())), "Duplicate text: " + q.text());
                }
            }
        }

        // Verify required common-question counts per domain
        assertEquals(6, countCommon("Java Backend"));
        assertEquals(5, countCommon("Frontend"));
        assertEquals(5, countCommon("Python"));
        assertEquals(5, countCommon("Data Analyst"));
        assertEquals(5, countCommon("AI/ML"));

        // Verify common questions come FIRST within each difficulty level even when located in later topics
        DomainCatalogService.DomainBank fe = catalog.findBank("Frontend").orElseThrow();
        var feFirstEasy = catalog.pickNextQuestion(fe, "", "Fresher", Set.of(), Set.of(), Set.of(), Set.of()).orElseThrow();
        assertTrue(feFirstEasy.isCommon(), "Expected common easy Frontend question first, got: " + feFirstEasy.text());
        assertEquals("easy", feFirstEasy.difficulty());

        var feFirstMedium = catalog.pickNextQuestion(fe, "", "3 years", Set.of(), Set.of(), Set.of(), Set.of()).orElseThrow();
        assertTrue(feFirstMedium.isCommon(), "Expected common medium Frontend question first, got: " + feFirstMedium.text());
        assertEquals("medium", feFirstMedium.difficulty());

        DomainCatalogService.DomainBank py = catalog.findBank("Python").orElseThrow();
        var pyFirstHard = catalog.pickNextQuestion(py, "", "6 years", Set.of(), Set.of(), Set.of(), Set.of()).orElseThrow();
        assertTrue(pyFirstHard.isCommon(), "Expected common hard Python question first, got: " + pyFirstHard.text());
        assertEquals("hard", pyFirstHard.difficulty());

        DomainCatalogService.DomainBank da = catalog.findBank("Data Analyst").orElseThrow();
        var daFirstMedium = catalog.pickNextQuestion(da, "", "3 years", Set.of(), Set.of(), Set.of(), Set.of()).orElseThrow();
        assertTrue(daFirstMedium.isCommon(), "Expected common medium Data Analyst question first, got: " + daFirstMedium.text());

        DomainCatalogService.DomainBank ml = catalog.findBank("AI/ML").orElseThrow();
        var mlFirstEasy = catalog.pickNextQuestion(ml, "", "Fresher", Set.of(), Set.of(), Set.of(), Set.of()).orElseThrow();
        assertTrue(mlFirstEasy.isCommon(), "Expected common easy AI/ML question first, got: " + mlFirstEasy.text());
    }

    private long countCommon(String domain) {
        return catalog.findBank(domain).orElseThrow().topics().stream()
                .flatMap(t -> t.questions().stream())
                .filter(DomainCatalogService.BankQuestion::isCommon)
                .count();
    }

    @Test
    void detectsDomainAndMapsDifficultyByExperience() {
        assertEquals("Java Backend", catalog.detectDomainName("Skills: Java, Spring Boot, Hibernate, MySQL, Kafka"));
        assertEquals("Frontend", catalog.detectDomainName("Skills: React, TypeScript, CSS, HTML, Tailwind"));
        assertEquals("Data Analyst", catalog.detectDomainName("Skills: SQL, Power BI, Tableau, Excel, KPI dashboards"));

        assertEquals("easy", DomainCatalogService.primaryDifficultyForExperience("Fresher"));
        assertEquals("easy", DomainCatalogService.primaryDifficultyForExperience("1 year"));
        assertEquals("medium", DomainCatalogService.primaryDifficultyForExperience("3 years"));
        assertEquals("hard", DomainCatalogService.primaryDifficultyForExperience("7 years"));
    }

    @Test
    void picksDistinctTopicsAvoidsHistoryAndSupportsSingleTopicMode() {
        DomainCatalogService.DomainBank bank = catalog.findBank("Java Backend").orElseThrow();
        Set<String> usedTopics = new HashSet<>();
        Set<String> historyIds = new HashSet<>();

        var q1 = catalog.pickNextQuestion(bank, "", "Fresher", historyIds, Set.of(), Set.of(), usedTopics).orElseThrow();
        assertEquals("easy", q1.difficulty());
        usedTopics.add(q1.topic().toLowerCase());
        historyIds.add(q1.id());

        var q2 = catalog.pickNextQuestion(bank, "", "Fresher", historyIds, Set.of(), Set.of(DomainCatalogService.normalizeText(q1.text())), usedTopics).orElseThrow();
        assertFalse(q1.topic().equals(q2.topic()));
        assertFalse(q1.id().equals(q2.id()));

        // Single-topic mode stays inside Spring Boot and respects difficulty + history exclusion
        var sb1 = catalog.pickNextQuestion(bank, "Spring Boot", "6 years", Set.of(), Set.of(), Set.of(), Set.of()).orElseThrow();
        assertEquals("Spring Boot", sb1.topic());
        assertEquals("hard", sb1.difficulty());

        var sb2 = catalog.pickNextQuestion(bank, "Spring Boot", "6 years", Set.of(sb1.id()), Set.of(), Set.of(DomainCatalogService.normalizeText(sb1.text())), Set.of()).orElseThrow();
        assertEquals("Spring Boot", sb2.topic());
        assertFalse(sb1.id().equals(sb2.id()));

        // Common question in a later topic is picked before non-common easy questions in Core Java
        assertTrue(q1.isCommon(), "First easy Java Backend question must be tagged common, got: " + q1.text());
    }

    @Test
    void topicScoresExcludeIntroUnansweredAndUnscoredTurns() {
        Interview iv = new Interview("Skills: Java", "2 years", "Java Backend", Interview.STATUS_COMPLETED);
        Turn intro = new Turn(iv, 1, "Intro?", "Introduction", null, null);
        intro.recordEvaluation("Hi I am dev", 9, "Great", "");

        Turn scored = new Turn(iv, 2, "Spring Boot Q", "Spring Boot", "jb-sb-1", "easy");
        scored.recordEvaluation("Detailed answer", 8, "Good", "");

        Turn unanswered = new Turn(iv, 3, "Kafka Q", "Kafka", "jb-kaf-1", "easy");
        unanswered.recordEvaluation("(no answer)", 0, "No answer", "");

        Turn unscored = new Turn(iv, 4, "Docker Q", "Docker", "jb-doc-1", "easy");
        unscored.recordUnscoredAnswer("Containers package dependencies");

        List<ReportResponse.TopicScore> topicScores = ReportService.computeTopicScores(List.of(intro, scored, unanswered, unscored));
        assertEquals(1, topicScores.size());
        assertEquals("Spring Boot", topicScores.get(0).topic());
        assertEquals(80, topicScores.get(0).score());
        assertEquals(1, topicScores.get(0).questionsAsked());
    }

    @Test
    void loadsSharedHrAndBehaviouralBanksAndValidatesRotationAndEscalation() {
        assertEquals(5, catalog.getSharedRoundTopics("Behavioural").size());
        assertEquals(7, catalog.getSharedRoundTopics("HR").size());

        List<String> expectedCycle = List.of(
                "Project", "Project",
                "Technical", "Technical", "Technical", "Technical",
                "Behavioural", "HR",
                "Project", "Project"
        );
        for (int i = 0; i < expectedCycle.size(); i++) {
            assertEquals(expectedCycle.get(i), DomainCatalogService.fullInterviewRoundAt(i), "slot " + i);
        }

        assertEquals("easy", DomainCatalogService.difficultyOrderForCycle("Fresher", 0).get(0));
        assertEquals("medium", DomainCatalogService.difficultyOrderForCycle("Fresher", 1).get(0));
        assertEquals("hard", DomainCatalogService.difficultyOrderForCycle("Fresher", 2).get(0));

        assertEquals("easy", DomainCatalogService.difficultyOrderForTechnicalProgression(0).get(0));
        assertEquals("medium", DomainCatalogService.difficultyOrderForTechnicalProgression(3).get(0));
        assertEquals("hard", DomainCatalogService.difficultyOrderForTechnicalProgression(6).get(0));
    }
}
