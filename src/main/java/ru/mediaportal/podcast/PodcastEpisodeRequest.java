package ru.mediaportal.podcast;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import ru.mediaportal.common.validation.HttpUrl;

import java.math.BigDecimal;

public record PodcastEpisodeRequest(
        @NotNull @Positive Integer number,
        @NotBlank @Size(max = 255) String title,
        @NotBlank @Size(max = 2048) @HttpUrl String audioUrl,
        @NotNull @Positive BigDecimal durationSec
) {
}
