package integration;

import static org.junit.jupiter.api.Assertions.*;
import static support.OracleTestDatabase.*;

import java.util.NoSuchElementException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dto.BookDTO;
import dto.BookPageDTO;
import service.BookRequestService;
import service.BookService;
import support.Fixtures;
import support.IntegrationTest;

class BookIT extends IntegrationTest {

    private final BookRequestService requests = new BookRequestService();
    private final BookService books = new BookService();

    private long request(long memberId, String isbn, String title) {
        return requests.request(memberId, isbn, title, "테스트 작가 " + Fixtures.suffix(), "소설", "테스트 출판사",
                "2026-03-01", "통합 테스트로 신청한 책", "https://example.com/cover.jpg", "https://example.com/book");
    }

    @Test
    @DisplayName("책 등록 신청 → 승인하면 BOOK에 APPROVED로 추가되고 책 상세로 조회된다")
    void requestAndApprove() {
        long memberId = Fixtures.newMember();
        String isbn = Fixtures.newIsbn();
        String title = "승인될 책 " + Fixtures.suffix();
        long requestId = request(memberId, isbn, title);

        assertTrue(requests.isbnExists(isbn));
        assertTrue(requests.findRequests().stream().anyMatch(r -> r.getRequestId() == requestId));

        requests.review(requestId, Fixtures.adminId(), true, null);
        assertEquals("APPROVED", queryString("SELECT status FROM BOOK_REQUEST WHERE request_id = ?", requestId));
        long bookId = queryLong("SELECT book_id FROM BOOK WHERE isbn = ?", isbn);
        BookDTO book = books.findBook(bookId);
        assertEquals(title, book.getTitle());
        assertEquals("APPROVED", book.getStatus());
    }

    @Test
    @DisplayName("반려하면 사유가 저장되고 BOOK에는 추가되지 않는다. 이미 처리한 신청은 다시 처리할 수 없다")
    void requestAndReject() {
        String isbn = Fixtures.newIsbn();
        long requestId = request(Fixtures.newMember(), isbn, "반려될 책");
        long adminId = Fixtures.adminId();

        requests.review(requestId, adminId, false, "  정보 부족  ");
        assertEquals("REJECTED", queryString("SELECT status FROM BOOK_REQUEST WHERE request_id = ?", requestId));
        assertEquals("정보 부족", queryString("SELECT reject_reason FROM BOOK_REQUEST WHERE request_id = ?", requestId));
        assertEquals(0, queryLong("SELECT COUNT(*) FROM BOOK WHERE isbn = ?", isbn));

        assertThrows(NoSuchElementException.class, () -> requests.review(requestId, adminId, true, null));
    }

    @Test
    @DisplayName("이미 신청했거나 등록된 ISBN은 다시 신청할 수 없다")
    void duplicateIsbn() {
        long memberId = Fixtures.newMember();
        String isbn = Fixtures.newIsbn();
        request(memberId, isbn, "첫 신청");

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> request(memberId, isbn, "중복 신청"));
        assertEquals("이미 등록되었거나 검토 중인 ISBN입니다.", e.getMessage());

        String registered = queryString("SELECT MIN(isbn) FROM BOOK WHERE isbn IS NOT NULL");
        if (registered != null && registered.length() == 13) {
            assertTrue(requests.isbnExists(registered));
        }
    }

    @Test
    @DisplayName("책 목록: 페이지 크기 12~100 보정, 다음 페이지 여부, 제목순 정렬")
    void findBooks() {
        BookPageDTO small = books.findBooks(null, null, null, "title", 1, 1);
        assertTrue(small.books().size() <= 12);
        assertEquals(small.totalCount() > 12, small.hasMore());
        assertEquals(small.hasMore() ? 2 : 1, small.nextPage());

        for (int i = 1; i < small.books().size(); i++) {
            assertTrue(small.books().get(i - 1).getTitle().compareTo(small.books().get(i).getTitle()) <= 0,
                    "제목순으로 정렬돼야 한다");
        }

        String keyword = small.books().get(0).getTitle();
        assertTrue(books.findBooks(keyword, null, null, null, 1, 12).books().stream()
                .anyMatch(b -> b.getTitle().equals(keyword)));
    }

    @Test
    @DisplayName("없는 책은 null")
    void missingBook() {
        assertNull(books.findBook(999_999_999L));
    }
}
