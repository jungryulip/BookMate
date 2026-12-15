package support;

import org.junit.jupiter.api.BeforeAll;
import org.testcontainers.junit.jupiter.Testcontainers;

/** 통합 테스트 공통 부모: Docker가 없으면 건너뛰고, 있으면 테스트용 Oracle을 준비합니다. */
@Testcontainers(disabledWithoutDocker = true)
public abstract class IntegrationTest {

    @BeforeAll
    static void startDatabase() {
        OracleTestDatabase.start();
    }

    /** 테스트끼리 데이터가 겹치지 않도록 붙이는 고유 접미사(영문·숫자). */
    protected static String unique() {
        return Long.toString(System.nanoTime(), 36);
    }
}
