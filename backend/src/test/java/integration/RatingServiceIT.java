package integration;

import static org.junit.jupiter.api.Assertions.*;

import java.util.NoSuchElementException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dto.RatingDTO;
import dto.RatingPageDTO;
import exception.DuplicateRatingException;
import service.RatingService;
import support.Fixtures;
import support.IntegrationTest;

class RatingServiceIT extends IntegrationTest {

    private final RatingService service = new RatingService();

    private RatingDTO rating(long bookId, int score, String comment) {
        RatingDTO rating = new RatingDTO();
        rating.setBookId(bookId);
        rating.setScore(score);
        rating.setCommentText(comment);
        return rating;
    }

    @Test
    @DisplayName("평점 등록 → 내 평점 조회 → 수정 → 삭제")
    void lifecycle() {
        long memberId = Fixtures.newMember();
        long bookId = Fixtures.approvedBookId();

        long ratingId = service.createRating(rating(bookId, 4, "  재밌어요  "), memberId);
        RatingDTO mine = service.findMyRating(bookId, memberId);
        assertEquals(ratingId, mine.getRatingId());
        assertEquals(4, mine.getScore());
        assertEquals("재밌어요", mine.getCommentText());

        RatingDTO edit = rating(bookId, 2, "   ");
        edit.setRatingId(ratingId);
        service.updateRating(edit, memberId);
        RatingDTO edited = service.findMyRating(bookId, memberId);
        assertEquals(2, edited.getScore());
        assertNull(edited.getCommentText(), "공백만 있는 한줄평은 비운다");

        service.deleteRating(ratingId, bookId, memberId);
        assertNull(service.findMyRating(bookId, memberId));
    }

    @Test
    @DisplayName("같은 책은 한 번만 평가할 수 있다")
    void duplicate() {
        long memberId = Fixtures.newMember();
        long bookId = Fixtures.approvedBookId();
        service.createRating(rating(bookId, 5, null), memberId);

        assertThrows(DuplicateRatingException.class, () -> service.createRating(rating(bookId, 3, null), memberId));
    }

    @Test
    @DisplayName("다른 회원의 평점은 수정·삭제할 수 없다")
    void onlyOwner() {
        long owner = Fixtures.newMember();
        long other = Fixtures.newMember();
        long bookId = Fixtures.approvedBookId();
        long ratingId = service.createRating(rating(bookId, 5, null), owner);

        RatingDTO edit = rating(bookId, 1, null);
        edit.setRatingId(ratingId);
        assertThrows(NoSuchElementException.class, () -> service.updateRating(edit, other));
        assertThrows(NoSuchElementException.class, () -> service.deleteRating(ratingId, bookId, other));
        assertEquals(5, service.findMyRating(bookId, owner).getScore());
    }

    @Test
    @DisplayName("없는 책에는 평점을 남길 수 없다")
    void unknownBook() {
        long memberId = Fixtures.newMember();
        assertThrows(NoSuchElementException.class, () -> service.createRating(rating(999_999_999L, 5, null), memberId));
        assertThrows(NoSuchElementException.class, () -> service.findPublicRatings(999_999_999L, 1, 10, null));
    }

    @Test
    @DisplayName("공개 평점 목록: 페이지 계산, 범위를 넘는 페이지는 마지막 페이지로, 별점 필터")
    void publicRatings() {
        long bookId = Fixtures.approvedBookId();
        for (int i = 0; i < 3; i++) service.createRating(rating(bookId, 5, "만점 " + i), Fixtures.newMember());

        RatingPageDTO first = service.findPublicRatings(bookId, 1, 2, null);
        assertTrue(first.getTotalCount() >= 3);
        assertEquals((first.getTotalCount() + 1) / 2, first.getTotalPages());
        assertTrue(first.getRatings().size() <= 2);

        RatingPageDTO beyond = service.findPublicRatings(bookId, 9_999, 2, null);
        assertEquals(beyond.getTotalPages(), beyond.getPage());

        RatingPageDTO fives = service.findPublicRatings(bookId, 1, 20, 5);
        assertTrue(fives.getTotalCount() >= 3);
        assertTrue(fives.getRatings().stream().allMatch(r -> r.getScore() == 5));
    }
}
