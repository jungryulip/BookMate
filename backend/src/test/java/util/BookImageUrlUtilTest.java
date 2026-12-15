package util;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class BookImageUrlUtilTest {

    private static final String KYOBO = "https://contents.kyobobook.co.kr/sih/fit-in/458x0/pdt/9791190090018.jpg";
    private static final String ALADIN = "https://image.aladin.co.kr/product/1/2/cover500/8901234567_1.jpg";

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("비어 있는 URL은 모든 변환에서 null")
    void blankUrlsBecomeNull(String url) {
        assertNull(BookImageUrlUtil.normalize(url));
        assertNull(BookImageUrlUtil.thumbnail(url));
        assertNull(BookImageUrlUtil.detail(url));
    }

    @Test
    @DisplayName("앞뒤 공백과 /bookmate 접두어를 제거한다")
    void normalizeStripsContextPath() {
        assertEquals("/assets/img/cover.png", BookImageUrlUtil.normalize("  /bookmate/assets/img/cover.png "));
        assertEquals("/assets/img/cover.png", BookImageUrlUtil.normalize("/assets/img/cover.png"));
    }

    @Test
    @DisplayName("교보 이미지는 썸네일 160px, 상세 600px로 바뀐다")
    void kyoboSizes() {
        assertTrue(BookImageUrlUtil.thumbnail(KYOBO).contains("/fit-in/160x0/"));
        assertTrue(BookImageUrlUtil.compactThumbnail(KYOBO).contains("/fit-in/160x0/"));
        assertTrue(BookImageUrlUtil.detail(KYOBO).contains("/fit-in/600x0/"));
    }

    @Test
    @DisplayName("알라딘 이미지는 썸네일 coversum, 상세 cover500으로 바뀐다")
    void aladinSizes() {
        assertTrue(BookImageUrlUtil.thumbnail(ALADIN).contains("/coversum/"));
        assertTrue(BookImageUrlUtil.detail(ALADIN.replace("cover500", "coversum")).contains("/cover500/"));
    }

    @Test
    @DisplayName("규칙에 해당하지 않는 URL은 그대로 둔다")
    void otherUrlsUnchanged() {
        String url = "https://example.com/cover.jpg";
        assertEquals(url, BookImageUrlUtil.thumbnail(url));
        assertEquals(url, BookImageUrlUtil.detail(url));
    }
}
