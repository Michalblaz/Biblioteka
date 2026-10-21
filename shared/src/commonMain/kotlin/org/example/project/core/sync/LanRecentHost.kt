package org.example.project.core.sync

/** Store only a LAN IP hint, never the short-lived session secret. */
expect fun loadLastLanHostIp(): String
expect fun saveLastLanHostIp(ip: String)
