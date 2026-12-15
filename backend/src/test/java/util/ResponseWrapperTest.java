package util;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import jakarta.servlet.http.HttpServletResponse;

class ResponseWrapperTest {

    private HttpServletResponse response;
    private StringWriter body;

    @BeforeEach
    void setUp() throws Exception {
        response = mock(HttpServletResponse.class);
        body = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(body));
    }

    private JsonObject json() {
        return JsonParser.parseString(body.toString()).getAsJsonObject();
    }

    @Test
    @DisplayName("success: 200, JSON/UTF-8, success=true와 데이터가 최상위에 들어간다")
    void success() throws Exception {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("memberId", 7);
        data.put("role", "USER");

        ResponseWrapper.success(response, data);

        verify(response).setStatus(200);
        verify(response).setContentType("application/json");
        verify(response).setCharacterEncoding("UTF-8");
        assertTrue(json().get("success").getAsBoolean());
        assertEquals(7, json().get("memberId").getAsInt());
        assertEquals("USER", json().get("role").getAsString());
    }

    @Test
    @DisplayName("success: 데이터가 null이어도 success=true만 내려간다")
    void successWithNullData() throws Exception {
        ResponseWrapper.success(response, 201, null);

        verify(response).setStatus(201);
        assertEquals(1, json().size());
        assertTrue(json().get("success").getAsBoolean());
    }

    @Test
    @DisplayName("successMessage: 메시지만 담는다")
    void successMessage() throws Exception {
        ResponseWrapper.successMessage(response, "로그인했습니다.");

        assertEquals("로그인했습니다.", json().get("message").getAsString());
    }

    @Test
    @DisplayName("fail: 상태 코드와 메시지, 메시지가 null이면 기본 문구")
    void fail() throws Exception {
        ResponseWrapper.fail(response, 401, null);

        verify(response).setStatus(401);
        assertFalse(json().get("success").getAsBoolean());
        assertEquals("요청을 처리하지 못했습니다.", json().get("message").getAsString());
    }
}
