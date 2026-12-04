package com.thanghub.core.assistant;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * One thing the assistant can ask for. Every parameter is text; one whose name ends in {@code *} is required.
 */
public sealed interface AssistantTool {
    record Param(String name, String description) {}

    String name();

    String description();

    List<Param> params();

    /** Answers at once and changes nothing. */
    record Read(String name, String description, List<Param> params, Function<ToolInput, Object> read)
            implements AssistantTool {}

    /**
     * Changes data, so it only runs after the owner confirms. {@code preview} describes the change against the data
     * as it is now (and may pin down defaults in the input); {@code execute} makes it through the module's service.
     */
    record Write(String name, String description, List<Param> params, Function<ToolInput, Preview> preview,
            Consumer<ToolInput> execute) implements AssistantTool {}

    static Param param(String name, String description) {
        return new Param(name, description);
    }
}
