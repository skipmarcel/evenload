package com.evenload.api.grid;

/**
 * How a device catches up after an event.
 *
 * @param share       how much of the energy it skipped it takes back later: 0.6 = 60%
 * @param minutes     how long the catching up lasts
 * @param startMinute a fixed time of day to start catching up (pumps wait for the night), or null for right away
 */
public record Recovery(double share, int minutes, Integer startMinute) {

    boolean isOvernight() {
        return startMinute != null;
    }
}
