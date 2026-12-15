package support;

import static support.OracleTestDatabase.queryLong;

import java.util.concurrent.ThreadLocalRandom;

import dto.MemberDTO;
import dto.PostDTO;
import service.AuthService;
import service.PostService;

/** 통합 테스트용 데이터 생성기. 매번 고유한 값으로 만들어 테스트끼리 영향을 주지 않습니다. */
public final class Fixtures {

    public static final String PASSWORD = "password123";

    private Fixtures() {
    }

    public static String suffix() {
        return Long.toString(System.nanoTime(), 36) + ThreadLocalRandom.current().nextInt(100);
    }

    public static MemberDTO memberForm() {
        String s = suffix();
        MemberDTO member = new MemberDTO();
        member.setLoginId("it_" + s);
        member.setPassword(PASSWORD);
        member.setNickname("테스터" + s);
        member.setEmail("it_" + s + "@example.com");
        return member;
    }

    /** 새 회원을 가입시키고 회원 번호를 돌려줍니다. */
    public static long newMember() {
        return new AuthService().signup(memberForm());
    }

    public static long adminId() {
        return queryLong("SELECT member_id FROM MEMBER WHERE login_id = 'admin'");
    }

    public static long approvedBookId() {
        return queryLong("SELECT MIN(book_id) FROM BOOK WHERE status = 'APPROVED'");
    }

    public static long newPost(long memberId) {
        PostDTO post = new PostDTO();
        post.setMemberId(memberId);
        post.setCategory("FREE");
        post.setTitle("통합 테스트 게시글 " + suffix());
        post.setContent("테스트 본문입니다.");
        return new PostService().createPost(post);
    }

    /** DB에 없는 올바른 ISBN-13(검증 숫자 포함). */
    public static String newIsbn() {
        while (true) {
            StringBuilder isbn = new StringBuilder("979");
            for (int i = 0; i < 9; i++) isbn.append(ThreadLocalRandom.current().nextInt(10));
            int sum = 0;
            for (int i = 0; i < 12; i++) sum += (isbn.charAt(i) - '0') * (i % 2 == 0 ? 1 : 3);
            isbn.append((10 - sum % 10) % 10);
            String value = isbn.toString();
            if (queryLong("SELECT COUNT(*) FROM BOOK WHERE isbn = ?", value) == 0
                    && queryLong("SELECT COUNT(*) FROM BOOK_REQUEST WHERE isbn = ?", value) == 0) {
                return value;
            }
        }
    }
}
