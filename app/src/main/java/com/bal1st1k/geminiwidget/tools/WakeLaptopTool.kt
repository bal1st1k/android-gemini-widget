package com.bal1st1k.geminiwidget.tools

import com.bal1st1k.geminiwidget.network.WakeOnLan
import org.json.JSONObject

/**
 * Sends a Wake-on-LAN UDP magic packet to wake the configured laptop.
 */
class WakeLaptopTool(
    private val macProvider: () -> String,
    private val broadcastIpProvider: () -> String,
    private val portProvider: () -> Int,
    private val isWifiConnected: () -> Boolean,
    private val packetSender: (mac: String, ip: String, port: Int) -> Unit = WakeOnLan::sendMagicPacket
) : AssistantTool {

    override val name: String = NAME

    override val description: String =
        "Sends a UDP Wake-on-LAN magic packet to wake the user's laptop. " +
            "Works only if the phone and laptop are on the same Wi-Fi network and the laptop is in suspend (sleep), not fully powered off."

    override fun parametersSchema(): JSONObject = JSONObject().apply {
        put("type", "object")
        put("properties", JSONObject())
    }

    override fun execute(arguments: JSONObject): ToolExecutionResult {
        if (!isWifiConnected()) {
            val payload = JSONObject().apply {
                put("sent", false)
                put("error", "Phone is not connected to Wi-Fi. Wake-on-LAN requires a local Wi-Fi network.")
            }
            return ToolExecutionResult(
                ok = false,
                payload = payload,
                displaySummary = "no Wi-Fi connection"
            )
        }

        val mac = macProvider()
        val broadcastIp = broadcastIpProvider()
        val port = portProvider()

        packetSender(mac, broadcastIp, port)

        val payload = JSONObject().apply {
            put("sent", true)
            put("mac", mac)
            put("broadcast", broadcastIp)
            put("port", port)
            put("caveat", "Works only on the same Wi-Fi network as the laptop and while it is in suspend, not fully powered off.")
        }
        return ToolExecutionResult(
            ok = true,
            payload = payload,
            displaySummary = "WoL packet sent to $mac ($broadcastIp:$port)"
        )
    }

    companion object {
        const val NAME = "wake_laptop"
    }
}
