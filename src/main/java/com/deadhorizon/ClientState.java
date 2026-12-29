package com.deadhorizon;

import javax.annotation.Nullable;

/** Last snapshot from the server. Holds plain data only, so it is safe to load on a dedicated server. */
public final class ClientState {
    @Nullable
    public static Net.State current;

    private ClientState() {}
}
