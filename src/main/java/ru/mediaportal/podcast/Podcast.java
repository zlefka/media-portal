package ru.mediaportal.podcast;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "podcasts")
public class Podcast {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @OneToMany(mappedBy = "podcast", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PodcastEpisode> episodes = new ArrayList<>();

    protected Podcast() {
    }

    Podcast(String title) {
        this.title = title;
    }

    void updateTitle(String title) {
        this.title = title;
    }

    void addEpisode(Integer number, String title, String audioUrl, BigDecimal durationSec) {
        episodes.add(new PodcastEpisode(this, number, title, audioUrl, durationSec));
    }

    void removeEpisode(PodcastEpisode episode) {
        episodes.remove(episode);
        episode.detach();
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public List<PodcastEpisode> getEpisodes() {
        return List.copyOf(episodes);
    }
}
