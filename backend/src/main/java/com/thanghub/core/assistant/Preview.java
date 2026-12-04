package com.thanghub.core.assistant;

import java.util.List;

/**
 * What the owner is asked to confirm. {@code target} is a snapshot of the thing being changed: if it differs at
 * confirmation time, the data moved and nothing is written.
 */
public record Preview(String title, List<Line> lines, String target) {
    public record Line(String label, String before, String after) {}
}
