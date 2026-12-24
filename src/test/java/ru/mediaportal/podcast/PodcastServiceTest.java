package ru.mediaportal.podcast;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import ru.mediaportal.common.error.InvalidFieldException;
import ru.mediaportal.common.error.ResourceNotFoundException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PodcastServiceTest {

    private static final BigDecimal SHORT_DURATION = new BigDecimal("60.125");
    private static final BigDecimal LONG_DURATION = new BigDecimal("120.5");

    @Mock
    private PodcastRepository repository;

    @InjectMocks
    private PodcastService service;

    @Test
    void createsPodcastAndSortsEpisodesByNumber() {
        PodcastRequest request = new PodcastRequest("Podcast", List.of(
                episode(2, "Second", LONG_DURATION), episode(1, "First", SHORT_DURATION)));
        when(repository.save(any(Podcast.class))).thenAnswer(invocation -> {
            Podcast podcast = invocation.getArgument(0);
            ReflectionTestUtils.setField(podcast, "id", 42L);
            return podcast;
        });

        PodcastResponse response = service.create(request);

        assertThat(response).isEqualTo(new PodcastResponse(42L, "Podcast", List.of(
                new PodcastEpisodeResponse(1, "First", "https://example.com/1.mp3", SHORT_DURATION),
                new PodcastEpisodeResponse(2, "Second", "https://example.com/2.mp3", LONG_DURATION))));
        verify(repository).save(any(Podcast.class));
    }

    @Test
    void listsPodcastsWithTheirEpisodes() {
        Podcast first = podcast(1L, "First podcast");
        first.addEpisode(2, "Second", "https://example.com/2.mp3", LONG_DURATION);
        Podcast second = podcast(2L, "Second podcast");
        when(repository.findAllByOrderByIdAsc()).thenReturn(List.of(first, second));

        assertThat(service.findAll()).containsExactly(
                new PodcastResponse(1L, "First podcast", List.of(
                        new PodcastEpisodeResponse(2, "Second", "https://example.com/2.mp3", LONG_DURATION))),
                new PodcastResponse(2L, "Second podcast", List.of()));
    }

    @Test
    void findsPodcastById() {
        when(repository.findById(7L)).thenReturn(Optional.of(podcast(7L, "Podcast")));

        assertThat(service.findById(7L)).isEqualTo(new PodcastResponse(7L, "Podcast", List.of()));
    }

    @Test
    void updatesMatchingEpisodeAndReplacesTheRest() {
        Podcast podcast = podcast(7L, "Old title");
        podcast.addEpisode(1, "First", "https://example.com/1.mp3", SHORT_DURATION);
        podcast.addEpisode(2, "Second", "https://example.com/2.mp3", LONG_DURATION);
        PodcastEpisode existingSecond = podcast.getEpisodes().get(1);
        when(repository.findForWrite(7L)).thenReturn(Optional.of(podcast));
        BigDecimal updatedDuration = new BigDecimal("150.03125");
        PodcastRequest request = new PodcastRequest("New title", List.of(
                episode(3, "Third", new BigDecimal("180")), episode(2, "Updated second", updatedDuration)));

        PodcastResponse response = service.update(7L, request);

        assertThat(response.title()).isEqualTo("New title");
        assertThat(response.episodes()).extracting(PodcastEpisodeResponse::number).containsExactly(2, 3);
        assertThat(podcast.getEpisodes()).contains(existingSecond);
        assertThat(existingSecond.getTitle()).isEqualTo("Updated second");
        assertThat(existingSecond.getDurationSec()).isEqualByComparingTo(updatedDuration);
    }

    @Test
    void rejectsDuplicateEpisodeNumbersWhenCreating() {
        PodcastRequest request = new PodcastRequest("Podcast", List.of(
                episode(1, "First", SHORT_DURATION), episode(1, "Duplicate", LONG_DURATION)));

        assertThatThrownBy(() -> service.create(request))
                .isInstanceOfSatisfying(InvalidFieldException.class, error ->
                        assertThat(error.getField()).isEqualTo("episodes[1].number"));
        verify(repository, never()).save(any(Podcast.class));
    }

    @Test
    void rejectsDuplicateEpisodeNumbersWithoutChangingPodcast() {
        Podcast podcast = podcast(7L, "Old title");
        podcast.addEpisode(1, "First", "https://example.com/1.mp3", SHORT_DURATION);
        when(repository.findForWrite(7L)).thenReturn(Optional.of(podcast));
        PodcastRequest request = new PodcastRequest("New title", List.of(
                episode(2, "Second", LONG_DURATION), episode(2, "Duplicate", new BigDecimal("150.03125"))));

        assertThatThrownBy(() -> service.update(7L, request)).isInstanceOf(InvalidFieldException.class);

        assertThat(podcast.getTitle()).isEqualTo("Old title");
        assertThat(podcast.getEpisodes()).extracting(PodcastEpisode::getNumber).containsExactly(1);
    }

    @Test
    void deletesExistingPodcast() {
        Podcast podcast = podcast(7L, "Podcast");
        when(repository.findForWrite(7L)).thenReturn(Optional.of(podcast));

        service.delete(7L);

        verify(repository).delete(podcast);
    }

    @Test
    void reportsMissingPodcastForReadUpdateAndDelete() {
        when(repository.findById(7L)).thenReturn(Optional.empty());
        when(repository.findForWrite(7L)).thenReturn(Optional.empty());
        PodcastRequest request = new PodcastRequest("Podcast", List.of());

        assertThatThrownBy(() -> service.findById(7L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.update(7L, request)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(7L)).isInstanceOf(ResourceNotFoundException.class);
    }

    private static Podcast podcast(long id, String title) {
        Podcast podcast = new Podcast(title);
        ReflectionTestUtils.setField(podcast, "id", id);
        return podcast;
    }

    private static PodcastEpisodeRequest episode(int number, String title, BigDecimal durationSec) {
        return new PodcastEpisodeRequest(number, title, "https://example.com/" + number + ".mp3", durationSec);
    }
}
