package com.example.linear.util;

import java.math.BigDecimal;
import java.util.Locale;

public final class AnswerNormalizer {

    private AnswerNormalizer() {
    }

    public static String normalizeText(String raw) {
        if (raw == null) {
            return "";
        }
        String normalized = fullWidthToHalfWidth(raw.trim());
        normalized = normalized.replaceAll("\\s+", " ");
        return normalized;
    }

    public static String normalizeForType(String raw, String answerType) {
        String normalized = normalizeText(raw);
        String type = answerType == null ? "EXACT" : answerType.toUpperCase(Locale.ROOT);
        return switch (type) {
            case "VECTOR", "MATRIX" -> normalized
                .replace("（", "(")
                .replace("）", ")")
                .replace("【", "[")
                .replace("】", "]")
                .replace("，", ",")
                .replaceAll("\\s*,\\s*", ",")
                .replaceAll("\\s*\\[\\s*", "[")
                .replaceAll("\\s*\\]\\s*", "]");
            case "NUMBER" -> {
                try {
                    yield new BigDecimal(normalized).stripTrailingZeros().toPlainString();
                } catch (Exception ex) {
                    yield normalized;
                }
            }
            default -> normalized.toLowerCase(Locale.ROOT);
        };
    }

    public static boolean matches(String submitted,
                                  String answerValue,
                                  String answerType,
                                  BigDecimal tolerance,
                                  BigDecimal defaultTolerance) {
        String type = answerType == null ? "EXACT" : answerType.toUpperCase(Locale.ROOT);
        if ("NUMBER".equals(type)) {
            try {
                BigDecimal actual = new BigDecimal(normalizeForType(submitted, type));
                BigDecimal expected = new BigDecimal(normalizeForType(answerValue, type));
                BigDecimal compareTolerance = tolerance != null ? tolerance : defaultTolerance;
                return actual.subtract(expected).abs().compareTo(compareTolerance) <= 0;
            } catch (Exception ex) {
                return false;
            }
        }
        return normalizeForType(submitted, type).equals(normalizeForType(answerValue, type));
    }

    private static String fullWidthToHalfWidth(String value) {
        StringBuilder builder = new StringBuilder(value.length());
        for (char current : value.toCharArray()) {
            if (current == 12288) {
                builder.append(' ');
            } else if (current >= 65281 && current <= 65374) {
                builder.append((char) (current - 65248));
            } else {
                builder.append(current);
            }
        }
        return builder.toString();
    }
}
