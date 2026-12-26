package com.localpodcast.core.download;

/**
 * 网络可用性查询。
 *
 * <p>后台任务框架自带的网络约束要求网络已被系统验证（{@code VALIDATED} 能力），
 * 在"已连接但未验证"的网络上（受限网络、部分连通、模拟器上的移动网络等）永远不满足，
 * 任务会一直停在排队状态且没有任何提示。因此下载任务不使用框架的网络约束，
 * 改由本接口在任务真正执行前判断网络是否可用。
 */
public interface NetworkAvailability {

    /**
     * 网络是否已连接并具备上网能力。
     *
     * <p>只要求网络具备上网能力，不要求系统已经验证过该网络：
     * 实际能不能取到内容由下载过程自身判断并给出可读原因。
     */
    boolean isConnected();

    /**
     * 当前网络是否不计费（用于"仅 Wi-Fi"下载）。
     */
    boolean isUnmetered();
}
