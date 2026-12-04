package com.example.storevisitmanagementsystem.data.remote.api

internal fun selectBackendHost(configuredHost: String, isEmulator: Boolean): String =
    configuredHost.ifBlank { if (isEmulator) "10.0.2.2" else "127.0.0.1" }
