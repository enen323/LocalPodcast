package com.localpodcast.feature.discover;

import com.localpodcast.core.download.NetworkAvailability;

/**
 * 测试替身：网络可用性。
 */
class FakeNetworkAvailability implements NetworkAvailability {

    boolean connected = true;
    boolean unmetered = true;

    @Override
    public boolean isConnected() {
        return connected;
    }

    @Override
    public boolean isUnmetered() {
        return unmetered;
    }
}
