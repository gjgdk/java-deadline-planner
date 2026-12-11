package deadline;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import java.util.regex.Pattern;

record Task(int id, String title, LocalDate due, Priority priority, boolean completed) {
    private static final Pattern DATE_FORMAT = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

    Task {
        if (id < 1) {
            throw new IllegalArgumentException("과제 번호는 양수여야 합니다.");
        }
        title = validateTitle(title);
        Objects.requireNonNull(due);
        Objects.requireNonNull(priority);
        if (due.getYear() < 1 || due.getYear() > 9999) {
            throw new IllegalArgumentException("연도는 0001~9999 사이로 입력하세요.");
        }
    }

    static String validateTitle(String title) {
        String cleaned = title.strip();
        if (cleaned.isEmpty() || cleaned.codePointCount(0, cleaned.length()) > 100
                || cleaned.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("제목은 제어 문자를 제외한 1~100자로 입력하세요.");
        }
        return cleaned;
    }

    static LocalDate parseDueDate(String value) {
        try {
            if (DATE_FORMAT.matcher(value).matches()) {
                LocalDate date = LocalDate.parse(value);
                if (date.getYear() > 0) {
                    return date;
                }
            }
        } catch (DateTimeParseException ignored) {
            // Match the guidance for a malformed date and a nonexistent calendar date.
        }
        throw new IllegalArgumentException("실제 달력에 있는 날짜를 YYYY-MM-DD 형식으로 입력하세요.");
    }

    String status(LocalDate today) {
        if (completed) {
            return "완료";
        }
        return due.isBefore(today) ? "마감 지남" : "진행 중";
    }
}
