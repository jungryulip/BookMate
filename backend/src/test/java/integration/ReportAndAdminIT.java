package integration;

import static org.junit.jupiter.api.Assertions.*;
import static support.OracleTestDatabase.*;

import java.util.NoSuchElementException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dto.MemberDTO;
import exception.AuthenticationException;
import service.AdminService;
import service.AuthService;
import service.PostCommentService;
import service.ReportService;
import support.Fixtures;
import support.IntegrationTest;

class ReportAndAdminIT extends IntegrationTest {

    private final ReportService reports = new ReportService();
    private final AdminService admin = new AdminService();

    @Test
    @DisplayName("신고: 본인 글은 신고 불가, 같은 대상은 한 번만, 관리자 목록에 보임")
    void createReport() {
        long writer = Fixtures.newMember();
        long reporter = Fixtures.newMember();
        long postId = Fixtures.newPost(writer);

        assertThrows(SecurityException.class, () -> reports.createReport(writer, "POST", postId, "SPAM", null));

        long reportId = reports.createReport(reporter, "POST", postId, "SPAM", "광고 글입니다.");
        assertThrows(IllegalStateException.class, () -> reports.createReport(reporter, "POST", postId, "ABUSE", null));

        assertTrue(reports.getReports("post", null).stream().anyMatch(r -> r.getReportId() == reportId));
        assertTrue(reports.getReports("COMMENT", null).stream().noneMatch(r -> r.getReportId() == reportId));
    }

    @Test
    @DisplayName("댓글 신고와 없는 대상 신고")
    void reportComment() {
        long postId = Fixtures.newPost(Fixtures.newMember());
        long commentWriter = Fixtures.newMember();
        long commentId = new PostCommentService().createComment(postId, commentWriter, "신고될 댓글");

        assertTrue(reports.createReport(Fixtures.newMember(), "COMMENT", commentId, "ABUSE", null) > 0);
        assertThrows(SecurityException.class, () -> reports.createReport(commentWriter, "COMMENT", commentId, "ABUSE", null));
        assertThrows(NoSuchElementException.class,
                () -> reports.createReport(commentWriter, "POST", 999_999_999L, "SPAM", null));
    }

    @Test
    @DisplayName("신고 처리: 처리 대기 → 승인, 이미 처리한 신고는 다시 처리할 수 없다")
    void processReport() {
        long postId = Fixtures.newPost(Fixtures.newMember());
        long reportId = reports.createReport(Fixtures.newMember(), "POST", postId, "INAPPROPRIATE", null);
        long adminId = Fixtures.adminId();

        reports.processReport(reportId, "APPROVED", adminId, "확인 후 조치");
        assertEquals("APPROVED", queryString("SELECT status FROM REPORT WHERE report_id = ?", reportId));
        assertEquals(adminId, queryLong("SELECT admin_id FROM REPORT WHERE report_id = ?", reportId));

        assertThrows(IllegalStateException.class, () -> reports.processReport(reportId, "REJECTED", adminId, null));
        assertThrows(NoSuchElementException.class, () -> reports.processReport(999_999_999L, "APPROVED", adminId, null));
    }

    @Test
    @DisplayName("이용 제한: 제한된 회원은 로그인할 수 없고, 해제하면 다시 로그인된다")
    void memberLock() {
        MemberDTO form = Fixtures.memberForm();
        String loginId = form.getLoginId();
        AuthService auth = new AuthService();
        long memberId = auth.signup(form);
        long adminId = Fixtures.adminId();

        admin.changeMemberLock(memberId, true, adminId);
        assertThrows(AuthenticationException.class, () -> auth.login(loginId, Fixtures.PASSWORD));
        assertTrue(admin.getMemberList().stream()
                .anyMatch(m -> m.getMemberId() == memberId && "Y".equals(m.getIsLocked())));

        admin.changeMemberLock(memberId, false, adminId);
        assertEquals(memberId, auth.login(loginId, Fixtures.PASSWORD).getMemberId());
    }

    @Test
    @DisplayName("관리자 계정과 없는 회원은 이용 제한할 수 없다")
    void lockRestrictions() {
        long adminId = Fixtures.adminId();
        assertThrows(IllegalArgumentException.class, () -> admin.changeMemberLock(adminId, true, adminId));
        assertThrows(NoSuchElementException.class, () -> admin.changeMemberLock(999_999_999L, true, adminId));
    }

    @Test
    @DisplayName("게시글 상단 고정·해제")
    void postPin() {
        long postId = Fixtures.newPost(Fixtures.newMember());

        admin.changePostPin(postId, true);
        assertEquals("Y", queryString("SELECT is_pinned FROM POST WHERE post_id = ?", postId));
        admin.changePostPin(postId, false);
        assertEquals("N", queryString("SELECT is_pinned FROM POST WHERE post_id = ?", postId));
        assertThrows(NoSuchElementException.class, () -> admin.changePostPin(999_999_999L, true));
    }

    @Test
    @DisplayName("관리자 댓글 삭제 후 관리자 댓글 목록에서 상태가 바뀐다")
    void adminDeletesComment() {
        long postId = Fixtures.newPost(Fixtures.newMember());
        long commentId = new PostCommentService().createComment(postId, Fixtures.newMember(), "관리자가 지울 댓글");

        admin.deleteCommentByAdmin(commentId);
        assertNotEquals("ACTIVE", queryString("SELECT status FROM POST_COMMENT WHERE comment_id = ?", commentId));
    }
}
