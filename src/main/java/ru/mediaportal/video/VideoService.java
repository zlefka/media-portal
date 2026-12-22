package ru.mediaportal.video;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mediaportal.common.error.ResourceNotFoundException;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class VideoService {

    private final VideoRepository repository;

    public VideoService(VideoRepository repository) {
        this.repository = repository;
    }

    public List<VideoResponse> findAll() {
        return repository.findAll(Sort.by("id")).stream()
                .map(VideoService::toResponse)
                .toList();
    }

    public VideoResponse findById(long id) {
        return toResponse(findVideo(id));
    }

    @Transactional
    public VideoResponse create(VideoRequest request) {
        Video video = new Video(request.title(), request.url(), request.durationSec());
        return toResponse(repository.save(video));
    }

    @Transactional
    public VideoResponse update(long id, VideoRequest request) {
        Video video = findVideo(id);
        video.update(request.title(), request.url(), request.durationSec());
        return toResponse(video);
    }

    @Transactional
    public void delete(long id) {
        repository.delete(findVideo(id));
    }

    private Video findVideo(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Video %d was not found".formatted(id)));
    }

    private static VideoResponse toResponse(Video video) {
        return new VideoResponse(
                video.getId(), video.getTitle(), video.getUrl(), video.getDurationSec()
        );
    }
}
