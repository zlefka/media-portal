package ru.mediaportal.video;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;
import ru.mediaportal.common.error.ResourceNotFoundException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VideoServiceTest {

    private static final String URL = "https://example.com/video.mp4";
    private static final BigDecimal DURATION = new BigDecimal("120.125");

    @Mock
    private VideoRepository repository;

    @InjectMocks
    private VideoService service;

    @Test
    void createsVideoAndMapsSavedEntityToResponse() {
        VideoRequest request = new VideoRequest("Title", URL, DURATION);
        when(repository.save(any(Video.class))).thenAnswer(invocation -> {
            Video video = invocation.getArgument(0);
            ReflectionTestUtils.setField(video, "id", 42L);
            return video;
        });

        VideoResponse response = service.create(request);

        assertThat(response).isEqualTo(new VideoResponse(42L, "Title", URL, DURATION));
        verify(repository).save(any(Video.class));
    }

    @Test
    void listsVideosInRepositoryOrder() {
        when(repository.findAll(Sort.by("id")))
                .thenReturn(List.of(video(1L, "First"), video(2L, "Second")));

        assertThat(service.findAll()).containsExactly(
                new VideoResponse(1L, "First", URL, DURATION),
                new VideoResponse(2L, "Second", URL, DURATION));
    }

    @Test
    void findsVideoById() {
        when(repository.findById(7L)).thenReturn(Optional.of(video(7L, "Title")));

        assertThat(service.findById(7L)).isEqualTo(new VideoResponse(7L, "Title", URL, DURATION));
    }

    @Test
    void updatesAllVideoFields() {
        Video video = video(7L, "Old title");
        when(repository.findById(7L)).thenReturn(Optional.of(video));
        String newUrl = "https://example.com/new-video.mp4";
        BigDecimal updatedDuration = new BigDecimal("0.03125");
        VideoRequest request = new VideoRequest("New title", newUrl, updatedDuration);

        VideoResponse response = service.update(7L, request);

        assertThat(response).isEqualTo(new VideoResponse(7L, "New title", newUrl, updatedDuration));
        assertThat(video.getTitle()).isEqualTo("New title");
        assertThat(video.getUrl()).isEqualTo(newUrl);
        assertThat(video.getDurationSec()).isEqualByComparingTo(updatedDuration);
    }

    @Test
    void deletesExistingVideo() {
        Video video = video(7L, "Title");
        when(repository.findById(7L)).thenReturn(Optional.of(video));

        service.delete(7L);

        verify(repository).delete(video);
    }

    @Test
    void reportsMissingVideoForReadUpdateAndDelete() {
        when(repository.findById(7L)).thenReturn(Optional.empty());
        VideoRequest request = new VideoRequest("Title", URL, DURATION);

        assertThatThrownBy(() -> service.findById(7L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.update(7L, request)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(7L)).isInstanceOf(ResourceNotFoundException.class);
    }

    private static Video video(long id, String title) {
        Video video = new Video(title, URL, DURATION);
        ReflectionTestUtils.setField(video, "id", id);
        return video;
    }
}
