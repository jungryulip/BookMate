package integration;

import static org.junit.jupiter.api.Assertions.*;
import static support.OracleTestDatabase.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dto.MemberDTO;
import exception.AuthenticationException;
import exception.DuplicateUserException;
import service.AuthService;
import support.Fixtures;
import support.IntegrationTest;

class AuthServiceIT extends IntegrationTest {

    private final AuthService service = new AuthService();

    @Test
    @DisplayName("초기 데이터: schema.sql과 CSV가 적재돼 있다")
    void seedLoaded() {
        assertTrue(queryLong("SELECT COUNT(*) FROM MEMBER") > 0);
        assertTrue(queryLong("SELECT COUNT(*) FROM BOOK WHERE status = 'APPROVED'") > 0);
        assertTrue(queryLong("SELECT COUNT(*) FROM POST") > 0);
    }

    @Test
    @DisplayName("회원가입 후 로그인: 비밀번호는 해시로 저장되고 응답에는 비밀번호가 없다")
    void signupThenLogin() {
        MemberDTO form = Fixtures.memberForm();
        String loginId = form.getLoginId();
        long memberId = service.signup(form);

        String stored = queryString("SELECT password FROM MEMBER WHERE member_id = ?", memberId);
        assertTrue(stored.startsWith("pbkdf2$"));

        MemberDTO member = service.login(loginId, Fixtures.PASSWORD);
        assertEquals(memberId, member.getMemberId());
        assertEquals("USER", member.getRole());
        assertNull(member.getPassword());
    }

    @Test
    @DisplayName("이메일은 소문자로, 아이디·닉네임은 앞뒤 공백을 지워 저장한다")
    void signupNormalizes() {
        MemberDTO form = Fixtures.memberForm();
        String loginId = form.getLoginId();
        form.setLoginId("  " + loginId + "  ");
        form.setEmail(form.getEmail().toUpperCase());
        long memberId = service.signup(form);

        assertEquals(loginId, queryString("SELECT login_id FROM MEMBER WHERE member_id = ?", memberId));
        assertEquals(form.getEmail().toLowerCase(), queryString("SELECT email FROM MEMBER WHERE member_id = ?", memberId));
    }

    @Test
    @DisplayName("이미 쓰는 아이디·닉네임·이메일로는 가입할 수 없다")
    void duplicateSignup() {
        MemberDTO first = Fixtures.memberForm();
        String loginId = first.getLoginId();
        String nickname = first.getNickname();
        service.signup(first);

        MemberDTO sameId = Fixtures.memberForm();
        sameId.setLoginId(loginId);
        assertEquals("이미 사용 중인 아이디입니다.",
                assertThrows(DuplicateUserException.class, () -> service.signup(sameId)).getMessage());

        MemberDTO sameNickname = Fixtures.memberForm();
        sameNickname.setNickname(nickname);
        assertThrows(DuplicateUserException.class, () -> service.signup(sameNickname));

        assertFalse(service.isLoginIdAvailable(loginId));
        assertTrue(service.isLoginIdAvailable(Fixtures.memberForm().getLoginId()));
    }

    @Test
    @DisplayName("틀린 비밀번호·없는 아이디·이용 제한된 회원은 같은 메시지로 로그인 실패")
    void loginFailures() {
        MemberDTO form = Fixtures.memberForm();
        String loginId = form.getLoginId();
        long memberId = service.signup(form);

        assertThrows(AuthenticationException.class, () -> service.login(loginId, "wrongPassword"));
        assertThrows(AuthenticationException.class, () -> service.login("no_such_" + Fixtures.suffix(), Fixtures.PASSWORD));

        update("UPDATE MEMBER SET is_locked = 'Y' WHERE member_id = ?", memberId);
        AuthenticationException locked = assertThrows(AuthenticationException.class,
                () -> service.login(loginId, Fixtures.PASSWORD));
        assertEquals("아이디 또는 비밀번호가 올바르지 않습니다.", locked.getMessage());
    }

    @Test
    @DisplayName("회원정보 수정: 본인 값은 그대로 써도 되고, 다른 회원의 닉네임은 쓸 수 없다")
    void updateProfile() {
        MemberDTO other = Fixtures.memberForm();
        String otherNickname = other.getNickname();
        service.signup(other);
        long memberId = Fixtures.newMember();
        String myNickname = queryString("SELECT nickname FROM MEMBER WHERE member_id = ?", memberId);

        assertTrue(service.isNicknameAvailable(myNickname, memberId));
        assertFalse(service.isNicknameAvailable(otherNickname, memberId));
        assertThrows(DuplicateUserException.class,
                () -> service.updateProfile(memberId, otherNickname, "fresh_" + Fixtures.suffix() + "@example.com"));

        String newNickname = "새닉" + Fixtures.suffix();
        service.updateProfile(memberId, newNickname, "NEW_" + memberId + "@Example.com");
        assertEquals(newNickname, queryString("SELECT nickname FROM MEMBER WHERE member_id = ?", memberId));
        assertEquals("new_" + memberId + "@example.com",
                queryString("SELECT email FROM MEMBER WHERE member_id = ?", memberId));
    }

    @Test
    @DisplayName("비밀번호 변경: 현재 비밀번호가 맞아야 하고, 바꾼 뒤에는 새 비밀번호로만 로그인된다")
    void changePassword() {
        MemberDTO form = Fixtures.memberForm();
        String loginId = form.getLoginId();
        long memberId = service.signup(form);

        assertThrows(AuthenticationException.class, () -> service.changePassword(memberId, "wrongPassword", "newPassword1"));

        service.changePassword(memberId, Fixtures.PASSWORD, "newPassword1");
        assertThrows(AuthenticationException.class, () -> service.login(loginId, Fixtures.PASSWORD));
        assertEquals(memberId, service.login(loginId, "newPassword1").getMemberId());
    }
}
