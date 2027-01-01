package com.wangnyeon.domain.recommendations.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public record AiPicks(
    LocalDate measuredWeek,
    int modelCount,
    List<AiPick> picks
) {
    public Optional<AiPick> find(String id) {
        return picks.stream().filter(pick -> pick.id().equals(id)).findFirst();
    }
}
