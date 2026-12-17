package com.example.linear.util;

import com.example.linear.common.BusinessException;
import com.example.linear.common.ErrorCode;
import java.util.regex.Pattern;

public final class QuestionContentValidator {

    private static final Pattern EMPTY_MATH_INLINE = Pattern.compile(
        "(?is)<span\\b(?=[^>]*\\bmath-inline\\b)[^>]*>(?:\\s|&nbsp;|&#160;|\\u00a0)*</span>"
    );

    private QuestionContentValidator() {
    }

    public static boolean hasEmptyMathInline(String html) {
        return html != null && EMPTY_MATH_INLINE.matcher(html).find();
    }

    public static void requireNoEmptyMathInline(String value, String fieldName) {
        if (hasEmptyMathInline(value)) {
            throw new BusinessException(
                ErrorCode.BAD_REQUEST,
                fieldName + " 包含空公式，请修正题库源文件后再导入"
            );
        }
    }
}
