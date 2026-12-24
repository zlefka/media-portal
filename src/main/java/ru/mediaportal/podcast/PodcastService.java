package ru.mediaportal.podcast;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mediaportal.common.error.InvalidFieldException;
import ru.mediaportal.common.error.ResourceNotFoundException;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class PodcastService {

    private final PodcastRepository repository;

    public PodcastService(PodcastRepository repository) {
        this.repository = repository;
    }

    public List<PodcastResponse> findAll() {
        return repository.findAllByOrderByIdAsc().stream()
                .map(PodcastService::toResponse)
                .toList();
    }

    public PodcastResponse findById(long id) {
        return toResponse(repository.findById(id).orElseThrow(() -> notFound(id)));
    }

    @Transactional
    public PodcastResponse create(PodcastRequest request) {
        Podcast podcast = new Podcast(request.title());
        replaceEpisodes(podcast, request.episodes());
        return toResponse(repository.save(podcast));
    }

    @Transactional
    public PodcastResponse update(long id, PodcastRequest request) {
        Podcast podcast = findForWrite(id);
        replaceEpisodes(podcast, request.episodes());
        podcast.updateTitle(request.title());
        return toResponse(podcast);
    }

    @Transactional
    public void delete(long id) {
        repository.delete(findForWrite(id));
    }

    private Podcast findForWrite(long id) {
        return repository.findForWrite(id).orElseThrow(() -> notFound(id));
    }

    private static ResourceNotFoundException notFound(long id) {
        return new ResourceNotFoundException("Podcast %d was not found".formatted(id));
    }

    private static void replaceEpisodes(Podcast podcast, List<PodcastEpisodeRequest> requested) {
        Map<Integer, PodcastEpisodeRequest> remaining = new LinkedHashMap<>();
        for (int index = 0; index < requested.size(); index++) {
            PodcastEpisodeRequest episode = requested.get(index);
            if (remaining.putIfAbsent(episode.number(), episode) != null) {
                throw new InvalidFieldException("episodes[" + index + "].number",
                        "Episode number must be unique within a podcast");
            }
        }

        for (PodcastEpisode episode : podcast.getEpisodes()) {
            PodcastEpisodeRequest replacement = remaining.remove(episode.getNumber());
            if (replacement == null) {
                podcast.removeEpisode(episode);
            } else {
                episode.update(replacement.title(), replacement.audioUrl(), replacement.durationSec());
            }
        }

        for (PodcastEpisodeRequest episode : remaining.values()) {
            podcast.addEpisode(episode.number(), episode.title(), episode.audioUrl(), episode.durationSec());
        }
    }

    private static PodcastResponse toResponse(Podcast podcast) {
        List<PodcastEpisodeResponse> episodes = podcast.getEpisodes().stream()
                .sorted(Comparator.comparing(PodcastEpisode::getNumber))
                .map(episode -> new PodcastEpisodeResponse(episode.getNumber(), episode.getTitle(),
                        episode.getAudioUrl(), episode.getDurationSec()))
                .toList();
        return new PodcastResponse(podcast.getId(), podcast.getTitle(), episodes);
    }
}
