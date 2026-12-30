package com.noah060315.oneuimusic.data

import okhttp3.Dns
import java.net.Inet4Address
import java.net.InetAddress

/**
 * Prefers IPv4 addresses ahead of IPv6 addresses to avoid YouTube CDN IPv6 routing stalls on
 * dual-stack networks while keeping IPv6 addresses as fallback for IPv6-only networks.
 */
class Ipv4PreferredDns(
    private val delegate: Dns = Dns.SYSTEM,
) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val addresses = delegate.lookup(hostname)
        if (addresses.size <= 1) return addresses
        val ipv4 = ArrayList<InetAddress>(addresses.size)
        val other = ArrayList<InetAddress>(addresses.size)
        for (address in addresses) {
            if (address is Inet4Address) {
                ipv4.add(address)
            } else {
                other.add(address)
            }
        }
        return if (ipv4.isEmpty() || other.isEmpty()) {
            addresses
        } else {
            ipv4.apply { addAll(other) }
        }
    }
}
