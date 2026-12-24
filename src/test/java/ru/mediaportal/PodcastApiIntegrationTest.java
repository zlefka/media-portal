package ru.mediaportal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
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
class PodcastApiIntegrationTest {

    private static final String PODCASTS = "/api/v1/podcasts";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void updatesMatchingEpisodesAndDeletesRemovedEpisodes() throws Exception {
        var created = mvc.perform(post(PODCASTS).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Java podcast","episodes":[
                  {"number":2,"title":"Second","audioUrl":"https://example.com/2.mp3","durationSec":120.125},
                  {"number":1,"title":"First","audioUrl":"https://example.com/1.mp3","durationSec":60}
                ]}
                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.episodes[0].number").value(1))
                .andExpect(jsonPath("$.episodes[1].durationSec").value(120.125))
                .andReturn();
        String location = created.getResponse().getHeader(HttpHeaders.LOCATION);
        assertThat(location).isNotBlank();
        String path = URI.create(location).getPath();
        long id = Long.parseLong(path.substring(path.lastIndexOf('/') + 1));
        mvc.perform(get(PODCASTS)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem("Java podcast")));
        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.episodes[1].durationSec").value(120.125));
        Long existingEpisodeId = jdbc.queryForObject(
                "SELECT id FROM podcast_episodes WHERE podcast_id = ? AND episode_number = 2", Long.class, id);

        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Invalid update","episodes":[
                  {"number":2,"title":"Duplicate","audioUrl":"https://example.com/2.mp3","durationSec":120},
                  {"number":2,"title":"Duplicate","audioUrl":"https://example.com/3.mp3","durationSec":180}
                ]}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("episodes[1].number"));
        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Java podcast"))
                .andExpect(jsonPath("$.episodes.length()").value(2));

        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"New season","episodes":[
                  {"number":3,"title":"Third","audioUrl":"https://example.com/3.mp3","durationSec":180},
                  {"number":2,"title":"Updated second","audioUrl":"https://example.com/2.mp3","durationSec":150.03125}
                ]}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.episodes[0].number").value(2))
                .andExpect(jsonPath("$.episodes[0].title").value("Updated second"))
                .andExpect(jsonPath("$.episodes[0].durationSec").value(150.03125))
                .andExpect(jsonPath("$.episodes[1].number").value(3));
        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.episodes[0].durationSec").value(150.03125));

        assertThat(jdbc.queryForList(
                "SELECT episode_number FROM podcast_episodes WHERE podcast_id = ? ORDER BY episode_number",
                Integer.class, id)).containsExactly(2, 3);
        assertThat(jdbc.queryForObject(
                "SELECT id FROM podcast_episodes WHERE podcast_id = ? AND episode_number = 2", Long.class, id))
                .isEqualTo(existingEpisodeId);

        mvc.perform(delete(path)).andExpect(status().isNoContent());
        mvc.perform(get(path)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Missing podcast","episodes":[]}
                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        mvc.perform(delete(path)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM podcast_episodes WHERE podcast_id = ?", Long.class, id))
                .isZero();
    }

    @Test
    void checksNestedEpisodeFields() throws Exception {
        mvc.perform(post(PODCASTS).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Invalid podcast","episodes":[
                  {"number":1,"title":"Episode","audioUrl":"ftp://example.com/audio.mp3","durationSec":-0.125}
                ]}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field", hasItems("episodes[0].audioUrl", "episodes[0].durationSec")));
    }

    @Test
    void rejectsFractionalEpisodeNumberOnCreateAndUpdate() throws Exception {
        String fractionalEpisode = """
                {"title":"Fractional episode","episodes":[
                  {"number":1.5,"title":"Episode","audioUrl":"https://example.com/episode.mp3","durationSec":60.5}
                ]}
                """;

        mvc.perform(post(PODCASTS).contentType(MediaType.APPLICATION_JSON).content(fractionalEpisode))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INVALID_JSON"));

        var created = mvc.perform(post(PODCASTS).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Original podcast","episodes":[]}
                """))
                .andExpect(status().isCreated())
                .andReturn();
        String location = created.getResponse().getHeader(HttpHeaders.LOCATION);
        assertThat(location).isNotBlank();
        String path = URI.create(location).getPath();

        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(fractionalEpisode))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_JSON"));
        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Original podcast"))
                .andExpect(jsonPath("$.episodes").isEmpty());

        mvc.perform(delete(path)).andExpect(status().isNoContent());
    }

    @Test
    void acceptsEmptyEpisodeListAndClearsExistingEpisodes() throws Exception {
        var created = mvc.perform(post(PODCASTS).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Empty podcast","episodes":[]}
                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.episodes").isEmpty())
                .andReturn();
        String location = created.getResponse().getHeader(HttpHeaders.LOCATION);
        assertThat(location).isNotBlank();
        String path = URI.create(location).getPath();
        long id = Long.parseLong(path.substring(path.lastIndexOf('/') + 1));

        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"One episode","episodes":[
                  {"number":1,"title":"First","audioUrl":"https://example.com/1.mp3","durationSec":60}
                ]}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.episodes.length()").value(1));
        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Empty again","episodes":[]}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.episodes").isEmpty());
        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.episodes").isEmpty());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM podcast_episodes WHERE podcast_id = ?", Long.class, id))
                .isZero();
        mvc.perform(delete(path)).andExpect(status().isNoContent());
    }

    @Test
    void rejectsMissingTitleOrEpisodeListAndNullEpisodeEntries() throws Exception {
        mvc.perform(post(PODCASTS).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":" "}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItems("title", "episodes")));
        mvc.perform(post(PODCASTS).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Podcast","episodes":[null]}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void rejectsDuplicateNumbersWhenCreatingPodcast() throws Exception {
        mvc.perform(post(PODCASTS).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"Duplicate numbers","episodes":[
                  {"number":1,"title":"First","audioUrl":"https://example.com/1.mp3","durationSec":60},
                  {"number":1,"title":"Duplicate","audioUrl":"https://example.com/2.mp3","durationSec":120}
                ]}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("episodes[1].number"));
    }
}
