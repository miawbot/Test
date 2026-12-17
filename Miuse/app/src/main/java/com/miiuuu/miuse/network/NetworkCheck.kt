package com.miiuuu.miuse.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class IpCheckResult(
    val vpnActive: Boolean,
    val publicIp: String,
    val country: String,
    val isp: String,
    val rawError: String = ""
)

object NetworkCheck {

    fun isVpnActive(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        } catch (_: Throwable) {
            false
        }
    }

    private fun httpGet(urlStr: String, timeoutMs: Int = 7000): String? {
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "GET"
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
                setRequestProperty("Accept", "application/json, text/plain, */*")
            }
            val code = conn.responseCode
            if (code !in 200..299) return null
            BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }.trim()
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun checkPublicIp(context: Context): IpCheckResult = withContext(Dispatchers.IO) {
        val vpn = isVpnActive(context)

        // Provider 1: ipinfo.io (very reliable worldwide & Indonesia)
        httpGet("https://ipinfo.io/json")?.let { body ->
            try {
                val j = JSONObject(body)
                val ip = j.optString("ip", "").trim()
                if (ip.isNotBlank()) {
                    val city = j.optString("city", "").ifBlank { "-" }
                    val country = j.optString("country", "").ifBlank { "-" }
                    val org = j.optString("org", "").ifBlank { "-" }
                    return@withContext IpCheckResult(vpn, ip, "$country ($city)", org)
                }
            } catch (_: Throwable) {}
        }

        // Provider 2: ipwho.is
        httpGet("https://ipwho.is/")?.let { body ->
            try {
                val j = JSONObject(body)
                val ip = j.optString("ip", "").trim()
                if (j.optBoolean("success", true) && ip.isNotBlank()) {
                    val country = j.optString("country", "-")
                    val city = j.optString("city", "-")
                    val isp = j.optJSONObject("connection")?.optString("isp").orEmpty().ifBlank { "-" }
                    return@withContext IpCheckResult(vpn, ip, "$country ($city)", isp)
                }
            } catch (_: Throwable) {}
        }

        // Provider 3: ipapi.co
        httpGet("https://ipapi.co/json/")?.let { body ->
            try {
                val j = JSONObject(body)
                val ip = j.optString("ip", "").trim()
                if (ip.isNotBlank() && !j.optBoolean("error", false)) {
                    val country = j.optString("country_name", "-")
                    val city = j.optString("city", "-")
                    val org = j.optString("org", "-")
                    return@withContext IpCheckResult(vpn, ip, "$country ($city)", org)
                }
            } catch (_: Throwable) {}
        }

        // Provider 4: api.ipify.org
        httpGet("https://api.ipify.org?format=json")?.let { body ->
            try {
                val ip = JSONObject(body).optString("ip", "").trim()
                if (ip.isNotBlank()) {
                    return@withContext IpCheckResult(vpn, ip, "-", "-")
                }
            } catch (_: Throwable) {}
        }

        // Provider 5: checkip.amazonaws.com (plain text)
        httpGet("https://checkip.amazonaws.com/")?.let { ip ->
            if (ip.matches(Regex("^[0-9a-fA-F.:]+$"))) {
                return@withContext IpCheckResult(vpn, ip, "-", "-")
            }
        }

        IpCheckResult(vpn, "Gagal membaca IP", "-", "-", "Periksa koneksi internet / proxy aktif.")
    }
}
