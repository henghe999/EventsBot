package com.example.linear.service;

import com.example.linear.common.BusinessException;
import com.example.linear.common.ErrorCode;
import com.example.linear.common.PageResponse;
import com.example.linear.dto.QuizDto;
import com.example.linear.entity.AnswerRecord;
import com.example.linear.entity.Question;
import com.example.linear.entity.QuestionAnswerKey;
import com.example.linear.entity.QuizSession;
import com.example.linear.entity.QuizSessionItem;
import com.example.linear.entity.RatingHistory;
import com.example.linear.entity.StudentProfile;
import com.example.linear.mapper.QuizMapper;
import com.example.linear.mapper.StudentMapper;
import com.example.linear.util.AnswerNormalizer;
import com.example.linear.util.JsonUtil;
import com.example.linear.util.TimeScoreUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class QuizService {

    private static final Map<String, Double> CHAPTER_PRIORITY = Map.of(
        "DET", 0.15,
        "MAT", 0.25,
        "LES", 0.20,
        "VEC", 0.15,
        "EIG", 0.15,
        "QUAD", 0.10
    );

    private final StudentMapper studentMapper;
    private final QuizMapper quizMapper;
    private final QuestionService questionService;
    private final SystemConfigService systemConfigService;
    private final LeaderboardService leaderboardService;
    private final StringRedisTemplate stringRedisTemplate;

    @Transactional
    public Map<String, Object> startSession(Long studentId) {
        StudentProfile studentProfile = loadStudent(studentId);
        QuizSession existing = quizMapper.findInProgressSession(studentId).orElse(null);
        if (existing != null) {
            return currentPayload(existing, studentId);
        }
        int totalItems = systemConfigService.getInt("quiz.totalItems");
        List<QuestionBundle> bundles = questionService.loadActiveQuestionBundles();
        if (bundles.size() < totalItems) {
            throw new BusinessException(ErrorCode.BIZ_RULE, "题库不足，无法开始 20 题场次");
        }
        QuizSession session = new QuizSession();
        session.setStudentId(studentId);
        session.setStatus("IN_PROGRESS");
        session.setTotalItems(totalItems);
        session.setAnsweredItems(0);
        session.setRawTotalScore(BigDecimal.ZERO);
        session.setInternalScore(BigDecimal.ZERO);
        session.setRatingBefore(studentProfile.getRating());
        session.setStartedAt(LocalDateTime.now());
        Long sessionId = quizMapper.insertSession(session);
        session.setId(sessionId);

        SelectedQuestion selectedQuestion = selectQuestion(studentProfile, session, List.of(), List.of());
        createSessionItem(sessionId, 1, selectedQuestion);
        return currentPayload(session, studentId);
    }

    @Transactional
    public Map<String, Object> getCurrent(Long studentId, Long sessionId) {
        QuizSession session = loadOwnedSession(studentId, sessionId);
        return currentPayload(session, studentId);
    }

    @Transactional
    public Map<String, Object> submitAnswer(Long studentId, Long sessionId, QuizDto.SubmitAnswerRequest request) {
        QuizSession session = loadOwnedSession(studentId, sessionId);
        if (!"IN_PROGRESS".equals(session.getStatus())) {
            throw new BusinessException(ErrorCode.BIZ_RULE, "场次已结束");
        }
        QuizSessionItem sessionItem = quizMapper.findSessionItem(sessionId, request.getItemNo())
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "题目不存在"));
        if (quizMapper.findAnswerBySessionItemId(sessionItem.getId()).isPresent()) {
            throw new BusinessException(ErrorCode.CONFLICT, "该题已提交");
        }

        String lockKey = "quiz:submit:lock:" + sessionId + ":" + request.getItemNo();
        Boolean locked = stringRedisTemplate.opsForValue().setIfAbsent(lockKey, "1", Duration.ofSeconds(10));
        if (Boolean.FALSE.equals(locked)) {
            throw new BusinessException(ErrorCode.CONFLICT, "请勿重复提交");
        }
        try {
            QuestionBundle bundle = questionService.loadQuestionBundle(sessionItem.getQuestionId());
            int usedSeconds = (int) Math.max(0, ChronoUnit.SECONDS.between(sessionItem.getServedAt(), LocalDateTime.now()));
            boolean correct = isCorrect(bundle.getAnswerKeys(), request.getAnswer());
            int fullTimeSeconds = systemConfigService.getInt("score.fullTimeSeconds");
            int zeroTimeSeconds = systemConfigService.getInt("score.zeroTimeSeconds");
            BigDecimal timeScore = correct ? TimeScoreUtil.calculateTimeScore(usedSeconds, fullTimeSeconds, zeroTimeSeconds) : BigDecimal.ZERO;
            BigDecimal rawScore = correct ? BigDecimal.valueOf(75).add(timeScore) : BigDecimal.ZERO;
            BigDecimal internalGain = calculateInternalGain(rawScore, sessionItem.getExpectedProbability(), sessionItem.getDifficultyWeight());

            AnswerRecord answerRecord = new AnswerRecord();
            answerRecord.setSessionId(sessionId);
            answerRecord.setSessionItemId(sessionItem.getId());
            answerRecord.setStudentId(studentId);
            answerRecord.setAnswerText(request.getAnswer());
            answerRecord.setNormalizedAnswer(AnswerNormalizer.normalizeForType(request.getAnswer(), primaryAnswerType(bundle.getAnswerKeys())));
            answerRecord.setIsCorrect(correct ? 1 : 0);
            answerRecord.setUsedSeconds(usedSeconds);
            answerRecord.setTimeScore(timeScore.setScale(2, RoundingMode.HALF_UP));
            answerRecord.setRawScore(rawScore.setScale(2, RoundingMode.HALF_UP));
            answerRecord.setCreatedAt(LocalDateTime.now());
            quizMapper.insertAnswerRecord(answerRecord);

            session.setAnsweredItems(session.getAnsweredItems() + 1);
            session.setRawTotalScore(session.getRawTotalScore().add(rawScore).setScale(2, RoundingMode.HALF_UP));
            session.setInternalScore(session.getInternalScore().add(internalGain).setScale(2, RoundingMode.HALF_UP));

            Map<String, Object> response = new HashMap<>();
            response.put("itemNo", request.getItemNo());
            response.put("isCorrect", correct);
            response.put("rawScore", rawScore.setScale(2, RoundingMode.HALF_UP));
            response.put("timeScore", timeScore.setScale(2, RoundingMode.HALF_UP));
            response.put("usedSeconds", usedSeconds);
            response.put("correctAnswers", correctAnswerValues(bundle.getAnswerKeys()));
            response.put("correctAnswerType", primaryAnswerType(bundle.getAnswerKeys()));

            if (session.getAnsweredItems() >= session.getTotalItems()) {
                finalizeSession(session, loadStudent(studentId));
                response.put("result", buildResultData(sessionId, studentId));
                response.put("hasNextQuestion", false);
            } else if (Boolean.TRUE.equals(request.getDeferNextQuestion())) {
                session.setStatus("IN_PROGRESS");
                quizMapper.updateSessionProgress(session);
                response.put("hasNextQuestion", true);
                response.put("nextItemNo", session.getAnsweredItems() + 1);
            } else {
                List<QuizSessionItem> items = quizMapper.listSessionItems(sessionId);
                List<AnswerRecord> answers = quizMapper.listAnswerRecords(sessionId);
                SelectedQuestion selectedQuestion = selectQuestion(loadStudent(studentId), session, items, answers);
                QuizSessionItem nextSessionItem = createSessionItem(sessionId, session.getAnsweredItems() + 1, selectedQuestion);
                session.setStatus("IN_PROGRESS");
                quizMapper.updateSessionProgress(session);
                response.put("hasNextQuestion", true);
                response.put("nextItemNo", session.getAnsweredItems() + 1);
                response.put("nextQuestion", buildQuestionPayload(sessionId, session.getAnsweredItems() + 1, selectedQuestion, nextSessionItem));
            }
            response.put("answeredItems", session.getAnsweredItems());
            response.put("totalItems", session.getTotalItems());
            return response;
        } finally {
            stringRedisTemplate.delete(lockKey);
        }
    }

    public Map<String, Object> getResult(Long studentId, Long sessionId) {
        loadOwnedSession(studentId, sessionId);
        return buildResultData(sessionId, studentId);
    }

    @Transactional
    public Map<String, Object> finishSession(Long studentId, Long sessionId) {
        QuizSession session = loadOwnedSession(studentId, sessionId);
        if ("COMPLETED".equals(session.getStatus())) {
            return buildResultData(sessionId, studentId);
        }
        if (!"IN_PROGRESS".equals(session.getStatus())) {
            throw new BusinessException(ErrorCode.BIZ_RULE, "场次已结束");
        }

        List<AnswerRecord> answers = quizMapper.listAnswerRecords(sessionId);
        if (answers.isEmpty()) {
            throw new BusinessException(ErrorCode.BIZ_RULE, "至少完成 1 题后才能退出考试并计算 rating");
        }
        Set<Long> answeredSessionItemIds = new HashSet<>();
        for (AnswerRecord answer : answers) {
            answeredSessionItemIds.add(answer.getSessionItemId());
        }
        List<QuizSessionItem> answeredItems = quizMapper.listSessionItems(sessionId).stream()
            .filter(item -> answeredSessionItemIds.contains(item.getId()))
            .toList();
        if (answeredItems.isEmpty()) {
            throw new BusinessException(ErrorCode.BIZ_RULE, "没有可用于结算的作答记录");
        }
        session.setAnsweredItems(answeredItems.size());
        finalizeSession(session, loadStudent(studentId), answeredItems, "QUIZ_EXITED");
        return buildResultData(sessionId, studentId);
    }

    public PageResponse<Map<String, Object>> pageSessions(Long studentId, long pageNo, long pageSize) {
        long offset = (pageNo - 1) * pageSize;
        return new PageResponse<>(quizMapper.pageSessions(studentId, offset, pageSize), pageNo, pageSize, quizMapper.countSessions(studentId));
    }

    private StudentProfile loadStudent(Long studentId) {
        return studentMapper.findByUserId(studentId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "学生不存在"));
    }

    private QuizSession loadOwnedSession(Long studentId, Long sessionId) {
        QuizSession session = quizMapper.findById(sessionId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "场次不存在"));
        if (!session.getStudentId().equals(studentId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权限访问该场次");
        }
        return session;
    }

    private Map<String, Object> currentPayload(QuizSession session, Long studentId) {
        if ("COMPLETED".equals(session.getStatus())) {
            return buildResultData(session.getId(), studentId);
        }
        int currentItemNo = session.getAnsweredItems() + 1;
        QuizSessionItem sessionItem = ensureSessionItemServed(session, studentId, currentItemNo);
        Map<String, Object> question = JsonUtil.fromJson(sessionItem.getQuestionSnapshot(), new TypeReference<LinkedHashMap<String, Object>>() {
        });
        int fullTimeSeconds = systemConfigService.getInt("score.fullTimeSeconds");
        int zeroTimeSeconds = systemConfigService.getInt("score.zeroTimeSeconds");

        Map<String, Object> progress = new HashMap<>();
        progress.put("sessionId", session.getId());
        progress.put("itemNo", currentItemNo);
        progress.put("answeredItems", session.getAnsweredItems());
        progress.put("totalItems", session.getTotalItems());
        progress.put("elapsedSeconds", elapsedSeconds(sessionItem.getServedAt()));
        progress.put("servedAt", sessionItem.getServedAt());
        progress.put("fullTimeSeconds", fullTimeSeconds);
        progress.put("zeroTimeSeconds", zeroTimeSeconds);

        Map<String, Object> data = new HashMap<>();
        data.put("sessionId", session.getId());
        data.put("itemNo", currentItemNo);
        data.put("question", question);
        data.put("progress", progress);
        data.put("elapsedSeconds", progress.get("elapsedSeconds"));
        data.put("servedAt", sessionItem.getServedAt());
        data.put("answeredSummary", buildAnsweredSummary(session.getId()));
        return data;
    }

    private QuizSessionItem ensureSessionItemServed(QuizSession session, Long studentId, int itemNo) {
        QuizSessionItem existing = quizMapper.findSessionItem(session.getId(), itemNo).orElse(null);
        if (existing != null) {
            return existing;
        }
        String lockKey = "quiz:serve:lock:" + session.getId() + ":" + itemNo;
        Boolean locked = stringRedisTemplate.opsForValue().setIfAbsent(lockKey, "1", Duration.ofSeconds(10));
        if (Boolean.FALSE.equals(locked)) {
            return quizMapper.findSessionItem(session.getId(), itemNo)
                .orElseThrow(() -> new BusinessException(ErrorCode.CONFLICT, "正在生成下一题，请稍候"));
        }
        try {
            QuizSessionItem doubleChecked = quizMapper.findSessionItem(session.getId(), itemNo).orElse(null);
            if (doubleChecked != null) {
                return doubleChecked;
            }
            List<QuizSessionItem> items = quizMapper.listSessionItems(session.getId());
            List<AnswerRecord> answers = quizMapper.listAnswerRecords(session.getId());
            SelectedQuestion selectedQuestion = selectQuestion(loadStudent(studentId), session, items, answers);
            return createSessionItem(session.getId(), itemNo, selectedQuestion);
        } finally {
            stringRedisTemplate.delete(lockKey);
        }
    }

    private List<Map<String, Object>> buildAnsweredSummary(Long sessionId) {
        List<QuizSessionItem> items = quizMapper.listSessionItems(sessionId);
        List<AnswerRecord> answers = quizMapper.listAnswerRecords(sessionId);
        if (answers.isEmpty()) {
            return List.of();
        }
        Map<Long, AnswerRecord> answerMap = new HashMap<>();
        for (AnswerRecord answer : answers) {
            answerMap.put(answer.getSessionItemId(), answer);
        }
        List<Map<String, Object>> summary = new ArrayList<>();
        for (QuizSessionItem item : items) {
            AnswerRecord answer = answerMap.get(item.getId());
            if (answer == null) {
                continue;
            }
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("itemNo", item.getItemNo());
            entry.put("isCorrect", answer.getIsCorrect() == 1);
            entry.put("usedSeconds", answer.getUsedSeconds());
            entry.put("timeScore", answer.getTimeScore());
            entry.put("rawScore", answer.getRawScore());
            summary.add(entry);
        }
        return summary;
    }

    private QuizSessionItem createSessionItem(Long sessionId, int itemNo, SelectedQuestion selectedQuestion) {
        QuizSessionItem sessionItem = new QuizSessionItem();
        sessionItem.setSessionId(sessionId);
        sessionItem.setItemNo(itemNo);
        sessionItem.setQuestionId(selectedQuestion.bundle().getQuestion().getId());
        sessionItem.setQuestionSnapshot(questionService.buildSnapshotJson(selectedQuestion.bundle()));
        sessionItem.setExpectedProbability(selectedQuestion.expectedProbability().setScale(4, RoundingMode.HALF_UP));
        sessionItem.setDifficultyWeight(selectedQuestion.bundle().getQuestion().getDifficultyWeight());
        sessionItem.setServedAt(LocalDateTime.now());
        quizMapper.insertSessionItem(sessionItem);
        return sessionItem;
    }

    private SelectedQuestion selectQuestion(StudentProfile studentProfile,
                                            QuizSession session,
                                            List<QuizSessionItem> items,
                                            List<AnswerRecord> answers) {
        List<QuestionBundle> bundles = questionService.loadActiveQuestionBundles();
        Set<Long> usedQuestionIds = new HashSet<>();
        Map<String, Integer> chapterCounts = new HashMap<>();
        List<String> recentChapters = new ArrayList<>();
        for (QuizSessionItem item : items) {
            usedQuestionIds.add(item.getQuestionId());
            Map<String, Object> snapshot = JsonUtil.fromJson(item.getQuestionSnapshot(), new TypeReference<LinkedHashMap<String, Object>>() {
            });
            String chapterCode = String.valueOf(snapshot.get("chapterCode"));
            chapterCounts.merge(chapterCode, 1, Integer::sum);
            recentChapters.add(chapterCode);
        }
        if (recentChapters.size() > 2) {
            recentChapters = recentChapters.subList(recentChapters.size() - 2, recentChapters.size());
        }
        Map<Long, Integer> historicalUsage = quizMapper.countQuestionUsageByStudent(studentProfile.getUserId());
        boolean freshCandidateAvailable = hasFreshCandidate(bundles, usedQuestionIds, historicalUsage);

        double theta = studentProfile.getRating().subtract(BigDecimal.valueOf(1000)).divide(BigDecimal.valueOf(200), 6, RoundingMode.HALF_UP).doubleValue();
        double targetProbability = targetProbability(answers);
        double minProbability = systemConfigService.getDecimal("selection.p.min").doubleValue();
        double maxProbability = systemConfigService.getDecimal("selection.p.max").doubleValue();

        SelectedQuestion bestPrimary = null;
        SelectedQuestion bestFallback = null;
        for (QuestionBundle bundle : bundles) {
            Question question = bundle.getQuestion();
            if (usedQuestionIds.contains(question.getId())) {
                continue;
            }
            Integer usedCount = historicalUsage.get(question.getId());
            if (shouldSkipHistoricallyUsedQuestion(freshCandidateAvailable, usedCount)) {
                continue;
            }
            String chapterCode = question.getChapterCode();
            double probability = 1d / (1d + Math.exp(-(theta - question.getDifficultyTheta().doubleValue())));
            double score = Math.abs(probability - targetProbability);
            score += historicalUsagePenalty(usedCount);
            score += chapterCounts.getOrDefault(chapterCode, 0) * 0.08;
            score -= CHAPTER_PRIORITY.getOrDefault(chapterCode, 0.1) * 0.04;
            if (recentChapters.size() >= 2
                && recentChapters.get(recentChapters.size() - 1).equals(chapterCode)
                && recentChapters.get(recentChapters.size() - 2).equals(chapterCode)) {
                score += 0.5;
            }
            SelectedQuestion candidate = new SelectedQuestion(bundle, BigDecimal.valueOf(probability), score);
            if (probability >= minProbability && probability <= maxProbability) {
                if (bestPrimary == null || candidate.score() < bestPrimary.score()) {
                    bestPrimary = candidate;
                }
            } else if (probability >= 0.35 && probability <= 0.85) {
                if (bestFallback == null || candidate.score() < bestFallback.score()) {
                    bestFallback = candidate;
                }
            } else if (bestFallback == null || candidate.score() < bestFallback.score()) {
                bestFallback = candidate;
            }
        }

        if (bestPrimary != null) {
            return bestPrimary;
        }
        if (bestFallback != null) {
            return bestFallback;
        }
        throw new BusinessException(ErrorCode.BIZ_RULE, "题库不足，无法继续选题");
    }

    private boolean hasFreshCandidate(List<QuestionBundle> bundles,
                                      Set<Long> usedQuestionIds,
                                      Map<Long, Integer> historicalUsage) {
        for (QuestionBundle bundle : bundles) {
            Long questionId = bundle.getQuestion().getId();
            if (!usedQuestionIds.contains(questionId) && !historicalUsage.containsKey(questionId)) {
                return true;
            }
        }
        return false;
    }

    public static boolean shouldSkipHistoricallyUsedQuestion(boolean freshCandidateAvailable, Integer usedCount) {
        return freshCandidateAvailable && usedCount != null && usedCount > 0;
    }

    public static double historicalUsagePenalty(Integer usedCount) {
        if (usedCount == null || usedCount <= 0) {
            return 0d;
        }
        return usedCount * 1.25d;
    }

    private double targetProbability(List<AnswerRecord> answers) {
        if (answers.isEmpty()) {
            return 0.60;
        }
        List<AnswerRecord> recent = answers.stream()
            .sorted(Comparator.comparing(AnswerRecord::getCreatedAt).reversed())
            .limit(2)
            .toList();
        boolean allCorrect = recent.stream().allMatch(item -> item.getIsCorrect() == 1);
        boolean allWrong = recent.stream().allMatch(item -> item.getIsCorrect() == 0);
        double averageRaw = recent.stream()
            .map(AnswerRecord::getRawScore)
            .mapToDouble(BigDecimal::doubleValue)
            .average()
            .orElse(60d);
        if (allCorrect && averageRaw >= 90) {
            return 0.52;
        }
        if (allWrong || averageRaw <= 40) {
            return 0.72;
        }
        return 0.60;
    }

    private boolean isCorrect(List<QuestionAnswerKey> answerKeys, String submittedAnswer) {
        String answerType = primaryAnswerType(answerKeys);
        BigDecimal defaultTolerance = systemConfigService.getDecimal("answer.defaultTolerance");
        for (QuestionAnswerKey answerKey : answerKeys) {
            if (AnswerNormalizer.matches(submittedAnswer, answerKey.getAnswerValue(), answerKey.getAnswerType(), answerKey.getTolerance(), defaultTolerance)) {
                return true;
            }
        }
        if ("EXACT".equals(answerType)) {
            String normalizedSubmitted = AnswerNormalizer.normalizeForType(submittedAnswer, "EXACT");
            return answerKeys.stream().anyMatch(key ->
                normalizedSubmitted.equals(AnswerNormalizer.normalizeForType(key.getAnswerValue(), "EXACT"))
            );
        }
        return false;
    }

    private String primaryAnswerType(List<QuestionAnswerKey> answerKeys) {
        return answerKeys.stream()
            .filter(item -> item.getIsPrimary() != null && item.getIsPrimary() == 1)
            .findFirst()
            .map(QuestionAnswerKey::getAnswerType)
            .orElse("EXACT");
    }

    private BigDecimal calculateInternalGain(BigDecimal rawScore,
                                             BigDecimal expectedProbability,
                                             BigDecimal difficultyWeight) {
        BigDecimal normalizedScore = rawScore.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
        BigDecimal evidence = normalizedScore.subtract(expectedProbability);
        return evidence.multiply(difficultyWeight).multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);
    }

    private void finalizeSession(QuizSession session, StudentProfile studentProfile) {
        finalizeSession(session, studentProfile, quizMapper.listSessionItems(session.getId()), "QUIZ_COMPLETED");
    }

    private void finalizeSession(QuizSession session,
                                 StudentProfile studentProfile,
                                 List<QuizSessionItem> scoringItems,
                                 String reason) {
        if (scoringItems.isEmpty()) {
            throw new BusinessException(ErrorCode.BIZ_RULE, "没有可用于结算的题目");
        }
        BigDecimal expectedAverage = scoringItems.stream()
            .map(QuizSessionItem::getExpectedProbability)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .divide(BigDecimal.valueOf(scoringItems.size()), 4, RoundingMode.HALF_UP);
        BigDecimal sessionActual = session.getInternalScore().divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
        sessionActual = clamp(sessionActual, BigDecimal.ZERO, BigDecimal.ONE);
        int completedBefore = studentProfile.getCompletedSessions();
        BigDecimal ratingDeltaMax = systemConfigService.getDecimal("rating.delta.max");
        BigDecimal kValue = completedBefore < 10
            ? systemConfigService.getDecimal("rating.k.new")
            : completedBefore < 50
                ? systemConfigService.getDecimal("rating.k.middle")
                : systemConfigService.getDecimal("rating.k.stable");
        BigDecimal ratingDelta = kValue.multiply(sessionActual.subtract(expectedAverage)).setScale(2, RoundingMode.HALF_UP);
        ratingDelta = clamp(ratingDelta, ratingDeltaMax.negate(), ratingDeltaMax);
        BigDecimal ratingMin = systemConfigService.getDecimal("rating.min");
        BigDecimal ratingMax = systemConfigService.getDecimal("rating.max");
        BigDecimal newRating = clamp(session.getRatingBefore().add(ratingDelta), ratingMin, ratingMax)
            .setScale(2, RoundingMode.HALF_UP);
        ratingDelta = newRating.subtract(session.getRatingBefore()).setScale(2, RoundingMode.HALF_UP);

        session.setStatus("COMPLETED");
        session.setRatingAfter(newRating);
        session.setRatingDelta(ratingDelta);
        session.setFinishedAt(LocalDateTime.now());
        quizMapper.updateSessionProgress(session);

        int completedAfter = completedBefore + 1;
        BigDecimal newAverageRaw = studentProfile.getAvgRawScore()
            .multiply(BigDecimal.valueOf(completedBefore))
            .add(session.getRawTotalScore())
            .divide(BigDecimal.valueOf(completedAfter), 2, RoundingMode.HALF_UP);
        studentMapper.updateRatingAndStats(studentProfile.getUserId(), newRating, completedAfter, newAverageRaw, LocalDateTime.now());

        RatingHistory ratingHistory = new RatingHistory();
        ratingHistory.setStudentId(studentProfile.getUserId());
        ratingHistory.setSessionId(session.getId());
        ratingHistory.setRatingBefore(session.getRatingBefore());
        ratingHistory.setRatingAfter(newRating);
        ratingHistory.setRatingDelta(ratingDelta);
        ratingHistory.setReason(reason);
        ratingHistory.setCreatedAt(LocalDateTime.now());
        quizMapper.insertRatingHistory(ratingHistory);

        leaderboardService.invalidateLeaderboard(studentProfile.getClassId());
    }

    private BigDecimal clamp(BigDecimal value, BigDecimal min, BigDecimal max) {
        if (value.compareTo(min) < 0) {
            return min;
        }
        if (value.compareTo(max) > 0) {
            return max;
        }
        return value;
    }

    private Map<String, Object> buildResultData(Long sessionId, Long studentId) {
        QuizSession session = loadOwnedSession(studentId, sessionId);
        List<QuizSessionItem> items = quizMapper.listSessionItems(sessionId);
        List<AnswerRecord> answers = quizMapper.listAnswerRecords(sessionId);
        Map<Long, AnswerRecord> answerMap = new HashMap<>();
        for (AnswerRecord answer : answers) {
            answerMap.put(answer.getSessionItemId(), answer);
        }
        List<Map<String, Object>> itemResults = new ArrayList<>();
        for (QuizSessionItem item : items) {
            Map<String, Object> snapshot = JsonUtil.fromJson(item.getQuestionSnapshot(), new TypeReference<LinkedHashMap<String, Object>>() {
            });
            AnswerRecord answer = answerMap.get(item.getId());
            if ("COMPLETED".equals(session.getStatus()) && answer == null) {
                continue;
            }
            QuestionBundle bundle = questionService.loadQuestionBundle(item.getQuestionId());
            Map<String, Object> itemResult = new LinkedHashMap<>();
            itemResult.put("itemNo", item.getItemNo());
            itemResult.put("question", snapshot);
            itemResult.put("expectedProbability", item.getExpectedProbability());
            itemResult.put("correctAnswers", correctAnswerValues(bundle.getAnswerKeys()));
            itemResult.put("correctAnswerType", primaryAnswerType(bundle.getAnswerKeys()));
            if (answer != null) {
                itemResult.put("answer", answer.getAnswerText());
                itemResult.put("isCorrect", answer.getIsCorrect() == 1);
                itemResult.put("usedSeconds", answer.getUsedSeconds());
                itemResult.put("timeScore", answer.getTimeScore());
                itemResult.put("rawScore", answer.getRawScore());
            }
            itemResults.add(itemResult);
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("sessionId", session.getId());
        summary.put("status", session.getStatus());
        summary.put("totalItems", session.getTotalItems());
        summary.put("answeredItems", session.getAnsweredItems());
        summary.put("rawTotalScore", session.getRawTotalScore());
        summary.put("internalScore", session.getInternalScore());
        summary.put("ratingBefore", session.getRatingBefore());
        summary.put("ratingAfter", session.getRatingAfter());
        summary.put("ratingDelta", session.getRatingDelta());
        summary.put("startedAt", session.getStartedAt());
        summary.put("finishedAt", session.getFinishedAt());
        summary.put("finishType", session.getAnsweredItems() >= session.getTotalItems() ? "COMPLETED" : "EARLY_EXIT");

        Map<String, Object> data = new HashMap<>();
        data.put("summary", summary);
        data.put("itemResults", itemResults);
        data.put("ratingDelta", session.getRatingDelta());
        return data;
    }

    private List<String> correctAnswerValues(List<QuestionAnswerKey> answerKeys) {
        return answerKeys.stream()
            .map(QuestionAnswerKey::getAnswerValue)
            .toList();
    }

    private int elapsedSeconds(LocalDateTime servedAt) {
        return (int) Math.max(0, ChronoUnit.SECONDS.between(servedAt, LocalDateTime.now()));
    }

    private Map<String, Object> buildQuestionPayload(Long sessionId,
                                                     int itemNo,
                                                     SelectedQuestion selectedQuestion,
                                                     QuizSessionItem sessionItem) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("sessionId", sessionId);
        payload.put("itemNo", itemNo);
        payload.put("questionId", selectedQuestion.bundle().getQuestion().getId());
        payload.put("question", questionService.buildQuestionSnapshot(selectedQuestion.bundle()));
        payload.put("elapsedSeconds", elapsedSeconds(sessionItem.getServedAt()));
        payload.put("servedAt", sessionItem.getServedAt());
        return payload;
    }

    private record SelectedQuestion(QuestionBundle bundle, BigDecimal expectedProbability, double score) {
    }
}
