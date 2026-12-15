package com.evenload.api.grid;

import java.util.List;

/** A day to plan for: what demand is expected, what the grid can supply, and which devices can help. */
public interface GridDay {

    /** "demo", or a date such as 2023-08-17. An approved event remembers which day it belongs to. */
    String id();

    double limitMw();

    List<DeviceGroup> groups();

    /** Expected load in MW, one value for each 5-minute step. */
    double[] forecast();
}
