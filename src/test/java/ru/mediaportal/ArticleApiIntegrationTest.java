package ru.mediaportal;

import org.junit.jupiter.api.Test;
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
class ArticleApiIntegrationTest {

    private static final String ARTICLES = "/api/v1/articles";
    private static final String ARTICLE_JSON = """
            {"title":"First article","text":"Article text","author":"Author","publicationDate":"2026-12-22"}
            """;
    private static final String UPDATED_JSON = """
            {"title":"Updated article","text":"Updated text","author":"New author","publicationDate":"2026-12-23"}
            """;

    @Autowired
    private MockMvc mvc;

    @Test
    void createsReadsUpdatesAndDeletesArticle() throws Exception {
        var created = mvc.perform(post(ARTICLES).contentType(MediaType.APPLICATION_JSON).content(ARTICLE_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("First article"))
                .andExpect(jsonPath("$.text").value("Article text"))
                .andExpect(jsonPath("$.author").value("Author"))
                .andExpect(jsonPath("$.publicationDate").value("2026-12-22"))
                .andReturn();
        String location = created.getResponse().getHeader(HttpHeaders.LOCATION);
        assertThat(location).isNotBlank();
        String path = URI.create(location).getPath();
        assertThat(path).matches(ARTICLES + "/[1-9][0-9]*");

        mvc.perform(get(ARTICLES)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", hasItem("First article")));
        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("First article"));

        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(UPDATED_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated article"));
        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated article"))
                .andExpect(jsonPath("$.text").value("Updated text"))
                .andExpect(jsonPath("$.author").value("New author"))
                .andExpect(jsonPath("$.publicationDate").value("2026-12-23"));

        String invalidUpdate = UPDATED_JSON.replace("Updated article", " ");
        mvc.perform(put(path).contentType(MediaType.APPLICATION_JSON).content(invalidUpdate))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("title"));
        mvc.perform(get(path)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated article"));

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
    void rejectsBlankFieldsAndMissingDate() throws Exception {
        mvc.perform(post(ARTICLES).contentType(MediaType.APPLICATION_JSON).content("""
                {"title":" ","text":"","author":" "}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field", hasItems("title", "text", "author", "publicationDate")));
    }

    @Test
    void rejectsMalformedJsonAndImpossibleDate() throws Exception {
        mvc.perform(post(ARTICLES).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_JSON"));

        String invalidDate = ARTICLE_JSON.replace("2026-12-22", "2026-02-30");
        mvc.perform(post(ARTICLES).contentType(MediaType.APPLICATION_JSON).content(invalidDate))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_JSON"));
    }

    @Test
    void rejectsInvalidArticleIds() throws Exception {
        mvc.perform(get(ARTICLES + "/0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("id"));
        mvc.perform(get(ARTICLES + "/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }
}
