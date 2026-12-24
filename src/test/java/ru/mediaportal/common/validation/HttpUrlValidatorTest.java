package ru.mediaportal.common.validation;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class HttpUrlValidatorTest {

    private final HttpUrlValidator validator = new HttpUrlValidator();

    @ParameterizedTest
    @ValueSource(strings = {
            "https://example.com/video.mp4",
            "http://localhost:8080/audio.mp3",
            "HTTPS://example.com/resource",
            "https://example.com/video.mp4?quality=hd#t=10",
            "http://[::1]:8080/video.mp4"
    })
    void acceptsValidHttpAndHttpsUrls(String url) {
        assertThat(validator.isValid(url, null)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "ftp://example.com/video.mp4",
            "https://",
            "https://:80/video.mp4",
            "https://example.com:99999/video.mp4",
            "https://example.com/a b.mp4",
            "/video.mp4",
            "not-a-url"
    })
    void rejectsInvalidUrls(String url) {
        assertThat(validator.isValid(url, null)).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void leavesRequiredValueCheckToNotBlank(String url) {
        assertThat(validator.isValid(url, null)).isTrue();
    }
}
