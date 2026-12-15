package service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** DB에 접근하기 전에 끝나는 ISBN 정규화와 입력값 검증만 확인합니다. */
class BookRequestServiceTest {

    private final BookRequestService service = new BookRequestService();

    @Test
    @DisplayName("하이픈·공백을 제거하고 올바른 ISBN-13을 돌려준다")
    void normalizeValidIsbn() {
        assertEquals("9780306406157", BookRequestService.normalizeIsbn("978-0-306-40615-7"));
        assertEquals("9788936434120", BookRequestService.normalizeIsbn(" 978 89 364 3412 0 "));
    }

    @Test
    @DisplayName("검증 숫자(마지막 자리)가 0인 경우도 통과한다")
    void checkDigitZero() {
        assertEquals("9788936434120", BookRequestService.normalizeIsbn("9788936434120"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"978030640615", "97803064061570", "ISBN-abc"})
    @DisplayName("13자리가 아니면 거부한다")
    void wrongLength(String isbn) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> BookRequestService.normalizeIsbn(isbn));
        assertEquals("ISBN-13 숫자 13자리를 입력해 주세요.", e.getMessage());
    }

    @Test
    @DisplayName("검증 숫자가 틀리면 거부한다")
    void wrongCheckDigit() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> BookRequestService.normalizeIsbn("9780306406158"));
        assertEquals("ISBN-13 검증 숫자가 올바르지 않습니다.", e.getMessage());
    }

    @Test
    @DisplayName("신청: 로그인하지 않으면 거부")
    void requestRequiresLogin() {
        assertThrows(IllegalArgumentException.class, () -> service.request(0, "9780306406157",
                "제목", "작가", "소설", "출판사", "2026-01-01", "설명", "https://img", "https://src"));
    }

    @Test
    @DisplayName("신청: 필수값이 비어 있거나 너무 길면 항목 이름을 담아 거부")
    void requestRequiredFields() {
        IllegalArgumentException blank = assertThrows(IllegalArgumentException.class, () -> service.request(1,
                "9780306406157", "  ", "작가", "소설", "출판사", "2026-01-01", "설명", "https://img", "https://src"));
        assertEquals("책 제목을(를) 입력해 주세요.", blank.getMessage());

        IllegalArgumentException tooLong = assertThrows(IllegalArgumentException.class, () -> service.request(1,
                "9780306406157", "제목", "가".repeat(101), "소설", "출판사", "2026-01-01", "설명", "https://img", "https://src"));
        assertEquals("작가명은(는) 100자 이하여야 합니다.", tooLong.getMessage());
    }

    @Test
    @DisplayName("신청: 날짜 형식이 아니면 거부")
    void requestInvalidDate() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> service.request(1,
                "9780306406157", "제목", "작가", "소설", "출판사", "2026/01/01", "설명", "https://img", "https://src"));
        assertEquals("올바른 출간일을 입력해 주세요.", e.getMessage());
    }

    @Test
    @DisplayName("검토: 신청·관리자 번호가 없거나 반려 사유가 비면 거부")
    void reviewValidation() {
        assertThrows(IllegalArgumentException.class, () -> service.review(0, 1, true, null));
        assertThrows(IllegalArgumentException.class, () -> service.review(1, 0, true, null));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.review(1, 1, false, "  "));
        assertEquals("반려 사유를 입력해 주세요.", e.getMessage());
    }
}
