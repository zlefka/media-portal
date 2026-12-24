package ru.mediaportal.podcast;

import java.math.BigDecimal;

public record PodcastEpisodeResponse(int number, String title, String audioUrl, BigDecimal durationSec) {
}
