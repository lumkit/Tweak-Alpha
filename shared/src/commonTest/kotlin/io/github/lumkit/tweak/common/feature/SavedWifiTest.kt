package io.github.lumkit.tweak.common.feature

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SavedWifiTest {

    @Test
    fun configStoreKeepsQuotedSsidAndPassword() {
        val xml = """
            <Network>
              <WifiConfiguration>
                <string name="SSID">&quot;客厅 Wi-Fi&quot;</string>
                <string name="PreSharedKey">&quot;p&amp;ss&lt;1&quot;</string>
                <string name="AllowedKeyMgmt">12</string>
              </WifiConfiguration>
            </Network>
        """.trimIndent()
        val networks = parseWifiConfigStore(xml)
        assertEquals(1, networks.size)
        assertEquals("客厅 Wi-Fi", networks[0].ssid)
        assertEquals("p&ss<1", networks[0].password)
        assertEquals(SavedWifiSecurity.Wpa, networks[0].security)
    }

    @Test
    fun openNetworkHasNoPassword() {
        val xml = """
            <Network>
              <WifiConfiguration>
                <string name="SSID">&quot;Open&quot;</string>
                <null name="PreSharedKey" />
                <string name="AllowedKeyMgmt">01</string>
              </WifiConfiguration>
            </Network>
        """.trimIndent()
        val network = parseWifiConfigStore(xml).single()
        assertEquals("Open", network.ssid)
        assertNull(network.password)
        assertEquals(SavedWifiSecurity.Open, network.security)
    }

    @Test
    fun enterprisePasswordAndWepKeyAreRead() {
        val xml = """
            <Network>
              <WifiConfiguration>
                <string name="SSID">&quot;Corp&quot;</string>
                <null name="PreSharedKey" />
                <string name="AllowedKeyMgmt">04</string>
              </WifiConfiguration>
              <WifiEnterpriseConfiguration>
                <string name="Password">&quot;secret&quot;</string>
              </WifiEnterpriseConfiguration>
            </Network>
            <Network>
              <WifiConfiguration>
                <string name="SSID">&quot;Old&quot;</string>
                <string-array name="WEPKeys" num="4">
                  <item value="&quot;wepkey&quot;" />
                  <item value="null" />
                </string-array>
                <string name="AllowedKeyMgmt">01</string>
              </WifiConfiguration>
            </Network>
        """.trimIndent()
        val networks = parseWifiConfigStore(xml)
        assertEquals(SavedWifi("Corp", "secret", SavedWifiSecurity.Enterprise), networks[0])
        assertEquals(SavedWifi("Old", "wepkey", SavedWifiSecurity.Wep), networks[1])
    }

    @Test
    fun saeBitIsWpa3() {
        assertEquals(SavedWifiSecurity.Wpa3, wifiSecurity("0001", hasWep = false))
        assertEquals(1L shl 8, keyMgmtBits("0001"))
    }

    @Test
    fun wpaSupplicantBlockUsesQuotedFields() {
        val conf = """
            network={
                ssid="Home"
                psk="hunter2"
                key_mgmt=WPA-PSK
            }
            network={
                ssid="Cafe"
                key_mgmt=NONE
            }
        """.trimIndent()
        assertEquals(
            listOf(
                SavedWifi("Home", "hunter2", SavedWifiSecurity.Wpa),
                SavedWifi("Cafe", null, SavedWifiSecurity.Open),
            ),
            parseWpaSupplicant(conf),
        )
    }

    @Test
    fun dumpUsesEachStoreAndDropsDuplicates() {
        val dump = """
            WIFI_STORE_BEGIN
            <Network>
              <WifiConfiguration>
                <string name="SSID">&quot;Home&quot;</string>
                <string name="PreSharedKey">&quot;hunter2&quot;</string>
                <string name="AllowedKeyMgmt">02</string>
              </WifiConfiguration>
            </Network>
            WIFI_STORE_END
            WIFI_STORE_BEGIN
            network={
                ssid="Home"
                psk="hunter2"
                key_mgmt=WPA-PSK
            }
            network={
                ssid="Guest"
                psk="guest"
                key_mgmt=SAE
            }
            WIFI_STORE_END
        """.trimIndent()
        val networks = parseSavedWifiDump(dump)
        assertEquals(
            listOf(
                SavedWifi("Home", "hunter2", SavedWifiSecurity.Wpa),
                SavedWifi("Guest", "guest", SavedWifiSecurity.Wpa3),
            ),
            networks,
        )
    }

    @Test
    fun missingStoreIsEmpty() {
        assertTrue(parseSavedWifiDump("WIFI_STORE_MISSING").isEmpty())
    }

    @Test
    fun readScriptChecksApexStoreFirst() {
        val script = savedWifiReadScript()
        val apex = script.indexOf("/data/misc/apexdata/com.android.wifi/WifiConfigStore.xml")
        val legacy = script.indexOf("/data/misc/wifi/WifiConfigStore.xml")
        assertTrue(apex in 0 until legacy)
        assertTrue(script.contains("WIFI_STORE_BEGIN"))
    }
}
