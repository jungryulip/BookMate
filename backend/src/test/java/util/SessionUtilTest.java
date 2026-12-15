package util;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dto.MemberDTO;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

class SessionUtilTest {

    private MemberDTO member() {
        MemberDTO member = new MemberDTO();
        member.setMemberId(3L);
        member.setLoginId("reader01");
        member.setNickname("독서광");
        member.setRole("ADMIN");
        return member;
    }

    @Test
    @DisplayName("로그인 시 기존 세션을 무효화하고 새 세션에 회원 정보와 30분 만료를 저장한다")
    void startReplacesPreviousSession() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpSession previous = mock(HttpSession.class);
        HttpSession fresh = mock(HttpSession.class);
        when(request.getSession(false)).thenReturn(previous);
        when(request.getSession(true)).thenReturn(fresh);

        assertSame(fresh, SessionUtil.start(request, member()));

        verify(previous).invalidate();
        verify(fresh).setAttribute("loginMemberId", 3L);
        verify(fresh).setAttribute("loginId", "reader01");
        verify(fresh).setAttribute("loginNickname", "독서광");
        verify(fresh).setAttribute("loginRole", "ADMIN");
        verify(fresh).setMaxInactiveInterval(30 * 60);
    }

    @Test
    @DisplayName("세션이 없으면 회원번호·권한은 null")
    void noSession() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getSession(false)).thenReturn(null);

        assertNull(SessionUtil.memberId(request));
        assertNull(SessionUtil.getLoginMemberId(request));
        assertNull(SessionUtil.role(request));
        assertNull(SessionUtil.loginId((HttpSession) null));
    }

    @Test
    @DisplayName("회원번호는 Integer로 저장돼 있어도 Long으로 돌려준다")
    void memberIdFromSession() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpSession session = mock(HttpSession.class);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("loginMemberId")).thenReturn(5);
        when(session.getAttribute("loginRole")).thenReturn("USER");
        when(session.getAttribute("loginNickname")).thenReturn("책벌레");

        assertEquals(5L, SessionUtil.memberId(request));
        assertEquals("USER", SessionUtil.role(request));
        assertEquals("책벌레", SessionUtil.nickname(session));
    }

    @Test
    @DisplayName("회원번호 자리에 숫자가 아닌 값이 있으면 null")
    void nonNumericMemberId() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpSession session = mock(HttpSession.class);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("loginMemberId")).thenReturn("3");

        assertNull(SessionUtil.memberId(request));
    }
}
