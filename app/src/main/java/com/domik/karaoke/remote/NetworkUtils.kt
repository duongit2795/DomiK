package com.domik.karaoke.remote

import java.net.Inet4Address
import java.net.NetworkInterface

object NetworkUtils {
    /** Địa chỉ IPv4 trong mạng LAN của TV (ưu tiên dây mạng, rồi đến Wi-Fi). */
    fun localIpv4(): String? = try {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual }
            .sortedBy {
                when {
                    it.name.startsWith("eth") -> 0
                    it.name.startsWith("wlan") -> 1
                    else -> 2
                }
            }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .filter { !it.isLoopbackAddress }
            .sortedByDescending { it.isSiteLocalAddress }
            .firstOrNull()
            ?.hostAddress
    } catch (e: Exception) {
        null
    }
}
