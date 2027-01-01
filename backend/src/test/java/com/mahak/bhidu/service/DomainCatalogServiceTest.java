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
        assertEquals(84, bank.totalQuestions());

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
