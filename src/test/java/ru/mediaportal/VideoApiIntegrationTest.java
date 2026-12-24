package ru.mediaportal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class VideoApiIntegrationTest {

    private static final String VIDEOS = "/api/v1/videos";
    private static final String VIDEO_JSON = """
            {"title":"First video","url":"https://example.com/video.mp4","durationSec":120}
            """;
    private static final String UPDATED_JSON = """
            {"title":"Updated video","url":"https://example.com/updated.mp4","durationSec":240}
            """;

    @Autowired
    private MockMvc mvc;

    @Test
    void createsReadsUpdatesAndDeletesVideo() throws Exception {
        var created = mvc.perform(post(VIDEOS).contentType(MediaType.APPLICATION_JSON).content(VIDEO_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("First video"))
                .andExpect(jsonPath("$.url").value("https://example.com/video.mp4"))
                .andExpect(jsonPath("$.durationSec").value(120))
                .andReturn();
        String location = created.getResponse().getHeader(HttpHeaders.LOCATION);
        assertThat(location).isNotBlank();
        String path = URI.create(location).getPath();
        assertThat(path).matches(VIDEOS + "/[1-9][0-9]*");

        mvc.perform(get(VIDEOS)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem("First video")));
        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("First video"));

        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(UPDATED_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated video"));
        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated video"))
                .andExpect(jsonPath("$.url").value("https://example.com/updated.mp4"))
                .andExpect(jsonPath("$.durationSec").value(240));

        String invalidUpdate = UPDATED_JSON.replace("240", "0");
        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(invalidUpdate))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("durationSec"));
        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.durationSec").value(240));

        mvc.perform(delete(path)).andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get(path)).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(UPDATED_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mvc.perform(delete(path)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void rejectsBlankAndMissingFields() throws Exception {
        mvc.perform(post(VIDEOS).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":" ","url":""}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field", hasItems("title", "url", "durationSec")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-0.125"})
    void rejectsInvalidUrlAndNonPositiveDuration(String durationSec) throws Exception {
        String invalid = """
                {"title":"Invalid video","url":"ftp://example.com/video.mp4","durationSec":%s}
                """.formatted(durationSec);
        mvc.perform(post(VIDEOS).contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field", hasItems("url", "durationSec")));
    }

    @Test
    void preservesFractionalDurationOnCreateAndUpdate() throws Exception {
        String fractionalVideo = """
                {"title":"Fractional duration","url":"https://example.com/video.mp4","durationSec":120.125}
                """;

        var created = mvc.perform(post(VIDEOS).contentType(MediaType.APPLICATION_JSON).content(fractionalVideo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.durationSec").value(120.125))
                .andReturn();
        String location = created.getResponse().getHeader(HttpHeaders.LOCATION);
        assertThat(location).isNotBlank();
        String path = URI.create(location).getPath();

        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.durationSec").value(120.125));
        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Short clip","url":"https://example.com/video.mp4","durationSec":0.03125}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.durationSec").value(0.03125));
        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.durationSec").value(0.03125));

        mvc.perform(delete(path)).andExpect(status().isNoContent());
    }

    @Test
    void rejectsInvalidVideoId() throws Exception {
        mvc.perform(get(VIDEOS + "/0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("id"));
    }
}
