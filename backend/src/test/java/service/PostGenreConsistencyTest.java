package service;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import util.ProjectPaths;

/**
 * 화면의 게시글 장르 목록과 서버가 허용하는 장르(PostService.POST_GENRES)가 같은지 검사합니다.
 * 한쪽에만 장르를 추가하면(예: 화면엔 있는데 서버가 거부) 이 테스트가 실패합니다.
 */
class PostGenreConsistencyTest {

    private static final Path FRONTEND = ProjectPaths.findProjectRoot().resolve("frontend/pages/post");

    /** 작성·수정 화면: <select id="genre"> 안의 option 값(빈 값 "선택 안 함" 제외). */
    private static List<String> selectOptions(String file) throws Exception {
        String html = Files.readString(FRONTEND.resolve(file));
        Matcher select = Pattern.compile("<select id=\"genre\">(.*?)</select>", Pattern.DOTALL).matcher(html);
        assertTrue(select.find(), file + "에 장르 선택지가 없습니다.");
        return values(Pattern.compile("<option value=\"([^\"]*)\"").matcher(select.group(1)));
    }

    /** 목록 화면: 장르 탭 버튼의 data-genre 값(빈 값 "전체" 제외). */
    private static List<String> listTabs() throws Exception {
        String html = Files.readString(FRONTEND.resolve("list.html"));
        Matcher tabs = Pattern.compile("<div class=\"post-genre-tabs[^\"]*\">(.*?)</div>", Pattern.DOTALL).matcher(html);
        assertTrue(tabs.find(), "list.html에 장르 탭이 없습니다.");
        return values(Pattern.compile("data-genre=\"([^\"]*)\"").matcher(tabs.group(1)));
    }

    private static List<String> values(Matcher matcher) {
        List<String> result = new ArrayList<>();
        while (matcher.find()) {
            if (!matcher.group(1).isEmpty()) result.add(matcher.group(1));
        }
        return result;
    }

    @ParameterizedTest(name = "{0}의 장르 선택지 = 서버 허용 장르")
    @ValueSource(strings = {"create.html", "update.html"})
    @DisplayName("작성·수정 화면의 장르 선택지가 서버 허용 장르와 같다(순서 포함)")
    void formOptionsMatchServer(String file) throws Exception {
        assertEquals(PostService.POST_GENRES, selectOptions(file));
    }

    @org.junit.jupiter.api.Test
    @DisplayName("게시글 목록의 장르 탭이 서버 허용 장르와 같다(순서 포함)")
    void listTabsMatchServer() throws Exception {
        assertEquals(PostService.POST_GENRES, listTabs());
    }

    @org.junit.jupiter.api.Test
    @DisplayName("소설 장르가 서버·화면 모두에 있고 맨 앞에 온다")
    void novelIsFirst() throws Exception {
        assertEquals("소설", PostService.POST_GENRES.get(0));
        assertEquals("소설", selectOptions("create.html").get(0));
        assertEquals("소설", listTabs().get(0));
    }
}
