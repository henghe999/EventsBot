package com.example.linear.service;

import com.example.linear.common.BusinessException;
import com.example.linear.common.ErrorCode;
import com.example.linear.common.PageResponse;
import com.example.linear.entity.Question;
import com.example.linear.entity.QuestionAnswerKey;
import com.example.linear.entity.QuestionImportBatch;
import com.example.linear.entity.QuestionOption;
import com.example.linear.mapper.QuestionMapper;
import com.example.linear.util.JsonUtil;
import com.example.linear.util.QuestionContentValidator;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class QuestionService {

    private static final Set<String> CHAPTER_CODES = Set.of("DET", "MAT", "LES", "VEC", "EIG", "QUAD");
    private static final Set<String> QUESTION_TYPES = Set.of("CHOICE", "BLANK");
    private static final Set<String> ANSWER_TYPES = Set.of("EXACT", "NUMBER", "VECTOR", "MATRIX");

    private final QuestionMapper questionMapper;
    private final SystemConfigService systemConfigService;
    private volatile List<QuestionBundle> activeQuestionBundleCache;

    public Map<String, Object> importQuestions(MultipartFile file, Long operatorId) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "上传文件不能为空");
        }
        String filename = Optional.ofNullable(file.getOriginalFilename()).orElse("questions.xlsx");
        if (!filename.endsWith(".xlsx") && !filename.endsWith(".xls")) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "仅支持 Excel 文件");
        }
        QuestionImportBatch batch = new QuestionImportBatch();
        batch.setFileName(filename);
        batch.setCreatedBy(operatorId);
        batch.setSuccessCount(0);
        batch.setFailedCount(0);
        batch.setFailedDetail("");
        batch.setCreatedAt(LocalDateTime.now());
        Long batchId = questionMapper.insertImportBatch(batch);

        List<Map<String, Object>> failedRows = new ArrayList<>();
        int successCount = 0;
        try (InputStream inputStream = file.getInputStream(); Workbook workbook = WorkbookFactory.create(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null || sheet.getPhysicalNumberOfRows() < 2) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "Excel 至少包含表头和一行数据");
            }
            Map<String, Integer> headerIndex = buildHeaderIndex(sheet.getRow(0));
            validateHeaders(headerIndex);
            for (int rowIndex = 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null || isRowBlank(row)) {
                    continue;
                }
                try {
                    importRow(row, headerIndex, operatorId, batchId);
                    successCount++;
                } catch (BusinessException ex) {
                    failedRows.add(failureRow(rowIndex + 1, "row", ex.getMessage()));
                } catch (Exception ex) {
                    failedRows.add(failureRow(rowIndex + 1, "row", "解析失败: " + ex.getMessage()));
                }
            }
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "读取 Excel 失败");
        }

        String failedDetail = failedRows.stream()
            .map(item -> item.get("rowNo") + "|" + item.get("field") + "|" + item.get("message"))
            .reduce((left, right) -> left + "\n" + right)
            .orElse("");
        questionMapper.updateImportBatch(batchId, successCount, failedRows.size(), failedDetail);
        if (successCount > 0) {
            invalidateActiveQuestionCache();
        }

        Map<String, Object> data = new HashMap<>();
        data.put("batchId", batchId);
        data.put("successCount", successCount);
        data.put("failedRows", failedRows);
        return data;
    }

    public PageResponse<Map<String, Object>> pageQuestions(String questionType,
                                                           String chapter,
                                                           Integer difficulty,
                                                           Integer status,
                                                           long pageNo,
                                                           long pageSize) {
        long offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> records = questionMapper.pageQuestions(questionType, chapter, difficulty, status, offset, pageSize);
        return new PageResponse<>(records, pageNo, pageSize, questionMapper.countQuestions(questionType, chapter, difficulty, status));
    }

    public void updateQuestionStatus(Long questionId, Integer status, Long operatorId) {
        if (questionMapper.findById(questionId).isEmpty()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "题目不存在");
        }
        questionMapper.updateStatus(questionId, status, operatorId);
        invalidateActiveQuestionCache();
    }

    public Map<String, Object> getImportBatchDetail(Long batchId) {
        QuestionImportBatch batch = questionMapper.findImportBatchById(batchId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "导入批次不存在"));
        Map<String, Object> data = new HashMap<>();
        data.put("batch", batch);
        data.put("failedRows", parseFailedRows(batch.getFailedDetail()));
        return data;
    }

    public QuestionBundle loadQuestionBundle(Long questionId) {
        QuestionBundle cached = findCachedActiveQuestionBundle(questionId);
        if (cached != null) {
            return cached;
        }
        Question question = questionMapper.findById(questionId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "题目不存在"));
        return new QuestionBundle(
            question,
            questionMapper.findOptionsByQuestionId(questionId),
            questionMapper.findAnswerKeysByQuestionId(questionId)
        );
    }

    public List<QuestionBundle> loadActiveQuestionBundles() {
        List<QuestionBundle> cached = activeQuestionBundleCache;
        if (cached != null) {
            return cached;
        }
        synchronized (this) {
            cached = activeQuestionBundleCache;
            if (cached != null) {
                return cached;
            }
            activeQuestionBundleCache = List.copyOf(loadActiveQuestionBundlesFromDatabase());
            return activeQuestionBundleCache;
        }
    }

    public void invalidateActiveQuestionCache() {
        activeQuestionBundleCache = null;
    }

    private List<QuestionBundle> loadActiveQuestionBundlesFromDatabase() {
        List<Question> questions = questionMapper.findActiveQuestions();
        List<Long> questionIds = questions.stream().map(Question::getId).toList();
        Map<Long, List<QuestionOption>> optionsByQuestionId = questionMapper.findOptionsByQuestionIds(questionIds).stream()
            .collect(Collectors.groupingBy(QuestionOption::getQuestionId, LinkedHashMap::new, Collectors.toList()));
        Map<Long, List<QuestionAnswerKey>> answerKeysByQuestionId = questionMapper.findAnswerKeysByQuestionIds(questionIds).stream()
            .collect(Collectors.groupingBy(QuestionAnswerKey::getQuestionId, LinkedHashMap::new, Collectors.toList()));
        List<QuestionBundle> bundles = new ArrayList<>();
        for (Question question : questions) {
            bundles.add(new QuestionBundle(
                question,
                optionsByQuestionId.getOrDefault(question.getId(), List.of()),
                answerKeysByQuestionId.getOrDefault(question.getId(), List.of())
            ));
        }
        return bundles;
    }

    private QuestionBundle findCachedActiveQuestionBundle(Long questionId) {
        List<QuestionBundle> cached = activeQuestionBundleCache;
        if (cached == null) {
            return null;
        }
        for (QuestionBundle bundle : cached) {
            if (bundle.getQuestion().getId().equals(questionId)) {
                return bundle;
            }
        }
        return null;
    }

    public Map<String, Object> buildQuestionSnapshot(QuestionBundle bundle) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("questionId", bundle.getQuestion().getId());
        snapshot.put("questionType", bundle.getQuestion().getQuestionType());
        snapshot.put("chapterCode", bundle.getQuestion().getChapterCode());
        snapshot.put("difficultyLevel", bundle.getQuestion().getDifficultyLevel());
        snapshot.put("difficultyTheta", bundle.getQuestion().getDifficultyTheta());
        snapshot.put("difficultyWeight", bundle.getQuestion().getDifficultyWeight());
        snapshot.put("stem", bundle.getQuestion().getStem());
        List<Map<String, Object>> options = new ArrayList<>();
        for (QuestionOption option : bundle.getOptions()) {
            Map<String, Object> optionMap = new LinkedHashMap<>();
            optionMap.put("optionKey", option.getOptionKey());
            optionMap.put("optionText", option.getOptionText());
            options.add(optionMap);
        }
        snapshot.put("options", options);
        return snapshot;
    }

    public String buildSnapshotJson(QuestionBundle bundle) {
        return JsonUtil.toJson(buildQuestionSnapshot(bundle));
    }

    private void importRow(Row row, Map<String, Integer> headerIndex, Long operatorId, Long batchId) {
        String questionType = cellText(row, headerIndex, "question_type").toUpperCase(Locale.ROOT);
        if (!QUESTION_TYPES.contains(questionType)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "question_type 只能为 CHOICE 或 BLANK");
        }
        String chapterCode = cellText(row, headerIndex, "chapter_code").toUpperCase(Locale.ROOT);
        if (!CHAPTER_CODES.contains(chapterCode)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "chapter_code 非法");
        }
        String stem = cellText(row, headerIndex, "stem");
        if (stem.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "stem 不能为空");
        }
        QuestionContentValidator.requireNoEmptyMathInline(stem, "stem");
        int difficultyLevel = parseInt(cellText(row, headerIndex, "difficulty_level"), "difficulty_level");
        if (difficultyLevel < 1 || difficultyLevel > 5) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "difficulty_level 必须在 1 到 5 之间");
        }
        BigDecimal difficultyTheta = parseDecimal(cellText(row, headerIndex, "difficulty_theta"), "difficulty_theta");
        if (difficultyTheta.compareTo(BigDecimal.valueOf(-3)) < 0 || difficultyTheta.compareTo(BigDecimal.valueOf(3)) > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "difficulty_theta 必须在 -3.0 到 3.0 之间");
        }
        String answer = cellText(row, headerIndex, "answer");
        if (answer.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "answer 不能为空");
        }
        if (questionMapper.existsDuplicate(questionType, chapterCode, stem, answer)) {
            throw new BusinessException(ErrorCode.CONFLICT, "题目重复");
        }

        BigDecimal difficultyWeight = readOptionalDecimal(row, headerIndex, "difficulty_weight");
        if (difficultyWeight == null) {
            difficultyWeight = defaultDifficultyWeight(difficultyLevel);
        }

        LocalDateTime now = LocalDateTime.now();
        Question question = new Question();
        question.setQuestionType(questionType);
        question.setChapterCode(chapterCode);
        question.setStem(stem);
        question.setDifficultyLevel(difficultyLevel);
        question.setDifficultyTheta(difficultyTheta);
        question.setDifficultyWeight(difficultyWeight);
        question.setStatus(1);
        question.setCreatedBy(operatorId);
        question.setImportBatchId(batchId);
        question.setCreatedAt(now);
        question.setUpdatedAt(now);
        Long questionId = questionMapper.insertQuestion(question);

        if ("CHOICE".equals(questionType)) {
            importChoiceQuestion(row, headerIndex, questionId, answer);
        } else {
            importBlankQuestion(row, headerIndex, questionId, answer);
        }
    }

    private void importChoiceQuestion(Row row, Map<String, Integer> headerIndex, Long questionId, String answer) {
        List<QuestionOption> options = new ArrayList<>();
        for (int index = 0; index < 4; index++) {
            String key = String.valueOf((char) ('A' + index));
            String optionText = cellText(row, headerIndex, "option_" + key.toLowerCase(Locale.ROOT));
            if (optionText.isBlank()) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "选择题必须包含 A/B/C/D 四个选项");
            }
            QuestionContentValidator.requireNoEmptyMathInline(optionText, "option_" + key.toLowerCase(Locale.ROOT));
            QuestionOption option = new QuestionOption();
            option.setOptionKey(key);
            option.setOptionText(optionText);
            option.setSortOrder(index + 1);
            options.add(option);
        }
        String normalizedAnswer = answer.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("A", "B", "C", "D").contains(normalizedAnswer)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "选择题答案必须属于已有选项");
        }
        QuestionAnswerKey answerKey = new QuestionAnswerKey();
        answerKey.setAnswerValue(normalizedAnswer);
        answerKey.setAnswerType("EXACT");
        answerKey.setIsPrimary(1);
        questionMapper.insertOptions(questionId, options);
        questionMapper.insertAnswerKeys(questionId, List.of(answerKey));
    }

    private void importBlankQuestion(Row row, Map<String, Integer> headerIndex, Long questionId, String answer) {
        String answerType = readOptionalText(row, headerIndex, "answer_type");
        if (answerType == null || answerType.isBlank()) {
            answerType = "EXACT";
        }
        answerType = answerType.toUpperCase(Locale.ROOT);
        if (!ANSWER_TYPES.contains(answerType)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "answer_type 非法");
        }
        BigDecimal tolerance = readOptionalDecimal(row, headerIndex, "tolerance");
        if ("NUMBER".equals(answerType) && tolerance == null) {
            tolerance = systemConfigService.getDecimal("answer.defaultTolerance");
        }

        List<QuestionAnswerKey> answerKeys = new ArrayList<>();
        answerKeys.add(buildAnswerKey(answer, answerType, tolerance, 1));
        String answerAlt = readOptionalText(row, headerIndex, "answer_alt");
        if (answerAlt != null && !answerAlt.isBlank()) {
            String[] extraAnswers = answerAlt.split(";");
            for (String extra : extraAnswers) {
                String value = extra.trim();
                if (!value.isBlank()) {
                    answerKeys.add(buildAnswerKey(value, answerType, tolerance, 0));
                }
            }
        }
        questionMapper.insertAnswerKeys(questionId, answerKeys);
    }

    private QuestionAnswerKey buildAnswerKey(String answerValue, String answerType, BigDecimal tolerance, int primary) {
        QuestionAnswerKey answerKey = new QuestionAnswerKey();
        answerKey.setAnswerValue(answerValue.trim());
        answerKey.setAnswerType(answerType);
        answerKey.setTolerance(tolerance);
        answerKey.setIsPrimary(primary);
        return answerKey;
    }

    private List<Map<String, Object>> parseFailedRows(String failedDetail) {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (failedDetail == null || failedDetail.isBlank()) {
            return rows;
        }
        String[] lines = failedDetail.split("\\n");
        for (String line : lines) {
            String[] parts = line.split("\\|", 3);
            if (parts.length == 3) {
                rows.add(failureRow(Integer.parseInt(parts[0]), parts[1], parts[2]));
            }
        }
        return rows;
    }

    private Map<String, Object> failureRow(int rowNo, String field, String message) {
        Map<String, Object> item = new HashMap<>();
        item.put("rowNo", rowNo);
        item.put("field", field);
        item.put("message", message);
        return item;
    }

    private Map<String, Integer> buildHeaderIndex(Row headerRow) {
        Map<String, Integer> headerIndex = new HashMap<>();
        DataFormatter formatter = new DataFormatter();
        for (Cell cell : headerRow) {
            headerIndex.put(formatter.formatCellValue(cell).trim().toLowerCase(Locale.ROOT), cell.getColumnIndex());
        }
        return headerIndex;
    }

    private void validateHeaders(Map<String, Integer> headerIndex) {
        List<String> requiredHeaders = List.of(
            "question_type",
            "chapter_code",
            "stem",
            "answer",
            "difficulty_level",
            "difficulty_theta"
        );
        for (String header : requiredHeaders) {
            if (!headerIndex.containsKey(header)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "缺少表头: " + header);
            }
        }
    }

    private boolean isRowBlank(Row row) {
        DataFormatter formatter = new DataFormatter();
        for (Cell cell : row) {
            if (!formatter.formatCellValue(cell).trim().isBlank()) {
                return false;
            }
        }
        return true;
    }

    private String cellText(Row row, Map<String, Integer> headerIndex, String key) {
        String value = readOptionalText(row, headerIndex, key);
        return value == null ? "" : value.trim();
    }

    private String readOptionalText(Row row, Map<String, Integer> headerIndex, String key) {
        Integer columnIndex = headerIndex.get(key);
        if (columnIndex == null) {
            return null;
        }
        Cell cell = row.getCell(columnIndex);
        return cell == null ? null : new DataFormatter().formatCellValue(cell);
    }

    private int parseInt(String rawValue, String field) {
        try {
            return Integer.parseInt(rawValue.trim());
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, field + " 必须为整数");
        }
    }

    private BigDecimal parseDecimal(String rawValue, String field) {
        try {
            return new BigDecimal(rawValue.trim());
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, field + " 必须为数字");
        }
    }

    private BigDecimal readOptionalDecimal(Row row, Map<String, Integer> headerIndex, String key) {
        String value = readOptionalText(row, headerIndex, key);
        if (value == null || value.isBlank()) {
            return null;
        }
        return parseDecimal(value, key).setScale(3, RoundingMode.HALF_UP);
    }

    private BigDecimal defaultDifficultyWeight(int difficultyLevel) {
        return switch (difficultyLevel) {
            case 1 -> BigDecimal.valueOf(0.80);
            case 2 -> BigDecimal.valueOf(0.95);
            case 3 -> BigDecimal.valueOf(1.10);
            case 4 -> BigDecimal.valueOf(1.25);
            default -> BigDecimal.valueOf(1.40);
        };
    }
}
