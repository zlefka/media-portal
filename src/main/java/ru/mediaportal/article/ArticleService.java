package ru.mediaportal.article;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mediaportal.common.error.ResourceNotFoundException;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class ArticleService {

    private final ArticleRepository repository;

    public ArticleService(ArticleRepository repository) {
        this.repository = repository;
    }

    public List<ArticleResponse> findAll() {
        return repository.findAll(Sort.by("id")).stream()
                .map(ArticleService::toResponse)
                .toList();
    }

    public ArticleResponse findById(long id) {
        return toResponse(findArticle(id));
    }

    @Transactional
    public ArticleResponse create(ArticleRequest request) {
        Article article = new Article(request.title(), request.text(), request.author(), request.publicationDate());
        return toResponse(repository.save(article));
    }

    @Transactional
    public ArticleResponse update(long id, ArticleRequest request) {
        Article article = findArticle(id);
        article.update(request.title(), request.text(), request.author(), request.publicationDate());
        return toResponse(article);
    }

    @Transactional
    public void delete(long id) {
        repository.delete(findArticle(id));
    }

    private Article findArticle(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Article %d was not found".formatted(id)));
    }

    private static ArticleResponse toResponse(Article article) {
        return new ArticleResponse(
                article.getId(), article.getTitle(), article.getText(), article.getAuthor(), article.getPublicationDate()
        );
    }
}
