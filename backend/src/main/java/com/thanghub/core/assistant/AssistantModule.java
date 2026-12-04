package com.thanghub.core.assistant;

import java.util.List;

/** What a business module lends the assistant. The assistant knows nothing about the module beyond this. */
public interface AssistantModule {
    List<AssistantTool> tools();

    /** Facts the model needs before it chooses a tool, such as the names that already exist. */
    default String context() {
        return "";
    }

    /** The read-only views this module offers to analysis queries, one per line. */
    default String queryViews() {
        return "";
    }
}
