package com.example.linear.mapper;

import com.example.linear.entity.AnswerRecord;
import com.example.linear.entity.RatingHistory;
import com.example.linear.entity.QuizSession;
import com.example.linear.entity.QuizSessionItem;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class QuizMapper {

    private final BaseMapperSupport support;

    public Optional<QuizSession> findInProgressSession(Long studentId) {
        String sql = """
            SELECT *
            FROM quiz_sessions
            WHERE student_id = :studentId AND status = 'IN_PROGRESS'
            ORDER BY id DESC
            LIMIT 1
            """;
        return support.namedJdbc()
            .query(sql, Map.of("studentId", studentId), support.rowMapper(QuizSession.class))
            .stream()
            .findFirst();
    }

    public Optional<QuizSession> findById(Long sessionId) {
        String sql = "SELECT * FROM quiz_sessions WHERE id = :id";
        return support.namedJdbc()
            .query(sql, Map.of("id", sessionId), support.rowMapper(QuizSession.class))
            .stream()
            .findFirst();
    }

    public Long insertSession(QuizSession session) {
        String sql = """
            INSERT INTO quiz_sessions(student_id, status, total_items, answered_items, raw_total_score, internal_score,
                                      rating_before, rating_after, rating_delta, started_at, finished_at)
            VALUES(:studentId, :status, :totalItems, :answeredItems, :rawTotalScore, :internalScore,
                   :ratingBefore, :ratingAfter, :ratingDelta, :startedAt, :finishedAt)
            """;
        Map<String, Object> params = support.newParams();
        params.put("studentId", session.getStudentId());
        params.put("status", session.getStatus());
        params.put("totalItems", session.getTotalItems());
        params.put("answeredItems", session.getAnsweredItems());
        params.put("rawTotalScore", session.getRawTotalScore());
        params.put("internalScore", session.getInternalScore());
        params.put("ratingBefore", session.getRatingBefore());
        params.put("ratingAfter", session.getRatingAfter());
        params.put("ratingDelta", session.getRatingDelta());
        params.put("startedAt", support.timestamp(session.getStartedAt()));
        params.put("finishedAt", support.timestamp(session.getFinishedAt()));
        return support.insertAndReturnId(sql, params);
    }

    public void updateSessionProgress(QuizSession session) {
        String sql = """
            UPDATE quiz_sessions
            SET status = :status,
                answered_items = :answeredItems,
                raw_total_score = :rawTotalScore,
                internal_score = :internalScore,
                rating_after = :ratingAfter,
                rating_delta = :ratingDelta,
                finished_at = :finishedAt
            WHERE id = :id
            """;
        Map<String, Object> params = support.newParams();
        params.put("status", session.getStatus());
        params.put("answeredItems", session.getAnsweredItems());
        params.put("rawTotalScore", session.getRawTotalScore());
        params.put("internalScore", session.getInternalScore());
        params.put("ratingAfter", session.getRatingAfter());
        params.put("ratingDelta", session.getRatingDelta());
        params.put("finishedAt", support.timestamp(session.getFinishedAt()));
        params.put("id", session.getId());
        support.namedJdbc().update(sql, params);
    }

    public Long insertSessionItem(QuizSessionItem item) {
        String sql = """
            INSERT INTO quiz_session_items(session_id, item_no, question_id, question_snapshot, expected_probability, difficulty_weight, served_at)
            VALUES(:sessionId, :itemNo, :questionId, :questionSnapshot, :expectedProbability, :difficultyWeight, :servedAt)
            """;
        Map<String, Object> params = Map.of(
            "sessionId", item.getSessionId(),
            "itemNo", item.getItemNo(),
            "questionId", item.getQuestionId(),
            "questionSnapshot", item.getQuestionSnapshot(),
            "expectedProbability", item.getExpectedProbability(),
            "difficultyWeight", item.getDifficultyWeight(),
            "servedAt", support.timestamp(item.getServedAt())
        );
        return support.insertAndReturnId(sql, params);
    }

    public Optional<QuizSessionItem> findSessionItem(Long sessionId, Integer itemNo) {
        String sql = "SELECT * FROM quiz_session_items WHERE session_id = :sessionId AND item_no = :itemNo";
        return support.namedJdbc()
            .query(sql, Map.of("sessionId", sessionId, "itemNo", itemNo), support.rowMapper(QuizSessionItem.class))
            .stream()
            .findFirst();
    }

    public List<QuizSessionItem> listSessionItems(Long sessionId) {
        String sql = "SELECT * FROM quiz_session_items WHERE session_id = :sessionId ORDER BY item_no ASC";
        return support.namedJdbc().query(sql, Map.of("sessionId", sessionId), support.rowMapper(QuizSessionItem.class));
    }

    public Map<Long, Integer> countQuestionUsageByStudent(Long studentId) {
        String sql = """
            SELECT qsi.question_id AS questionId, COUNT(*) AS usedCount
            FROM quiz_session_items qsi
            JOIN quiz_sessions qs ON qs.id = qsi.session_id
            WHERE qs.student_id = :studentId
            GROUP BY qsi.question_id
            """;
        Map<Long, Integer> usage = new java.util.HashMap<>();
        support.namedJdbc().queryForList(sql, Map.of("studentId", studentId)).forEach(row -> {
            Number questionId = (Number) row.get("questionId");
            Number usedCount = (Number) row.get("usedCount");
            if (questionId != null && usedCount != null) {
                usage.put(questionId.longValue(), usedCount.intValue());
            }
        });
        return usage;
    }

    public Long insertAnswerRecord(AnswerRecord answerRecord) {
        String sql = """
            INSERT INTO answer_records(session_id, session_item_id, student_id, answer_text, normalized_answer,
                                       is_correct, used_seconds, time_score, raw_score, created_at)
            VALUES(:sessionId, :sessionItemId, :studentId, :answerText, :normalizedAnswer,
                   :isCorrect, :usedSeconds, :timeScore, :rawScore, :createdAt)
            """;
        Map<String, Object> params = Map.of(
            "sessionId", answerRecord.getSessionId(),
            "sessionItemId", answerRecord.getSessionItemId(),
            "studentId", answerRecord.getStudentId(),
            "answerText", answerRecord.getAnswerText(),
            "normalizedAnswer", answerRecord.getNormalizedAnswer(),
            "isCorrect", answerRecord.getIsCorrect(),
            "usedSeconds", answerRecord.getUsedSeconds(),
            "timeScore", answerRecord.getTimeScore(),
            "rawScore", answerRecord.getRawScore(),
            "createdAt", support.timestamp(answerRecord.getCreatedAt())
        );
        return support.insertAndReturnId(sql, params);
    }

    public Optional<AnswerRecord> findAnswerBySessionItemId(Long sessionItemId) {
        String sql = "SELECT * FROM answer_records WHERE session_item_id = :sessionItemId";
        return support.namedJdbc()
            .query(sql, Map.of("sessionItemId", sessionItemId), support.rowMapper(AnswerRecord.class))
            .stream()
            .findFirst();
    }

    public List<AnswerRecord> listAnswerRecords(Long sessionId) {
        String sql = "SELECT * FROM answer_records WHERE session_id = :sessionId ORDER BY id ASC";
        return support.namedJdbc().query(sql, Map.of("sessionId", sessionId), support.rowMapper(AnswerRecord.class));
    }

    public List<Map<String, Object>> pageSessions(Long studentId, long offset, long limit) {
        String sql = """
            SELECT *
            FROM quiz_sessions
            WHERE student_id = :studentId
            ORDER BY started_at DESC, id DESC
            LIMIT :offset, :limit
            """;
        return support.namedJdbc().queryForList(sql, Map.of("studentId", studentId, "offset", offset, "limit", limit));
    }

    public long countSessions(Long studentId) {
        Long result = support.namedJdbc().queryForObject(
            "SELECT COUNT(*) FROM quiz_sessions WHERE student_id = :studentId",
            Map.of("studentId", studentId),
            Long.class
        );
        return result == null ? 0 : result;
    }

    public Map<String, Object> findLatestCompletedSession(Long studentId) {
        String sql = """
            SELECT *
            FROM quiz_sessions
            WHERE student_id = :studentId AND status = 'COMPLETED'
            ORDER BY finished_at DESC, id DESC
            LIMIT 1
            """;
        List<Map<String, Object>> rows = support.namedJdbc().queryForList(sql, Map.of("studentId", studentId));
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertRatingHistory(RatingHistory ratingHistory) {
        String sql = """
            INSERT INTO rating_history(student_id, session_id, rating_before, rating_after, rating_delta, reason, created_at)
            VALUES(:studentId, :sessionId, :ratingBefore, :ratingAfter, :ratingDelta, :reason, :createdAt)
            """;
        support.namedJdbc().update(sql, Map.of(
            "studentId", ratingHistory.getStudentId(),
            "sessionId", ratingHistory.getSessionId(),
            "ratingBefore", ratingHistory.getRatingBefore(),
            "ratingAfter", ratingHistory.getRatingAfter(),
            "ratingDelta", ratingHistory.getRatingDelta(),
            "reason", ratingHistory.getReason(),
            "createdAt", support.timestamp(ratingHistory.getCreatedAt())
        ));
    }

    public List<RatingHistory> listRatingHistory(Long studentId, long limit) {
        String sql = """
            SELECT *
            FROM rating_history
            WHERE student_id = :studentId
            ORDER BY created_at DESC, id DESC
            LIMIT :limit
            """;
        return support.namedJdbc().query(sql, Map.of("studentId", studentId, "limit", limit), support.rowMapper(RatingHistory.class));
    }

    public List<Map<String, Object>> listRecentSessions(Long studentId, long limit) {
        String sql = """
            SELECT *
            FROM quiz_sessions
            WHERE student_id = :studentId
            ORDER BY started_at DESC, id DESC
            LIMIT :limit
            """;
        return support.namedJdbc().queryForList(sql, Map.of("studentId", studentId, "limit", limit));
    }

    public List<Map<String, Object>> listChapterAccuracy(Long studentId) {
        String sql = """
            SELECT q.chapter_code AS chapterCode,
                   COUNT(*) AS totalCount,
                   SUM(CASE WHEN ar.is_correct = 1 THEN 1 ELSE 0 END) AS correctCount,
                   AVG(ar.used_seconds) AS avgUsedSeconds
            FROM answer_records ar
            JOIN quiz_session_items qsi ON qsi.id = ar.session_item_id
            JOIN questions q ON q.id = qsi.question_id
            WHERE ar.student_id = :studentId
            GROUP BY q.chapter_code
            ORDER BY correctCount / COUNT(*) ASC, totalCount DESC
            """;
        return support.namedJdbc().queryForList(sql, Map.of("studentId", studentId));
    }
}
