package util;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PasswordUtilTest {

    @Test
    @DisplayName("해시는 pbkdf2$반복횟수$솔트$값 형식이고 원문을 포함하지 않는다")
    void hashFormat() {
        String hash = PasswordUtil.hash("secret123!");
        String[] parts = hash.split("\\$");

        assertEquals(4, parts.length);
        assertEquals("pbkdf2", parts[0]);
        assertEquals("120000", parts[1]);
        assertFalse(hash.contains("secret123!"));
    }

    @Test
    @DisplayName("같은 비밀번호라도 솔트가 달라 매번 다른 해시가 나온다")
    void hashIsSalted() {
        assertNotEquals(PasswordUtil.hash("samePassword"), PasswordUtil.hash("samePassword"));
    }

    @Test
    @DisplayName("맞는 비밀번호는 통과하고 틀린 비밀번호는 거부한다")
    void matches() {
        String hash = PasswordUtil.hash("correct-horse");

        assertTrue(PasswordUtil.matches("correct-horse", hash));
        assertFalse(PasswordUtil.matches("wrong-horse", hash));
    }

    @Test
    @DisplayName("null·형식이 다른 저장값·깨진 Base64는 예외 없이 false")
    void matchesRejectsMalformedStoredValues() {
        assertFalse(PasswordUtil.matches("pw", null));
        assertFalse(PasswordUtil.matches("pw", "plain-text-password"));
        assertFalse(PasswordUtil.matches("pw", "pbkdf2$1000$onlyThreeParts"));
        assertFalse(PasswordUtil.matches("pw", "pbkdf2$1000$!!notbase64!!$AAAA"));
        assertFalse(PasswordUtil.matches("pw", "pbkdf2$notANumber$AAAA$AAAA"));
    }
}
