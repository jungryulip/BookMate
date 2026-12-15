package integration;

import static org.junit.jupiter.api.Assertions.*;
import static support.OracleTestDatabase.*;

import java.util.NoSuchElementException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dto.PostDTO;
import dto.PostPageDTO;
import service.PostService;
import support.Fixtures;
import support.IntegrationTest;

class PostServiceIT extends IntegrationTest {

    private final PostService service = new PostService();

    private PostDTO edit(long postId, String title) {
        PostDTO post = new PostDTO();
        post.setPostId(postId);
        post.setCategory("REVIEW");
        post.setGenre("판타지");
        post.setTitle(title);
        post.setContent("수정한 본문");
        return post;
    }

    @Test
    @DisplayName("게시글 등록 후 상세 조회 시 조회수가 1씩 오른다")
    void createAndViewCount() {
        long memberId = Fixtures.newMember();
        long postId = Fixtures.newPost(memberId);

        PostDTO first = service.getPostDetail(postId);
        assertEquals(memberId, first.getMemberId());
        assertEquals("FREE", first.getCategory());
        PostDTO second = service.getPostDetail(postId);
        assertEquals(first.getViewCount() + 1, second.getViewCount());
    }

    @Test
    @DisplayName("없는 게시글 상세는 null")
    void missingPost() {
        assertNull(service.getPostDetail(999_999_999L));
    }

    @Test
    @DisplayName("티어 게시글은 직접 등록할 수 없다")
    void tierCategoryRejected() {
        PostDTO post = new PostDTO();
        post.setMemberId(Fixtures.newMember());
        post.setCategory("TIER");
        post.setTitle("티어");
        post.setContent("본문");
        assertThrows(IllegalArgumentException.class, () -> service.createPost(post));
    }

    @Test
    @DisplayName("작성자만 수정할 수 있고, 다른 회원이 시도하면 거부된다")
    void updateOnlyByWriter() {
        long writer = Fixtures.newMember();
        long postId = Fixtures.newPost(writer);

        assertThrows(SecurityException.class, () -> service.updatePost(edit(postId, "남의 글 수정"), Fixtures.newMember()));
        assertTrue(service.updatePost(edit(postId, "  고친 제목  "), writer));

        PostDTO updated = service.getPostDetail(postId);
        assertEquals("고친 제목", updated.getTitle());
        assertEquals("REVIEW", updated.getCategory());
        assertEquals("판타지", updated.getGenre());
    }

    @Test
    @DisplayName("작성자가 삭제하면 더 이상 조회·수정되지 않는다")
    void deleteByWriter() {
        long writer = Fixtures.newMember();
        long postId = Fixtures.newPost(writer);

        assertThrows(SecurityException.class, () -> service.deletePostByWriter(postId, Fixtures.newMember()));
        assertTrue(service.deletePostByWriter(postId, writer));
        assertNull(service.getPostDetail(postId));
        assertThrows(NoSuchElementException.class, () -> service.updatePost(edit(postId, "삭제된 글"), writer));
    }

    @Test
    @DisplayName("작성자가 숨기면 상태가 바뀌고 공개 상세에서 보이지 않는다")
    void hideByWriter() {
        long writer = Fixtures.newMember();
        long postId = Fixtures.newPost(writer);

        assertTrue(service.hidePostByWriter(postId, writer));
        assertNotEquals("ACTIVE", queryString("SELECT status FROM POST WHERE post_id = ?", postId));
        assertNull(service.getPostDetail(postId));
    }

    @Test
    @DisplayName("관리자 삭제는 ADMIN 권한이 있어야 한다")
    void deleteByAdmin() {
        long postId = Fixtures.newPost(Fixtures.newMember());

        assertThrows(SecurityException.class, () -> service.deletePostByAdmin(postId, "USER"));
        assertTrue(service.deletePostByAdmin(postId, "ADMIN"));
        assertNull(service.getPostDetail(postId));
    }

    @Test
    @DisplayName("목록: 페이지 크기는 1~50으로 보정되고 키워드로 찾을 수 있다")
    void pageAndSearch() {
        long postId = Fixtures.newPost(Fixtures.newMember());
        String title = queryString("SELECT title FROM POST WHERE post_id = ?", postId);

        PostPageDTO page = service.getPostPage(null, null, null, "unknown-sort", 1, 500);
        assertEquals(50, page.pageSize());
        assertTrue(page.posts().size() <= 50);

        PostPageDTO found = service.getPostPage(null, null, title, "latest", 1, 10);
        assertTrue(found.posts().stream().anyMatch(p -> p.getPostId() == postId));
    }

    @Test
    @DisplayName("장르 '소설' 게시글을 등록하고 장르 필터로 찾을 수 있다. 목록에 없는 장르는 거부한다")
    void novelGenre() {
        PostDTO post = new PostDTO();
        post.setMemberId(Fixtures.newMember());
        post.setCategory("REVIEW");
        post.setGenre("소설");
        post.setTitle("소설 후기 " + Fixtures.suffix());
        post.setContent("소설 장르 게시글");
        long postId = service.createPost(post);

        assertEquals("소설", service.getPostDetail(postId).getGenre());
        PostPageDTO novels = service.getPostPage(null, "소설", null, "latest", 1, 50);
        assertTrue(novels.posts().stream().anyMatch(p -> p.getPostId() == postId));
        assertTrue(novels.posts().stream().allMatch(p -> "소설".equals(p.getGenre())));

        PostDTO unknown = new PostDTO();
        unknown.setMemberId(Fixtures.newMember());
        unknown.setCategory("REVIEW");
        unknown.setGenre("요리");
        unknown.setTitle("없는 장르");
        unknown.setContent("본문");
        assertThrows(IllegalArgumentException.class, () -> service.createPost(unknown));
    }
}
