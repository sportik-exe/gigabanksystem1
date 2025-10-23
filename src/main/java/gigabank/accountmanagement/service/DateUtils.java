package gigabank.accountmanagement.service;

import java.time.LocalDateTime;
import java.time.YearMonth;

public class DateUtils {

    public static LocalDateTime getMonthStart(YearMonth month) {
        return month.atDay(1).atStartOfDay();
    }

    public static LocalDateTime getMonthEnd() {
        return YearMonth.now()
                .atDay(1)
                .atStartOfDay();
    }
}
