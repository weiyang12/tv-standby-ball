package com.tv.autostandby;

import android.content.Context;

/**
 * Extension point for standby implementations.
 *
 * <p>Implement this interface and register it via
 * {@link StandbyController#register(StandbyStrategy)}; registered strategies are
 * attempted before the built-in ones in AUTO mode.</p>
 */
public interface StandbyStrategy {
    /** Human-readable name used in diagnostics. */
    String name();

    /**
     * Request standby.
     *
     * @return {@code null} on success, otherwise a short failure description.
     */
    String standby(Context context);
}
