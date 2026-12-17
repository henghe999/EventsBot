package com.example.linear.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class TimeScoreUtil {

    private TimeScoreUtil() {
    }

    public static BigDecimal calculateTimeScore(int usedSeconds, int fullTimeSeconds, int zeroTimeSeconds) {
        if (usedSeconds <= fullTimeSeconds) {
            return BigDecimal.valueOf(25);
        }
        if (usedSeconds > zeroTimeSeconds) {
            return BigDecimal.ZERO;
        }
        BigDecimal numerator = BigDecimal.valueOf(zeroTimeSeconds - usedSeconds).multiply(BigDecimal.valueOf(25));
        BigDecimal denominator = BigDecimal.valueOf(zeroTimeSeconds - fullTimeSeconds);
        return numerator.divide(denominator, 2, RoundingMode.HALF_UP);
    }
}
