package service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import dto.MemberDTO;

/** DB에 접근하기 전에 끝나는 입력값 검증만 확인합니다. */
class AuthServiceValidationTest {

    private final AuthService service = new AuthService();

    private MemberDTO validMember() {
        MemberDTO member = new MemberDTO();
        member.setLoginId("reader_01");
        member.setPassword("password123");
        member.setNickname("독서광");
        member.setEmail("reader@example.com");
        return member;
    }

    private void assertMessage(String expected, Runnable action) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, action::run);
        assertEquals(expected, e.getMessage());
    }

    @Test
    @DisplayName("로그인: 아이디나 비밀번호가 비어 있으면 거부")
    void loginRequiresCredentials() {
        assertMessage("아이디와 비밀번호를 입력해 주세요.", () -> service.login(null, "pw"));
        assertMessage("아이디와 비밀번호를 입력해 주세요.", () -> service.login("reader", " "));
    }

    @Test
    @DisplayName("회원가입: 회원 정보가 없으면 거부")
    void signupNull() {
        assertMessage("회원 정보를 입력해 주세요.", () -> service.signup(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "한글아이디", "has space", "bad-dash"})
    @DisplayName("회원가입: 아이디는 영문·숫자·밑줄 4~50자")
    void signupInvalidLoginId(String loginId) {
        MemberDTO member = validMember();
        member.setLoginId(loginId);
        assertMessage("아이디는 영문, 숫자, 밑줄 4~50자로 입력해 주세요.", () -> service.signup(member));
    }

    @Test
    @DisplayName("회원가입: 비밀번호 8~100자")
    void signupInvalidPassword() {
        MemberDTO shortPw = validMember();
        shortPw.setPassword("1234567");
        assertMessage("비밀번호는 8~100자로 입력해 주세요.", () -> service.signup(shortPw));

        MemberDTO longPw = validMember();
        longPw.setPassword("a".repeat(101));
        assertMessage("비밀번호는 8~100자로 입력해 주세요.", () -> service.signup(longPw));
    }

    @Test
    @DisplayName("회원가입: 닉네임 1~30자, 이메일 형식")
    void signupInvalidNicknameAndEmail() {
        MemberDTO nickname = validMember();
        nickname.setNickname("가".repeat(31));
        assertMessage("닉네임은 1~30자로 입력해 주세요.", () -> service.signup(nickname));

        MemberDTO email = validMember();
        email.setEmail("not-an-email");
        assertMessage("올바른 이메일을 입력해 주세요.", () -> service.signup(email));
    }

    @Test
    @DisplayName("아이디 중복확인: 형식이 틀리면 DB 조회 전에 거부")
    void isLoginIdAvailableValidation() {
        assertMessage("아이디는 영문, 숫자, 밑줄 4~50자로 입력해 주세요.", () -> service.isLoginIdAvailable("ab"));
    }

    @Test
    @DisplayName("회원정보 수정: 닉네임·이메일 검증")
    void updateProfileValidation() {
        assertMessage("닉네임은 1~30자로 입력해 주세요.", () -> service.updateProfile(1, " ", "a@b.co"));
        assertMessage("올바른 이메일을 입력해 주세요.", () -> service.updateProfile(1, "닉네임", "a@b"));
        assertMessage("닉네임은 1~30자로 입력해 주세요.", () -> service.isNicknameAvailable(null, 1));
        assertMessage("올바른 이메일을 입력해 주세요.", () -> service.isEmailAvailable("a b@c.com", 1));
    }

    @Test
    @DisplayName("비밀번호 변경: 현재 비밀번호 필수, 새 비밀번호 8~100자")
    void changePasswordValidation() {
        assertMessage("현재 비밀번호를 입력해 주세요.", () -> service.changePassword(1, "", "newPassword1"));
        assertMessage("새 비밀번호는 8~100자로 입력해 주세요.", () -> service.changePassword(1, "current", "short"));
    }

    @Test
    @DisplayName("작가 소개는 1000자 이하")
    void selfIntroLength() {
        assertMessage("작가 소개는 1000자 이하로 입력해 주세요.", () -> service.updateSelfIntro(1, "가".repeat(1001)));
    }
}
