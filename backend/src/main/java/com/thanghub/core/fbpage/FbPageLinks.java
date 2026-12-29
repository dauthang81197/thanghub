package com.thanghub.core.fbpage;

import java.util.UUID;

/** What another module may ask about Facebook pages when it ties something of its own to them. */
public interface FbPageLinks {
    boolean fbPageExists(UUID id);
}
