package ru.mediaportal.podcast;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "podcast_episodes")
public class PodcastEpisode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "podcast_id", nullable = false)
    private Podcast podcast;

    @Column(name = "episode_number", nullable = false)
    private Integer number;

    @Column(nullable = false)
    private String title;

    @Column(name = "audio_url", nullable = false, length = 2048)
    private String audioUrl;

    @Column(name = "duration_seconds", nullable = false)
    private BigDecimal durationSec;

    protected PodcastEpisode() {
    }

    PodcastEpisode(Podcast podcast, Integer number, String title, String audioUrl, BigDecimal durationSec) {
        this.podcast = podcast;
        this.number = number;
        update(title, audioUrl, durationSec);
    }

    void update(String title, String audioUrl, BigDecimal durationSec) {
        this.title = title;
        this.audioUrl = audioUrl;
        this.durationSec = durationSec;
    }

    void detach() {
        this.podcast = null;
    }

    public Integer getNumber() {
        return number;
    }

    public String getTitle() {
        return title;
    }

    public String getAudioUrl() {
        return audioUrl;
    }

    public BigDecimal getDurationSec() {
        return durationSec;
    }
}
