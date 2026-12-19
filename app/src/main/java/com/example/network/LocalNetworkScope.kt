package com.example.network

import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.UnknownHostException

data class LocalIpv4Subnet internal constructor(
    val networkAddress: Long,
    val prefixLength: Int
) {
    val cidr: String
        get() = "${formatIpv4Address(networkAddress)}/$prefixLength"

    fun contains(address: InetAddress): Boolean {
        val ipv4Address = address as? Inet4Address ?: return false
        return (ipv4Address.toLong() and mask(prefixLength)) == networkAddress
    }

    internal fun hostAddresses(): Sequence<String> {
        val broadcastAddress = networkAddress or mask(prefixLength).inv().and(0xffffffffL)
        return (networkAddress + 1 until broadcastAddress).asSequence().map(::formatIpv4Address)
    }
}

object LocalNetworkScope {
    fun getLocalSubnets(): List<LocalIpv4Subnet> {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
        val subnets = mutableListOf<LocalIpv4Subnet>()
        while (interfaces.hasMoreElements()) {
            val networkInterface = interfaces.nextElement()
            if (!networkInterface.isUp || networkInterface.isLoopback) continue
            for (interfaceAddress in networkInterface.interfaceAddresses) {
                val address = interfaceAddress.address as? Inet4Address ?: continue
                val prefixLength = interfaceAddress.networkPrefixLength.toInt()
                subnetFor(address, prefixLength)?.let(subnets::add)
            }
        }
        return subnets.distinct()
    }

    fun isLocalAddress(address: InetAddress): Boolean =
        isLocalAddress(address, getLocalSubnets())

    fun isLocalAddress(address: InetAddress, subnets: Collection<LocalIpv4Subnet>): Boolean =
        address is Inet4Address && address.isSiteLocalAddress && subnets.any { it.contains(address) }

    fun resolveLocalIpv4Address(rawHost: String): Inet4Address {
        val host = rawHost.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
        if (host.isBlank() || host.contains(":")) {
            throw IllegalArgumentException("Enter an IPv4 address or hostname in the device's local subnet.")
        }

        val addresses = try {
            InetAddress.getAllByName(host)
        } catch (_: UnknownHostException) {
            throw IllegalArgumentException("Unable to resolve '$host'.")
        }
        val localSubnets = getLocalSubnets()
        return addresses.filterIsInstance<Inet4Address>()
            .firstOrNull { isLocalAddress(it, localSubnets) }
            ?: throw IllegalArgumentException(
                "Only IPv4 hosts in the device's private local subnet can be scanned."
            )
    }

    internal fun subnetFor(address: Inet4Address, prefixLength: Int): LocalIpv4Subnet? {
        if (!address.isSiteLocalAddress || prefixLength !in 24..30) return null
        val networkAddress = address.toLong() and mask(prefixLength)
        val broadcastAddress = networkAddress or mask(prefixLength).inv().and(0xffffffffL)
        val addressValue = address.toLong()
        if (addressValue == networkAddress || addressValue == broadcastAddress) return null
        return LocalIpv4Subnet(networkAddress, prefixLength)
    }

}

private fun Inet4Address.toLong(): Long =
    address.fold(0L) { result, byte -> (result shl 8) or (byte.toLong() and 0xffL) }

private fun mask(prefixLength: Int): Long =
    (0xffffffffL shl (32 - prefixLength)) and 0xffffffffL

private fun formatIpv4Address(address: Long): String =
    listOf(24, 16, 8, 0).joinToString(".") { ((address shr it) and 0xffL).toString() }
