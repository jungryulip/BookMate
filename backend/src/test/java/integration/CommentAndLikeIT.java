package integration;

import static org.junit.jupiter.api.Assertions.*;

import java.util.NoSuchElementException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import service.PostCommentService;
import service.PostLikeService;
import service.PostLikeService.LikeResult;
import support.Fixtures;
import support.IntegrationTest;

class CommentAndLikeIT extends IntegrationTest {

    private final PostCommentService comments = new PostCommentService();
    private final PostLikeService likes = new PostLikeService();

    @Test
    @DisplayName("댓글 등록 → 목록에 보임 → 작성자만 수정·삭제")
    void commentLifecycle() {
        long postId = Fixtures.newPost(Fixtures.newMember());
        long writer = Fixtures.newMember();
        long other = Fixtures.newMember();

        long commentId = comments.createComment(postId, writer, "  첫 댓글  ");
        assertTrue(comments.getCommentList(postId).stream()
                .anyMatch(c -> c.getCommentId() == commentId && "첫 댓글".equals(c.getContent())));

        assertThrows(SecurityException.class, () -> comments.updateComment(commentId, other, "남의 댓글"));
        comments.updateComment(commentId, writer, "고친 댓글");
        assertTrue(comments.getCommentList(postId).stream()
                .anyMatch(c -> c.getCommentId() == commentId && "고친 댓글".equals(c.getContent())));

        assertThrows(SecurityException.class, () -> comments.deleteComment(commentId, other));
        comments.deleteComment(commentId, writer);
        assertThrows(NoSuchElementException.class, () -> comments.updateComment(commentId, writer, "삭제 후 수정"));
    }

    @Test
    @DisplayName("없는 게시글에는 댓글을 달 수 없다")
    void commentOnMissingPost() {
        long memberId = Fixtures.newMember();
        assertThrows(NoSuchElementException.class, () -> comments.createComment(999_999_999L, memberId, "댓글"));
        assertThrows(NoSuchElementException.class, () -> comments.getCommentList(999_999_999L));
    }

    @Test
    @DisplayName("좋아요는 누를 때마다 등록·취소가 번갈아 되고 개수가 맞는다")
    void toggleLike() {
        long postId = Fixtures.newPost(Fixtures.newMember());
        long a = Fixtures.newMember();
        long b = Fixtures.newMember();

        assertEquals(new LikeResult(true, 1), likes.togglePostLike(postId, a));
        assertEquals(new LikeResult(true, 2), likes.togglePostLike(postId, b));
        assertTrue(likes.isPostLiked(postId, a));

        assertEquals(new LikeResult(false, 1), likes.togglePostLike(postId, a));
        assertFalse(likes.isPostLiked(postId, a));
        assertEquals(1, likes.getPostLikeCount(postId));
    }
}
