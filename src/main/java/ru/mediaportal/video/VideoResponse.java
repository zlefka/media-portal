package ru.mediaportal.video;

public record VideoResponse(
        Long id,
        String title,
        String url,
        int durationSec
) {
}
