package ru.mediaportal.video;

import jakarta.persistence.*;

@Entity
@Table(name = "videos")
public class Video {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 2048)
    private String url;

    @Column(nullable = false, name = "duration_seconds")
    private Integer durationSec;

    protected Video() {
    }

    Video(String title, String url, Integer duration) {
        update(title, url, duration);
    }

    void update(String title, String url, Integer duration) {
        this.title = title;
        this.url = url;
        this.durationSec = duration;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getUrl() {
        return url;
    }

    public Integer getDurationSec() {
        return durationSec;
    }
}
