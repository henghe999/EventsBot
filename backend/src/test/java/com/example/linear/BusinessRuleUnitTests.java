package com.example.linear;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.linear.common.ApiResponse;
import com.example.linear.common.ErrorCode;
import com.example.linear.common.GlobalExceptionHandler;
import com.example.linear.service.ImageProxyService;
import com.example.linear.service.QuizService;
import com.example.linear.util.AnswerNormalizer;
import com.example.linear.util.QuestionContentValidator;
import com.example.linear.util.TimeScoreUtil;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class BusinessRuleUnitTests {

    @Test
    void timeScoreUsesFullScoreDecayAndZeroPoint() {
        assertThat(TimeScoreUtil.calculateTimeScore(60, 60, 240)).isEqualByComparingTo("25");
        assertThat(TimeScoreUtil.calculateTimeScore(120, 60, 240)).isEqualByComparingTo("16.67");
        assertThat(TimeScoreUtil.calculateTimeScore(240, 60, 240)).isEqualByComparingTo("0.00");
        assertThat(TimeScoreUtil.calculateTimeScore(300, 60, 240)).isEqualByComparingTo("0");
    }

    @Test
    void answerNormalizerHandlesExactNumberAndVectorRules() {
        assertThat(AnswerNormalizer.matches(" 基 ", "基", "EXACT", null, new BigDecimal("0.001"))).isTrue();
        assertThat(AnswerNormalizer.matches("３.１４５", "3.14", "NUMBER", new BigDecimal("0.01"), new BigDecimal("0.001"))).isTrue();
        assertThat(AnswerNormalizer.matches("[ 1 , 0 ]", "[1,0]", "VECTOR", null, new BigDecimal("0.001"))).isTrue();
        assertThat(AnswerNormalizer.matches("3.2", "3.14", "NUMBER", new BigDecimal("0.01"), new BigDecimal("0.001"))).isFalse();
    }

    @Test
    void internalErrorsDoNotExposeImplementationMessages() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        ApiResponse<Void> response = handler.handleOther(new IllegalStateException("Failed to parse json"));

        assertThat(response.getCode()).isEqualTo(ErrorCode.INTERNAL_ERROR.getCode());
        assertThat(response.getMessage()).isEqualTo(ErrorCode.INTERNAL_ERROR.getMessage());
    }

    @Test
    void imageProxyOnlyAllowsKnownQuestionBankImageHosts() {
        assertThat(ImageProxyService.isAllowedRemoteImageUri(
            java.net.URI.create("https://mooc1.chaoxing.com/ananas/latex/p/373")
        )).isTrue();
        assertThat(ImageProxyService.isAllowedRemoteImageUri(
            java.net.URI.create("https://img-ph-mirror.nosdn.127.net/demo.png")
        )).isTrue();
        assertThat(ImageProxyService.isAllowedRemoteImageUri(
            java.net.URI.create("https://nos.netease.com/demo.png")
        )).isTrue();
        assertThat(ImageProxyService.stripQuestionBankImageNoise(
            "https://p.ananas.chaoxing.com/star3/origin/demo.png#pskt#&imgName=%u505A"
        )).isEqualTo("https://p.ananas.chaoxing.com/star3/origin/demo.png");
        assertThat(ImageProxyService.parseAndValidate(
            "https://p.ananas.chaoxing.com/star3/origin/demo.png#pskt#&imgName=%u505A"
        )).isEqualTo(java.net.URI.create("http://p.ananas.chaoxing.com/star3/origin/demo.png"));

        assertThat(ImageProxyService.isAllowedRemoteImageUri(
            java.net.URI.create("http://127.0.0.1:8080/internal.png")
        )).isFalse();
        assertThatThrownBy(() -> ImageProxyService.parseAndValidate("javascript:alert(1)"))
            .hasMessageContaining("图片地址不在允许范围内");
    }

    @Test
    void imageProxyDetectsImageBytesWhenContentTypeIsGeneric() {
        byte[] png = new byte[] {
            (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
        };

        assertThat(ImageProxyService.resolveImageContentType("application/octet-stream", png))
            .isEqualTo("image/png");
        assertThat(ImageProxyService.resolveImageContentType("image/svg+xml", "<svg></svg>".getBytes()))
            .isNull();
    }

    @Test
    void questionContentValidatorRejectsEmptyFormulaSpans() {
        assertThat(QuestionContentValidator.hasEmptyMathInline(
            "<p>值为<span class=\"math-inline math-inline-g6LMoI\"></span>的是</p>"
        )).isTrue();
        assertThat(QuestionContentValidator.hasEmptyMathInline(
            "<p>值为<span class=\"math-inline\">0</span>的是</p>"
        )).isFalse();

        assertThatThrownBy(() -> QuestionContentValidator.requireNoEmptyMathInline(
            "<span class=\"math-inline\">&nbsp;</span>",
            "stem"
        )).hasMessageContaining("stem 包含空公式");
    }

    @Test
    void quizRotationPrefersFreshQuestionsUntilPoolIsExhausted() {
        assertThat(QuizService.shouldSkipHistoricallyUsedQuestion(true, 1)).isTrue();
        assertThat(QuizService.shouldSkipHistoricallyUsedQuestion(true, null)).isFalse();
        assertThat(QuizService.shouldSkipHistoricallyUsedQuestion(false, 3)).isFalse();

        assertThat(QuizService.historicalUsagePenalty(null)).isZero();
        assertThat(QuizService.historicalUsagePenalty(2)).isGreaterThan(QuizService.historicalUsagePenalty(1));
    }
}
