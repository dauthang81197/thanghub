package com.thanghub.core.assistant;

/** A refusal the model is told about, so it can correct itself or explain. */
class ToolError extends RuntimeException {
    ToolError(String message) {
        super(message);
    }
}
