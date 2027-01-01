package com.mahak.bhidu.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class DomainCatalogService {

    private static final Logger log = LoggerFactory.getLogger(DomainCatalogService.class);
    private static final Set<String> VALID_DIFFICULTIES = Set.of("easy", "medium", "hard");
    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\d+");

    private static final List<PlaceholderDomain> PLACEHOLDER_DOMAINS = List.of(
            new PlaceholderDomain("java-backend", "Java Backend", List.of("java", "spring", "spring boot", "hibernate", "jpa", "jdbc", "mysql", "kafka", "microservices", "maven", "junit")),
            new PlaceholderDomain("frontend", "Frontend", List.of("react", "javascript", "typescript", "html", "css", "next.js", "vue", "angular", "tailwind", "redux", "frontend")),
            new PlaceholderDomain("python", "Python", List.of("python", "django", "flask", "fastapi", "pytest", "pydantic", "sqlalchemy", "celery")),
            new PlaceholderDomain("data-analyst", "Data Analyst", List.of("sql", "excel", "power bi", "tableau", "pandas", "data analyst", "dashboard", "kpi", "analytics", "statistics")),
            new PlaceholderDomain("ai-ml", "AI/ML", List.of("machine learning", "deep learning", "tensorflow", "pytorch", "scikit-learn", "nlp", "llm", "transformer", "neural network", "rag"))
    );

    private final Map<String, DomainBank> banksById = new LinkedHashMap<>();
    private final Map<String, DomainBank> banksByNameLower = new LinkedHashMap<>();
    private final Map<String, List<TopicBank>> sharedRoundsByNameLower = new LinkedHashMap<>();

    public DomainCatalogService(ObjectMapper objectMapper) {
        loadBanks(objectMapper);
        loadSharedRounds(objectMapper);
    }

    private void loadSharedRounds(ObjectMapper objectMapper) {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        try {
            Resource[] resources = resolver.getResources("classpath*:rounds/*.json");
            for (Resource resource : resources) {
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);
                    String roundName = requiredText(root, "round", resource.getFilename());
                    JsonNode topicsNode = root.path("topics");
                    if (!topicsNode.isArray() || topicsNode.isEmpty()) {
                        throw new IllegalStateException("Shared round " + resource.getFilename() + " must have at least one topic.");
                    }
                    List<TopicBank> topics = new ArrayList<>();
                    Set<String> seenIds = new java.util.HashSet<>();
                    for (JsonNode tNode : topicsNode) {
                        String tName = requiredText(tNode, "name", resource.getFilename());
                        JsonNode qNodes = tNode.path("questions");
                        List<BankQuestion> questions = new ArrayList<>();
                        for (JsonNode qNode : qNodes) {
                            String qId = requiredText(qNode, "id", resource.getFilename());
                            if (!seenIds.add(qId)) {
                                throw new IllegalStateException("Duplicate question id '" + qId + "' in " + resource.getFilename());
                            }
                            String diff = requiredText(qNode, "difficulty", resource.getFilename()).toLowerCase(Locale.ROOT);
                            if (!VALID_DIFFICULTIES.contains(diff)) {
                                throw new IllegalStateException("Invalid difficulty '" + diff + "' for '" + qId + "' in " + resource.getFilename());
                            }
                            List<String> tags = readStrings(qNode.path("tags")).stream()
                                    .map(s -> s.toLowerCase(Locale.ROOT)).toList();
                            questions.add(new BankQuestion(qId, tName, diff, requiredText(qNode, "text", resource.getFilename()), tags));
                        }
                        topics.add(new TopicBank(tName, List.of(), Collections.unmodifiableList(questions)));
                    }
                    sharedRoundsByNameLower.put(roundName.toLowerCase(Locale.ROOT), Collections.unmodifiableList(topics));
                    int total = topics.stream().mapToInt(t -> t.questions().size()).sum();
                    log.info("Loaded shared round '{}' with {} topics and {} questions", roundName, topics.size(), total);
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load shared round banks from classpath*:rounds/*.json", ex);
        }
    }

    private void loadBanks(ObjectMapper objectMapper) {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        try {
            Resource[] resources = resolver.getResources("classpath*:domains/*.json");
            for (Resource resource : resources) {
                try (InputStream is = resource.getInputStream()) {
                    DomainBank bank = parseBank(objectMapper.readTree(is), resource.getFilename());
                    banksById.put(bank.id().toLowerCase(Locale.ROOT), bank);
                    banksByNameLower.put(bank.name().toLowerCase(Locale.ROOT), bank);
                    log.info("Loaded domain bank '{}' with {} topics and {} questions",
                            bank.name(), bank.topics().size(), bank.totalQuestions());
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load domain question banks from classpath*:domains/*.json", ex);
        }
    }

    static DomainBank parseBank(JsonNode root, String sourceName) {
        String id = requiredText(root, "id", sourceName);
        String name = requiredText(root, "name", sourceName);
        List<String> keywords = readStrings(root.path("keywords"));
        List<String> frameworks = readStrings(root.path("frameworks"));
        JsonNode topicsNode = root.path("topics");
        if (!topicsNode.isArray() || topicsNode.isEmpty()) {
            throw new IllegalStateException("Domain bank " + sourceName + " must have at least one topic.");
        }
        List<TopicBank> topics = new ArrayList<>();
        Set<String> seenIds = new java.util.HashSet<>();
        Set<String> seenTexts = new java.util.HashSet<>();
        for (JsonNode tNode : topicsNode) {
            String tName = requiredText(tNode, "name", sourceName);
            List<String> tKeywords = readStrings(tNode.path("keywords"));
            JsonNode qNodes = tNode.path("questions");
            if (!qNodes.isArray() || qNodes.isEmpty()) {
                throw new IllegalStateException("Topic '" + tName + "' in " + sourceName + " has no questions.");
            }
            List<BankQuestion> questions = new ArrayList<>();
            for (JsonNode qNode : qNodes) {
                String qId = requiredText(qNode, "id", sourceName);
                if (!seenIds.add(qId)) {
                    throw new IllegalStateException("Duplicate question id '" + qId + "' in " + sourceName);
                }
                String diff = requiredText(qNode, "difficulty", sourceName).toLowerCase(Locale.ROOT);
                if (!VALID_DIFFICULTIES.contains(diff)) {
                    throw new IllegalStateException("Invalid difficulty '" + diff + "' for question '" + qId + "' in " + sourceName);
                }
                String text = requiredText(qNode, "text", sourceName);
                String normText = normalizeText(text);
                if (!seenTexts.add(normText)) {
                    throw new IllegalStateException("Duplicate question text for '" + qId + "' in " + sourceName);
                }
                List<String> tags = readStrings(qNode.path("tags")).stream()
                        .map(s -> s.toLowerCase(Locale.ROOT)).toList();
                questions.add(new BankQuestion(qId, tName, diff, text, tags));
            }
            topics.add(new TopicBank(tName, tKeywords, Collections.unmodifiableList(questions)));
        }
        return new DomainBank(
                id,
                name,
                Collections.unmodifiableList(keywords),
                Collections.unmodifiableList(frameworks),
                Collections.unmodifiableList(topics));
    }

    public List<DomainSummary> listSummaries() {
        List<DomainSummary> out = new ArrayList<>();
        for (PlaceholderDomain placeholder : PLACEHOLDER_DOMAINS) {
            DomainBank bank = banksById.get(placeholder.id());
            if (bank != null) {
                out.add(new DomainSummary(
                        bank.id(),
                        bank.name(),
                        true,
                        bank.keywords(),
                        bank.frameworks(),
                        bank.topicNames()));
            } else {
                out.add(new DomainSummary(
                        placeholder.id(),
                        placeholder.name(),
                        false,
                        placeholder.keywords(),
                        List.of(),
                        List.of()));
            }
        }
        for (DomainBank extra : banksById.values()) {
            boolean alreadyIncluded = out.stream().anyMatch(s -> s.id().equalsIgnoreCase(extra.id()));
            if (!alreadyIncluded) {
                out.add(new DomainSummary(
                        extra.id(),
                        extra.name(),
                        true,
                        extra.keywords(),
                        extra.frameworks(),
                        extra.topicNames()));
            }
        }
        return out;
    }

    public Optional<DomainBank> findBank(String domainNameOrId) {
        if (domainNameOrId == null || domainNameOrId.isBlank()) {
            return Optional.empty();
        }
        String key = domainNameOrId.trim().toLowerCase(Locale.ROOT);
        DomainBank byId = banksById.get(key);
        if (byId != null) {
            return Optional.of(byId);
        }
        DomainBank byName = banksByNameLower.get(key);
        if (byName != null) {
            return Optional.of(byName);
        }
        // Loose match e.g. "Java Backend Developer" -> "Java Backend"
        for (DomainBank bank : banksById.values()) {
            String lower = bank.name().toLowerCase(Locale.ROOT);
            if (key.contains(lower) || lower.contains(key)) {
                return Optional.of(bank);
            }
        }
        return Optional.empty();
    }

    public String resolveTopicName(DomainBank bank, String requestedTopic) {
        if (bank == null || requestedTopic == null || requestedTopic.isBlank()) {
            return "";
        }
        String target = requestedTopic.trim().toLowerCase(Locale.ROOT);
        for (TopicBank topic : bank.topics()) {
            if (topic.name().toLowerCase(Locale.ROOT).equals(target)) {
                return topic.name();
            }
        }
        return "";
    }

    public String detectDomainName(String resumeText) {
        String lower = resumeText == null ? "" : resumeText.toLowerCase(Locale.ROOT);
        if (lower.isBlank()) {
            return "";
        }
        String bestName = "";
        int bestScore = 0;
        for (DomainSummary summary : listSummaries()) {
            int score = 0;
            for (String kw : summary.keywords()) {
                if (containsKeyword(lower, kw)) {
                    score += kw.contains(" ") ? 3 : 2;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                bestName = summary.name();
            }
        }
        return bestScore >= 2 ? bestName : "";
    }

    public static List<String> difficultyOrderForExperience(String experience) {
        int years = parseYears(experience);
        if (years <= 1) {
            return List.of("easy", "medium", "hard");
        }
        if (years <= 4) {
            return List.of("medium", "easy", "hard");
        }
        return List.of("hard", "medium", "easy");
    }

    public static String primaryDifficultyForExperience(String experience) {
        return difficultyOrderForExperience(experience).get(0);
    }

    /**
     * Roughly 30% of technical questions (after Q1 Introduction):
     * Q3, Q6, Q9, Q12, Q15 are resume project slots.
     */
    public static boolean isProjectSlot(int nextQuestionNumber) {
        return nextQuestionNumber >= 3 && (nextQuestionNumber % 3 == 0);
    }

    public static List<String> difficultyOrderForCycle(String experience, int cycleIndex) {
        int baseYears = parseYears(experience);
        int baseLevel = baseYears <= 1 ? 0 : (baseYears <= 4 ? 1 : 2);
        int targetLevel = Math.min(2, baseLevel + Math.max(0, cycleIndex));
        return switch (targetLevel) {
            case 0 -> List.of("easy", "medium", "hard");
            case 1 -> List.of("medium", "hard", "easy");
            default -> List.of("hard", "medium", "easy");
        };
    }

    public static List<String> difficultyOrderForTechnicalProgression(int technicalQuestionsAsked) {
        if (technicalQuestionsAsked < 3) {
            return List.of("easy", "medium", "hard");
        }
        if (technicalQuestionsAsked < 6) {
            return List.of("medium", "hard", "easy");
        }
        return List.of("hard", "medium", "easy");
    }

    /**
     * Full interview rotation after Q1 Introduction (repeats every 8 main questions):
     * 2 Project, 4 Technical, 1 Behavioural, 1 HR.
     */
    public static String fullInterviewRoundAt(int zeroBasedMainIndex) {
        int slot = Math.floorMod(zeroBasedMainIndex, 8);
        if (slot < 2) {
            return "Project";
        }
        if (slot < 6) {
            return "Technical";
        }
        if (slot == 6) {
            return "Behavioural";
        }
        return "HR";
    }

    public Optional<BankQuestion> pickSharedRoundQuestion(
            String roundName,
            Set<String> historyQuestionIds,
            Set<String> historyNormalizedTexts,
            Set<String> currentNormalizedTexts,
            Set<String> currentUsedTopics) {
        List<TopicBank> topics = sharedRoundsByNameLower.get(roundName == null ? "" : roundName.toLowerCase(Locale.ROOT));
        if (topics == null || topics.isEmpty()) {
            return Optional.empty();
        }
        List<String> order = List.of("easy", "medium", "hard");
        List<TopicBank> unusedTopics = topics.stream()
                .filter(t -> !currentUsedTopics.contains(t.name().toLowerCase(Locale.ROOT)))
                .toList();
        Optional<BankQuestion> hit = findFirstByDifficulty(unusedTopics, order, historyQuestionIds, historyNormalizedTexts, currentNormalizedTexts);
        if (hit.isPresent()) {
            return hit;
        }
        Optional<BankQuestion> pass2 = findFirstByDifficulty(topics, order, historyQuestionIds, historyNormalizedTexts, currentNormalizedTexts);
        if (pass2.isPresent()) {
            return pass2;
        }
        return findFirstByDifficulty(topics, order, Set.of(), Set.of(), currentNormalizedTexts);
    }

    public List<TopicBank> getSharedRoundTopics(String roundName) {
        return sharedRoundsByNameLower.getOrDefault(roundName == null ? "" : roundName.toLowerCase(Locale.ROOT), List.of());
    }

    public Optional<BankQuestion> pickNextQuestion(
            DomainBank bank,
            String focusTopic,
            String experience,
            Set<String> historyQuestionIds,
            Set<String> historyNormalizedTexts,
            Set<String> currentNormalizedTexts,
            Set<String> currentUsedTopics) {
        return pickNextQuestion(bank, focusTopic, difficultyOrderForExperience(experience), historyQuestionIds, historyNormalizedTexts, currentNormalizedTexts, currentUsedTopics);
    }

    public Optional<BankQuestion> pickNextQuestion(
            DomainBank bank,
            String focusTopic,
            List<String> difficultyOrder,
            Set<String> historyQuestionIds,
            Set<String> historyNormalizedTexts,
            Set<String> currentNormalizedTexts,
            Set<String> currentUsedTopics) {
        if (bank == null) {
            return Optional.empty();
        }
        String canonicalTopic = resolveTopicName(bank, focusTopic);
        List<TopicBank> eligibleTopics = canonicalTopic.isEmpty()
                ? bank.topics()
                : bank.topics().stream().filter(t -> t.name().equals(canonicalTopic)).toList();

        // Pass 1: fresh topic (not yet asked in this interview) + unasked in history or current interview + preferred difficulty
        if (canonicalTopic.isEmpty()) {
            List<TopicBank> unusedTopics = eligibleTopics.stream()
                    .filter(t -> !currentUsedTopics.contains(t.name().toLowerCase(Locale.ROOT)))
                    .toList();
            Optional<BankQuestion> hit = findFirstByDifficulty(unusedTopics, difficultyOrder, historyQuestionIds, historyNormalizedTexts, currentNormalizedTexts);
            if (hit.isPresent()) {
                return hit;
            }
        }

        // Pass 2: any eligible topic + unasked in history or current interview + preferred difficulty
        Optional<BankQuestion> pass2 = findFirstByDifficulty(eligibleTopics, difficultyOrder, historyQuestionIds, historyNormalizedTexts, currentNormalizedTexts);
        if (pass2.isPresent()) {
            return pass2;
        }

        // Pass 3: if earlier sessions exhausted the bank/topic, recycle while still avoiding repeats inside this interview
        return findFirstByDifficulty(eligibleTopics, difficultyOrder, Set.of(), Set.of(), currentNormalizedTexts);
    }

    private Optional<BankQuestion> findFirstByDifficulty(
            List<TopicBank> topics,
            List<String> difficultyOrder,
            Set<String> excludedIds,
            Set<String> excludedHistoryTexts,
            Set<String> excludedCurrentTexts) {
        for (String diff : difficultyOrder) {
            // Ask "common"-tagged questions first within each difficulty level.
            for (boolean commonPass : new boolean[]{true, false}) {
                for (TopicBank topic : topics) {
                    for (BankQuestion q : topic.questions()) {
                        if (!q.difficulty().equals(diff) || q.isCommon() != commonPass) {
                            continue;
                        }
                        if (excludedIds.contains(q.id())) {
                            continue;
                        }
                        String norm = normalizeText(q.text());
                        if (excludedHistoryTexts.contains(norm) || excludedCurrentTexts.contains(norm)) {
                            continue;
                        }
                        return Optional.of(q);
                    }
                }
            }
        }
        return Optional.empty();
    }

    public static String normalizeText(String text) {
        if (text == null) {
            return "";
        }
        return text.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static int parseYears(String experience) {
        String lower = experience == null ? "" : experience.toLowerCase(Locale.ROOT).trim();
        if (lower.contains("fresher") || lower.equals("0") || lower.startsWith("0 ")) {
            return 0;
        }
        var matcher = NUMBER_PATTERN.matcher(lower);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group());
        }
        return 0;
    }

    private static boolean containsKeyword(String text, String keyword) {
        String kw = keyword.toLowerCase(Locale.ROOT).trim();
        if (kw.isEmpty()) {
            return false;
        }
        String pattern = "\\b" + Pattern.quote(kw) + "\\b";
        return Pattern.compile(pattern).matcher(text).find();
    }

    private static String requiredText(JsonNode node, String field, String sourceName) {
        String value = node.path(field).asText("").trim();
        if (value.isEmpty()) {
            throw new IllegalStateException("Missing required field '" + field + "' in " + sourceName);
        }
        return value;
    }

    private static List<String> readStrings(JsonNode node) {
        if (node == null || !node.isArray()) {
            return List.of();
        }
        List<String> items = new ArrayList<>();
        for (JsonNode child : node) {
            String value = child.asText("").trim();
            if (!value.isEmpty()) {
                items.add(value);
            }
        }
        return items;
    }

    private record PlaceholderDomain(String id, String name, List<String> keywords) {
    }

    public record DomainSummary(
            String id,
            String name,
            boolean hasBank,
            List<String> keywords,
            List<String> frameworks,
            List<String> topics) {
    }

    public record DomainBank(
            String id,
            String name,
            List<String> keywords,
            List<String> frameworks,
            List<TopicBank> topics) {

        public List<String> topicNames() {
            return topics.stream().map(TopicBank::name).toList();
        }

        public int totalQuestions() {
            return topics.stream().mapToInt(t -> t.questions().size()).sum();
        }
    }

    public record TopicBank(
            String name,
            List<String> keywords,
            List<BankQuestion> questions) {
    }

    public record BankQuestion(
            String id,
            String topic,
            String difficulty,
            String text,
            List<String> tags) {

        public BankQuestion(String id, String topic, String difficulty, String text) {
            this(id, topic, difficulty, text, List.of());
        }

        public boolean isCommon() {
            return tags != null && tags.contains("common");
        }
    }
}
