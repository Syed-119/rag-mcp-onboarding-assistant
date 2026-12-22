package com.example.rag.model;

import java.util.List;

public record LiveSummary(boolean checked, List<String> refreshedFiles, int issues, boolean degraded) {

    public static LiveSummary notChecked() {
        return new LiveSummary(false, List.of(), 0, false);
    }

    public static LiveSummary of(LiveContext live) {
        if (!live.checked()) {
            return notChecked();
        }
        return new LiveSummary(true, live.refreshed().stream().map(RefreshedFile::path).toList(), live.issues().size(), live.degraded());
    }
}
