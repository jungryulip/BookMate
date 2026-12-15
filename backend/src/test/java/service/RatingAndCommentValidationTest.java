package service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dto.RatingDTO;

/** 평점·댓글 서비스에서 DB에 접근하기 전에 끝나는 입력값 검증만 확인합니다. */
class RatingAndCommentValidationTest {

    private final RatingService ratingService = new RatingService();
    private final PostCommentService commentService = new PostCommentService();

    private RatingDTO rating(long bookId, int score, String comment) {
        RatingDTO rating = new RatingDTO();
        rating.setBookId(bookId);
        rating.setScore(score);
        rating.setCommentText(comment);
        return rating;
    }

    private void assertMessage(String expected, Runnable action) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, action::run);
        assertEquals(expected, e.getMessage());
    }

    @Test
    @DisplayName("평점 등록: 로그인·평점 정보·책 번호 필수")
    void ratingRequiredValues() {
        assertMessage("로그인 회원 정보가 올바르지 않습니다.", () -> ratingService.createRating(rating(1, 5, null), 0));
        assertMessage("평점 정보가 없습니다.", () -> ratingService.createRating(null, 1));
        assertMessage("올바른 책 번호가 필요합니다.", () -> ratingService.createRating(rating(0, 5, null), 1));
    }

    @Test
    @DisplayName("평점 등록: 별점은 1~5, 한줄평은 500자 이하")
    void ratingRange() {
        assertMessage("평점은 1점부터 5점까지 입력해 주세요.", () -> ratingService.createRating(rating(1, 0, null), 1));
        assertMessage("평점은 1점부터 5점까지 입력해 주세요.", () -> ratingService.createRating(rating(1, 6, null), 1));
        assertMessage("한줄평은 500자 이하로 입력해 주세요.",
                () -> ratingService.createRating(rating(1, 4, "가".repeat(501)), 1));
    }

    @Test
    @DisplayName("공개 평점 목록: 페이지·페이지 크기·별점 필터 검증")
    void publicRatingPaging() {
        assertMessage("올바른 책 번호가 필요합니다.", () -> ratingService.findPublicRatings(0, 1, 10, null));
        assertMessage("페이지 번호는 1 이상이어야 합니다.", () -> ratingService.findPublicRatings(1, 0, 10, null));
        assertMessage("페이지 크기는 1~20이어야 합니다.", () -> ratingService.findPublicRatings(1, 1, 21, null));
        assertMessage("별점은 1~5점이어야 합니다.", () -> ratingService.findPublicRatings(1, 1, 10, 6));
    }

    @Test
    @DisplayName("댓글: 게시글·회원 번호와 내용(1~1000자) 검증")
    void commentValidation() {
        assertMessage("올바르지 않은 게시글 번호입니다.", () -> commentService.getCommentList(0));
        assertMessage("로그인 회원 정보가 올바르지 않습니다.", () -> commentService.createComment(1, 0, "내용"));
        assertMessage("댓글 내용을 입력해주세요.", () -> commentService.createComment(1, 1, "   "));
        assertMessage("댓글은 1000자 이하로 입력해주세요.", () -> commentService.createComment(1, 1, "가".repeat(1001)));
    }
}
