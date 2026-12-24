package com.vibeskoding.familiar.app.adapter.network

import com.vibeskoding.familiar.core.computer.ipv4Network
import java.net.Inet4Address
import java.net.NetworkInterface

/** Wi-Fi and cable. A VPN and mobile data are other interfaces, and their addresses are no home network. */
private val LOCAL_INTERFACES = listOf("wlan", "eth")

internal fun isLocalInterface(name: String): Boolean = LOCAL_INTERFACES.any(name::startsWith)

/** The private IPv4 networks the phone is in now; empty on mobile data alone. It sends nothing. */
internal fun localNetworks(): List<String> = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
    .filter { isLocalInterface(it.name) && it.isUp }
    .flatMap { it.interfaceAddresses }
    .mapNotNull { at ->
        val address = at.address
        if (address is Inet4Address && address.isSiteLocalAddress) {
            ipv4Network(address.address, at.networkPrefixLength.toInt())
        } else {
            null
        }
    }
    .distinct()
