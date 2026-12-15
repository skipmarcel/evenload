package com.evenload.api.grid;

/**
 * A kind of device the utility can turn down.
 *
 * @param kwPerDevice average power one device gives up during an event. It's an average over all of them, since they
 *                    are never all running at the same moment.
 * @param responding  share of devices that take part: the rest opted out or are offline
 */
public record DeviceGroup(String id, String name, int devices, double kwPerDevice, double responding, Recovery recovery) {

    public double reductionMw() {
        return devices * responding * kwPerDevice / 1000;
    }
}
