package com.localpodcast.core.download;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

/**
 * 基于系统连接服务的网络可用性实现。
 *
 * <p>只检查活动网络是否具备上网能力（{@code NET_CAPABILITY_INTERNET}），
 * 不要求系统已经验证过该网络：后台任务框架的网络约束要求网络已被系统验证，
 * 在未验证的网络上会让下载任务永远停在排队状态。
 */
public final class AndroidNetworkAvailability implements NetworkAvailability {

    private final ConnectivityManager connectivityManager;

    /**
     * 基于应用上下文构造。
     */
    public AndroidNetworkAvailability(Context context) {
        Context appContext = context == null ? null : context.getApplicationContext();
        ConnectivityManager manager = null;
        if (appContext != null) {
            try {
                manager = (ConnectivityManager)
                        appContext.getSystemService(Context.CONNECTIVITY_SERVICE);
            } catch (RuntimeException ignored) {
                // 取不到连接服务时按"无网络"处理，任务会等待网络而不是崩溃
            }
        }
        this.connectivityManager = manager;
    }

    @Override
    public boolean isConnected() {
        NetworkCapabilities capabilities = currentCapabilities();
        return capabilities != null
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    @Override
    public boolean isUnmetered() {
        NetworkCapabilities capabilities = currentCapabilities();
        return capabilities != null
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED);
    }

    /** 当前活动网络的能力；没有活动网络时返回 null。 */
    private NetworkCapabilities currentCapabilities() {
        ConnectivityManager manager = connectivityManager;
        if (manager == null) {
            return null;
        }
        try {
            Network network = manager.getActiveNetwork();
            if (network == null) {
                return null;
            }
            return manager.getNetworkCapabilities(network);
        } catch (RuntimeException e) {
            // 查询失败时按"无网络"处理
            return null;
        }
    }
}
