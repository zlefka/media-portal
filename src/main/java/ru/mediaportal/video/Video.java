package ru.mediaportal.video;

import jakarta.persistence.*;

import java.math.BigDecimal;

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
    private BigDecimal durationSec;

    protected Video() {
    }

    Video(String title, String url, BigDecimal duration) {
        update(title, url, duration);
    }

    void update(String title, String url, BigDecimal duration) {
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

    public BigDecimal getDurationSec() {
        return durationSec;
    }
}
