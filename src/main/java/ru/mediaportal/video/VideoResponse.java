package ru.mediaportal.video;

import java.math.BigDecimal;

public record VideoResponse(
        Long id,
        String title,
        String url,
        BigDecimal durationSec
) {
}
