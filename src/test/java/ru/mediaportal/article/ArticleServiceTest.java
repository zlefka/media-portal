package ru.mediaportal.article;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;
import ru.mediaportal.common.error.ResourceNotFoundException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArticleServiceTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 22);

    @Mock
    private ArticleRepository repository;

    @InjectMocks
    private ArticleService service;

    @Test
    void createsArticleAndMapsSavedEntityToResponse() {
        ArticleRequest request = new ArticleRequest("Title", "Text", "Author", DATE);
        when(repository.save(any(Article.class))).thenAnswer(invocation -> {
            Article article = invocation.getArgument(0);
            ReflectionTestUtils.setField(article, "id", 42L);
            return article;
        });

        ArticleResponse response = service.create(request);

        assertThat(response).isEqualTo(new ArticleResponse(42L, "Title", "Text", "Author", DATE));
        verify(repository).save(any(Article.class));
    }

    @Test
    void listsArticlesInRepositoryOrder() {
        when(repository.findAll(Sort.by("id")))
                .thenReturn(List.of(article(1L, "First"), article(2L, "Second")));

        assertThat(service.findAll()).containsExactly(
                new ArticleResponse(1L, "First", "Text", "Author", DATE),
                new ArticleResponse(2L, "Second", "Text", "Author", DATE));
    }

    @Test
    void findsArticleById() {
        when(repository.findById(7L)).thenReturn(Optional.of(article(7L, "Title")));

        assertThat(service.findById(7L))
                .isEqualTo(new ArticleResponse(7L, "Title", "Text", "Author", DATE));
    }

    @Test
    void updatesAllArticleFields() {
        Article article = article(7L, "Old title");
        when(repository.findById(7L)).thenReturn(Optional.of(article));
        ArticleRequest request = new ArticleRequest("New title", "New text", "New author", DATE.plusDays(1));

        ArticleResponse response = service.update(7L, request);

        assertThat(response).isEqualTo(new ArticleResponse(7L, "New title", "New text", "New author", DATE.plusDays(1)));
        assertThat(article.getTitle()).isEqualTo("New title");
        assertThat(article.getText()).isEqualTo("New text");
        assertThat(article.getAuthor()).isEqualTo("New author");
        assertThat(article.getPublicationDate()).isEqualTo(DATE.plusDays(1));
    }

    @Test
    void deletesExistingArticle() {
        Article article = article(7L, "Title");
        when(repository.findById(7L)).thenReturn(Optional.of(article));

        service.delete(7L);

        verify(repository).delete(article);
    }

    @Test
    void reportsMissingArticleForReadUpdateAndDelete() {
        when(repository.findById(7L)).thenReturn(Optional.empty());
        ArticleRequest request = new ArticleRequest("Title", "Text", "Author", DATE);

        assertThatThrownBy(() -> service.findById(7L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.update(7L, request)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(7L)).isInstanceOf(ResourceNotFoundException.class);
    }

    private static Article article(long id, String title) {
        Article article = new Article(title, "Text", "Author", DATE);
        ReflectionTestUtils.setField(article, "id", id);
        return article;
    }
}
