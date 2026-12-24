package ru.mediaportal;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class MediaPortalApplicationTests {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MockMvc mvc;

    @Test
    void appliesAllMigrationsAndCreatesContentTablesOnPostgres() {
        List<String> appliedVersions = jdbc.queryForList("""
                SELECT version FROM flyway_schema_history
                WHERE success = true AND version IS NOT NULL
                ORDER BY installed_rank
                """, String.class);
        assertThat(appliedVersions).containsSubsequence("1", "2", "3", "4");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE success = false", Long.class))
                .isZero();

        assertThat(jdbc.queryForList("""
                SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'
                """, String.class))
                .contains("articles", "videos", "podcasts", "podcast_episodes", "flyway_schema_history");
    }

    @Test
    void preservesExistingDurationsWhenUpgradingToV4() {
        var migrations = Flyway.configure()
                .dataSource(jdbc.getDataSource())
                .schemas("duration_migration_test");
        migrations.target("3").load().migrate();

        jdbc.update("""
                INSERT INTO duration_migration_test.videos (id, title, url, duration_seconds)
                VALUES (1, 'Existing video', 'https://example.com/video.mp4', 120)
                """);
        jdbc.update("INSERT INTO duration_migration_test.podcasts (id, title) VALUES (2, 'Existing podcast')");
        jdbc.update("""
                INSERT INTO duration_migration_test.podcast_episodes
                    (id, podcast_id, episode_number, title, audio_url, duration_seconds)
                VALUES (3, 2, 1, 'Existing episode', 'https://example.com/episode.mp3', 60)
                """);

        migrations.target("4").load().migrate();

        assertThat(jdbc.queryForObject("""
                SELECT duration_seconds FROM duration_migration_test.videos WHERE id = 1
                """, BigDecimal.class)).isEqualByComparingTo("120");
        assertThat(jdbc.queryForObject("""
                SELECT duration_seconds FROM duration_migration_test.podcast_episodes
                WHERE id = 3 AND podcast_id = 2 AND episode_number = 1
                """, BigDecimal.class)).isEqualByComparingTo("60");
    }

    @Test
    void exposesSwaggerUiAndDocumentsAllFifteenCrudOperations() throws Exception {
        var api = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());

        for (String resource : List.of("articles", "videos", "podcasts")) {
            String collection = "$.paths['/api/v1/" + resource + "']";
            String item = "$.paths['/api/v1/" + resource + "/{id}']";
            api.andExpect(jsonPath(collection + ".get").exists())
                    .andExpect(jsonPath(collection + ".post.responses['201']").exists())
                    .andExpect(jsonPath(item + ".get").exists())
                    .andExpect(jsonPath(item + ".put").exists())
                    .andExpect(jsonPath(item + ".delete.responses['204']").exists());
        }

        for (String schema : List.of("VideoRequest", "VideoResponse", "PodcastEpisodeRequest", "PodcastEpisodeResponse")) {
            api.andExpect(jsonPath("$.components.schemas." + schema + ".properties.durationSec.type").value("number"));
        }
        api.andExpect(jsonPath("$.components.schemas.PodcastEpisodeRequest.properties.number.type").value("integer"))
                .andExpect(jsonPath("$.components.schemas.PodcastEpisodeResponse.properties.number.type").value("integer"));

        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void documentsProblemResponsesForInvalidRequestsAndMissingResources() throws Exception {
        var api = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());

        for (String resource : List.of("articles", "videos", "podcasts")) {
            String collection = "$.paths['/api/v1/" + resource + "']";
            String item = "$.paths['/api/v1/" + resource + "/{id}']";
            String responseRef = "#/components/responses/";

            api.andExpect(jsonPath(collection + ".get.responses['400']").doesNotExist())
                    .andExpect(jsonPath(collection + ".get.responses['404']").doesNotExist())
                    .andExpect(jsonPath(collection + ".post.responses['400']['$ref']").value(responseRef + "InvalidRequestBody"))
                    .andExpect(jsonPath(collection + ".post.responses['404']").doesNotExist())
                    .andExpect(jsonPath(item + ".put.responses['400']['$ref']").value(responseRef + "InvalidResourceUpdate"));

            for (String method : List.of("get", "delete")) {
                api.andExpect(jsonPath(item + "." + method + ".responses['400']['$ref']")
                        .value(responseRef + "InvalidResourceId"));
            }
            for (String method : List.of("get", "put", "delete")) {
                api.andExpect(jsonPath(item + "." + method + ".responses['404']['$ref']")
                        .value(responseRef + "ResourceNotFound"));
            }
        }

        String responses = "$.components.responses.";
        String problemContent = ".content['application/problem+json']";
        String invalidUpdate = responses + "InvalidResourceUpdate" + problemContent;
        api.andExpect(jsonPath(invalidUpdate + ".schema['$ref']").value("#/components/schemas/ApiProblem"))
                .andExpect(jsonPath(invalidUpdate + ".examples.invalidField.value.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath(invalidUpdate + ".examples.invalidField.value.errors[0].field").value("durationSec"))
                .andExpect(jsonPath(invalidUpdate + ".examples.invalidJson.value.code").value("INVALID_JSON"))
                .andExpect(jsonPath(invalidUpdate + ".examples.invalidIdType.value.code").value("HTTP_400"))
                .andExpect(jsonPath(responses + "ResourceNotFound" + problemContent
                        + ".examples.missingResource.value.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.components.schemas.ApiProblem.properties.errors.items.properties.message.type")
                        .value("string"));
    }
}
