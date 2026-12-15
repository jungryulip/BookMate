package filter;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.PrintWriter;
import java.io.StringWriter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

class AdminAuthFilterTest {

    private final AdminAuthFilter filter = new AdminAuthFilter();
    private HttpServletRequest request;
    private HttpServletResponse response;
    private FilterChain chain;
    private StringWriter body;

    @BeforeEach
    void setUp() throws Exception {
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        chain = mock(FilterChain.class);
        body = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(body, true));
    }

    private void loginAs(String role) {
        HttpSession session = mock(HttpSession.class);
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("loginRole")).thenReturn(role);
    }

    private JsonObject json() {
        return JsonParser.parseString(body.toString()).getAsJsonObject();
    }

    @Test
    @DisplayName("세션이 없으면 401이고 다음 단계로 넘기지 않는다")
    void noSessionIsUnauthorized() throws Exception {
        when(request.getSession(false)).thenReturn(null);

        filter.doFilter(request, response, chain);

        verify(response).setStatus(401);
        verifyNoInteractions(chain);
        assertFalse(json().get("success").getAsBoolean());
        assertEquals("로그인이 필요한 기능입니다.", json().get("message").getAsString());
    }

    @Test
    @DisplayName("일반 회원은 403")
    void userIsForbidden() throws Exception {
        loginAs("USER");

        filter.doFilter(request, response, chain);

        verify(response).setStatus(403);
        verifyNoInteractions(chain);
        assertEquals("관리자만 이용할 수 있는 기능입니다.", json().get("message").getAsString());
    }

    @Test
    @DisplayName("세션은 있지만 권한 정보가 없으면 403")
    void missingRoleIsForbidden() throws Exception {
        loginAs(null);

        filter.doFilter(request, response, chain);

        verify(response).setStatus(403);
        verifyNoInteractions(chain);
    }

    @Test
    @DisplayName("관리자는 그대로 통과한다")
    void adminPasses() throws Exception {
        loginAs("ADMIN");

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).setStatus(anyInt());
        assertEquals("", body.toString());
    }
}
