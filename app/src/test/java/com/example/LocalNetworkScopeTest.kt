package com.example

import com.example.network.LocalNetworkScope
import java.net.Inet4Address
import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalNetworkScopeTest {
  @Test
  fun subnetContainsOnlyItsPrivateIpv4Range() {
    val subnet = LocalNetworkScope.subnetFor(
      InetAddress.getByName("192.168.10.24") as Inet4Address,
      24
    )

    assertNotNull(subnet)
    assertTrue(subnet!!.contains(InetAddress.getByName("192.168.10.80")))
    assertFalse(subnet.contains(InetAddress.getByName("192.168.11.80")))
    assertFalse(subnet.contains(InetAddress.getByName("8.8.8.8")))
    val hosts = subnet.hostAddresses().toList()
    assertEquals(254, hosts.size)
    assertEquals("192.168.10.1", hosts.first())
    assertEquals("192.168.10.254", hosts.last())
  }

  @Test
  fun rejectsBroadAndNonPrivateSubnets() {
    assertNull(
      LocalNetworkScope.subnetFor(
        InetAddress.getByName("10.0.0.12") as Inet4Address,
        16
      )
    )
    assertNull(
      LocalNetworkScope.subnetFor(
        InetAddress.getByName("8.8.8.8") as Inet4Address,
        24
      )
    )
  }
}
