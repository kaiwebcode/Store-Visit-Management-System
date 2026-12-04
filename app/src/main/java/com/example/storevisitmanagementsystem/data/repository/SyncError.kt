package com.example.storevisitmanagementsystem.data.repository

import com.example.storevisitmanagementsystem.util.Resource

internal enum class SyncRecovery {
    BACKOFF,
    SIGN_IN,
    REJECTED
}

internal class SyncError<T>(val recovery: SyncRecovery, message: String) : Resource.Error<T>(message)

internal val Resource.Error<*>.syncRecovery: SyncRecovery
    get() = (this as? SyncError<*>)?.recovery ?: SyncRecovery.BACKOFF
