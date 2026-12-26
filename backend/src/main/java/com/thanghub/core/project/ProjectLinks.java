package com.thanghub.core.project;

import java.util.Optional;
import java.util.UUID;

/** What another module may ask about projects when it ties something of its own to them. */
public interface ProjectLinks {
    boolean projectExists(UUID id);

    /** The project a goal belongs to; empty when there is no such goal. */
    Optional<UUID> projectOfGoal(UUID goalId);

    /** The project an account belongs to; empty when there is no such account. */
    Optional<UUID> projectOfAccount(UUID accountId);
}
