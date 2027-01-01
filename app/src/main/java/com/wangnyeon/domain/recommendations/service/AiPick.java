package com.wangnyeon.domain.recommendations.service;

import java.util.List;

public record AiPick(
    String id,
    String name,
    int mentionCount,
    double averageRank,
    List<String> mentionedBy
) {
}
