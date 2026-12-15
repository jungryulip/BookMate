package support;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

import org.testcontainers.oracle.OracleContainer;

import util.DBInit;
import util.DBUtil;

/**
 * 통합 테스트 전용 Oracle.
 *
 * - JVM당 한 번 gvenzl/oracle-free 컨테이너를 띄우고, db/schema.sql과 db/*.csv를 그대로 적재합니다.
 * - DBUtil이 읽을 .env를 임시 폴더에 만들어 bookmate.env.dir로 지정하므로
 *   프로젝트 루트의 실제 .env(개발 DB)는 읽지도, 건드리지도 않습니다.
 * - DBUtil이 컨테이너가 아닌 다른 DB에 붙으면 데이터를 넣기 전에 즉시 중단합니다.
 */
public final class OracleTestDatabase {

    private static final String IMAGE = "gvenzl/oracle-free:23-slim-faststart";
    private static OracleContainer container;

    private OracleTestDatabase() {
    }

    public static synchronized void start() {
        if (container != null) return;
        try {
            OracleContainer oracle = new OracleContainer(IMAGE)
                    .withUsername("bookmate_test")
                    .withPassword("Test" + UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "1");
            oracle.start();

            Path envDir = Files.createTempDirectory("bookmate-it-env");
            Files.writeString(envDir.resolve(".env"),
                    "DB_URL=" + oracle.getJdbcUrl() + "\n"
                            + "DB_USER=" + oracle.getUsername() + "\n"
                            + "DB_PASSWORD=" + oracle.getPassword() + "\n");
            envDir.resolve(".env").toFile().deleteOnExit();
            envDir.toFile().deleteOnExit();
            System.setProperty("bookmate.env.dir", envDir.toString());

            try (Connection pooled = DBUtil.getConnection()) {
                String url = pooled.getMetaData().getURL();
                String user = pooled.getMetaData().getUserName();
                if (!url.equals(oracle.getJdbcUrl()) || !user.equalsIgnoreCase(oracle.getUsername())) {
                    oracle.stop();
                    throw new IllegalStateException("DBUtil이 테스트 컨테이너가 아닌 DB(" + url
                            + ")를 가리킵니다. DB_URL 시스템 환경변수가 설정돼 있는지 확인하세요.");
                }
            }

            try (Connection connection = DriverManager.getConnection(
                    oracle.getJdbcUrl(), oracle.getUsername(), oracle.getPassword())) {
                DBInit.initialize(connection);
            }
            container = oracle;
        } catch (RuntimeException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException("통합 테스트용 Oracle을 준비하지 못했습니다.", exception);
        }
    }

    public static long queryLong(String sql, Object... params) {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) statement.setObject(i + 1, params[i]);
            try (ResultSet rs = statement.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public static String queryString(String sql, Object... params) {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) statement.setObject(i + 1, params[i]);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public static int update(String sql, Object... params) {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) statement.setObject(i + 1, params[i]);
            return statement.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
