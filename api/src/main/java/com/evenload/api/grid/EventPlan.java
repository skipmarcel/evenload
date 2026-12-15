package com.evenload.api.grid;

import java.util.Set;

/**
 * What the operator decides: which devices to turn down, when, and how slowly to bring them back.
 *
 * @param returnMinutes 0 brings everything back at once; 60 brings it back in small batches over an hour
 */
public record EventPlan(Set<String> groupIds, int startMinute, int endMinute, int returnMinutes) {

    public static final int MAX_RETURN_MINUTES = 180;

    public EventPlan {
        groupIds = Set.copyOf(groupIds);
        if (groupIds.isEmpty()) throw new IllegalArgumentException("Choose at least one group of devices.");
        if (startMinute < 0 || endMinute > Day.MINUTES) throw new IllegalArgumentException("The event must fit inside the day.");
        if (endMinute <= startMinute) throw new IllegalArgumentException("The event must end after it starts.");
        if (returnMinutes < 0 || returnMinutes > MAX_RETURN_MINUTES) {
            throw new IllegalArgumentException("The return can take from 0 to " + MAX_RETURN_MINUTES + " minutes.");
        }
        if (startMinute % Day.STEP_MINUTES != 0 || endMinute % Day.STEP_MINUTES != 0 || returnMinutes % Day.STEP_MINUTES != 0) {
            throw new IllegalArgumentException("Times must be in steps of " + Day.STEP_MINUTES + " minutes.");
        }
    }
}
