package com.example.linear.mapper;

import com.example.linear.entity.Question;
import com.example.linear.entity.QuestionAnswerKey;
import com.example.linear.entity.QuestionImportBatch;
import com.example.linear.entity.QuestionOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class QuestionMapper {

    private final BaseMapperSupport support;

    public Long insertImportBatch(QuestionImportBatch batch) {
        String sql = """
            INSERT INTO question_import_batches(file_name, created_by, success_count, failed_count, failed_detail, created_at)
            VALUES(:fileName, :createdBy, :successCount, :failedCount, :failedDetail, :createdAt)
            """;
        Map<String, Object> params = support.newParams();
        params.put("fileName", batch.getFileName());
        params.put("createdBy", batch.getCreatedBy());
        params.put("successCount", batch.getSuccessCount());
        params.put("failedCount", batch.getFailedCount());
        params.put("failedDetail", batch.getFailedDetail());
        params.put("createdAt", support.timestamp(batch.getCreatedAt()));
        return support.insertAndReturnId(sql, params);
    }

    public void updateImportBatch(Long batchId, int successCount, int failedCount, String failedDetail) {
        String sql = """
            UPDATE question_import_batches
            SET success_count = :successCount, failed_count = :failedCount, failed_detail = :failedDetail
            WHERE id = :id
            """;
        Map<String, Object> params = support.newParams();
        params.put("successCount", successCount);
        params.put("failedCount", failedCount);
        params.put("failedDetail", failedDetail);
        params.put("id", batchId);
        support.namedJdbc().update(sql, params);
    }

    public Optional<QuestionImportBatch> findImportBatchById(Long batchId) {
        String sql = "SELECT * FROM question_import_batches WHERE id = :id";
        return support.namedJdbc()
            .query(sql, Map.of("id", batchId), support.rowMapper(QuestionImportBatch.class))
            .stream()
            .findFirst();
    }

    public Long insertQuestion(Question question) {
        String sql = """
            INSERT INTO questions(question_type, chapter_code, stem, difficulty_level, difficulty_theta, difficulty_weight,
                                  status, created_by, import_batch_id, created_at, updated_at)
            VALUES(:questionType, :chapterCode, :stem, :difficultyLevel, :difficultyTheta, :difficultyWeight,
                   :status, :createdBy, :importBatchId, :createdAt, :updatedAt)
            """;
        Map<String, Object> params = support.newParams();
        params.put("questionType", question.getQuestionType());
        params.put("chapterCode", question.getChapterCode());
        params.put("stem", question.getStem());
        params.put("difficultyLevel", question.getDifficultyLevel());
        params.put("difficultyTheta", question.getDifficultyTheta());
        params.put("difficultyWeight", question.getDifficultyWeight());
        params.put("status", question.getStatus());
        params.put("createdBy", question.getCreatedBy());
        params.put("importBatchId", question.getImportBatchId());
        params.put("createdAt", support.timestamp(question.getCreatedAt()));
        params.put("updatedAt", support.timestamp(question.getUpdatedAt()));
        return support.insertAndReturnId(sql, params);
    }

    public void insertOptions(Long questionId, List<QuestionOption> options) {
        String sql = """
            INSERT INTO question_options(question_id, option_key, option_text, sort_order)
            VALUES(:questionId, :optionKey, :optionText, :sortOrder)
            """;
        for (QuestionOption option : options) {
            support.namedJdbc().update(sql, Map.of(
                "questionId", questionId,
                "optionKey", option.getOptionKey(),
                "optionText", option.getOptionText(),
                "sortOrder", option.getSortOrder()
            ));
        }
    }

    public void insertAnswerKeys(Long questionId, List<QuestionAnswerKey> answerKeys) {
        String sql = """
            INSERT INTO question_answer_keys(question_id, answer_value, answer_type, tolerance, is_primary)
            VALUES(:questionId, :answerValue, :answerType, :tolerance, :isPrimary)
            """;
        for (QuestionAnswerKey answerKey : answerKeys) {
            Map<String, Object> params = new HashMap<>();
            params.put("questionId", questionId);
            params.put("answerValue", answerKey.getAnswerValue());
            params.put("answerType", answerKey.getAnswerType());
            params.put("tolerance", answerKey.getTolerance());
            params.put("isPrimary", answerKey.getIsPrimary());
            support.namedJdbc().update(sql, params);
        }
    }

    public List<Map<String, Object>> pageQuestions(String questionType,
                                                   String chapter,
                                                   Integer difficulty,
                                                   Integer status,
                                                   long offset,
                                                   long limit) {
        StringBuilder sql = new StringBuilder("""
            SELECT q.id, q.question_type AS questionType, q.chapter_code AS chapterCode, q.stem,
                   q.difficulty_level AS difficultyLevel, q.difficulty_theta AS difficultyTheta,
                   q.difficulty_weight AS difficultyWeight, q.status, q.created_at AS createdAt,
                   q.import_batch_id AS importBatchId, u.username AS creatorUsername
            FROM questions q
            LEFT JOIN users u ON u.id = q.created_by
            WHERE 1 = 1
            """);
        Map<String, Object> params = support.newParams();
        if (questionType != null && !questionType.isBlank()) {
            sql.append(" AND q.question_type = :questionType");
            params.put("questionType", questionType);
        }
        if (chapter != null && !chapter.isBlank()) {
            sql.append(" AND q.chapter_code = :chapter");
            params.put("chapter", chapter);
        }
        if (difficulty != null) {
            sql.append(" AND q.difficulty_level = :difficulty");
            params.put("difficulty", difficulty);
        }
        if (status != null) {
            sql.append(" AND q.status = :status");
            params.put("status", status);
        }
        sql.append(" ORDER BY q.id DESC LIMIT :offset, :limit");
        params.put("offset", offset);
        params.put("limit", limit);
        return support.namedJdbc().queryForList(sql.toString(), params);
    }

    public long countQuestions(String questionType, String chapter, Integer difficulty, Integer status) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM questions q WHERE 1 = 1");
        Map<String, Object> params = support.newParams();
        if (questionType != null && !questionType.isBlank()) {
            sql.append(" AND q.question_type = :questionType");
            params.put("questionType", questionType);
        }
        if (chapter != null && !chapter.isBlank()) {
            sql.append(" AND q.chapter_code = :chapter");
            params.put("chapter", chapter);
        }
        if (difficulty != null) {
            sql.append(" AND q.difficulty_level = :difficulty");
            params.put("difficulty", difficulty);
        }
        if (status != null) {
            sql.append(" AND q.status = :status");
            params.put("status", status);
        }
        Long result = support.namedJdbc().queryForObject(sql.toString(), params, Long.class);
        return result == null ? 0 : result;
    }

    public void updateStatus(Long questionId, Integer status, Long updatedBy) {
        String sql = "UPDATE questions SET status = :status, created_by = created_by, updated_at = NOW() WHERE id = :id";
        support.namedJdbc().update(sql, Map.of("status", status, "id", questionId, "updatedBy", updatedBy));
    }

    public Optional<Question> findById(Long questionId) {
        String sql = "SELECT * FROM questions WHERE id = :id";
        return support.namedJdbc()
            .query(sql, Map.of("id", questionId), support.rowMapper(Question.class))
            .stream()
            .findFirst();
    }

    public List<Question> findActiveQuestions() {
        String sql = "SELECT * FROM questions WHERE status = 1 ORDER BY id ASC";
        return support.namedJdbc().query(sql, Map.of(), support.rowMapper(Question.class));
    }

    public List<QuestionOption> findOptionsByQuestionId(Long questionId) {
        String sql = "SELECT * FROM question_options WHERE question_id = :questionId ORDER BY sort_order ASC, id ASC";
        return support.namedJdbc().query(sql, Map.of("questionId", questionId), support.rowMapper(QuestionOption.class));
    }

    public List<QuestionOption> findOptionsByQuestionIds(List<Long> questionIds) {
        if (questionIds.isEmpty()) {
            return new ArrayList<>();
        }
        String sql = """
            SELECT *
            FROM question_options
            WHERE question_id IN (:questionIds)
            ORDER BY question_id ASC, sort_order ASC, id ASC
            """;
        return support.namedJdbc().query(sql, Map.of("questionIds", questionIds), support.rowMapper(QuestionOption.class));
    }

    public List<QuestionAnswerKey> findAnswerKeysByQuestionId(Long questionId) {
        String sql = "SELECT * FROM question_answer_keys WHERE question_id = :questionId ORDER BY is_primary DESC, id ASC";
        return support.namedJdbc().query(sql, Map.of("questionId", questionId), support.rowMapper(QuestionAnswerKey.class));
    }

    public List<QuestionAnswerKey> findAnswerKeysByQuestionIds(List<Long> questionIds) {
        if (questionIds.isEmpty()) {
            return new ArrayList<>();
        }
        String sql = """
            SELECT *
            FROM question_answer_keys
            WHERE question_id IN (:questionIds)
            ORDER BY question_id ASC, is_primary DESC, id ASC
            """;
        return support.namedJdbc().query(sql, Map.of("questionIds", questionIds), support.rowMapper(QuestionAnswerKey.class));
    }

    public boolean existsDuplicate(String questionType, String chapterCode, String stem, String primaryAnswer) {
        String sql = """
            SELECT COUNT(*)
            FROM questions q
            JOIN question_answer_keys ak ON ak.question_id = q.id AND ak.is_primary = 1
            WHERE q.question_type = :questionType
              AND q.chapter_code = :chapterCode
              AND q.stem = :stem
              AND ak.answer_value = :answerValue
            """;
        Long count = support.namedJdbc().queryForObject(sql, Map.of(
            "questionType", questionType,
            "chapterCode", chapterCode,
            "stem", stem,
            "answerValue", primaryAnswer
        ), Long.class);
        return count != null && count > 0;
    }

    public List<Map<String, Object>> findQuestionSummaries(List<Long> questionIds) {
        if (questionIds.isEmpty()) {
            return new ArrayList<>();
        }
        String sql = """
            SELECT id, question_type AS questionType, chapter_code AS chapterCode, stem,
                   difficulty_level AS difficultyLevel, difficulty_theta AS difficultyTheta,
                   difficulty_weight AS difficultyWeight, status
            FROM questions
            WHERE id IN (:ids)
            """;
        return support.namedJdbc().queryForList(sql, Map.of("ids", questionIds));
    }
}
