package com.btvplayer.tv.alerts

import com.btvplayer.tv.data.DynamicAlert
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object AlertBus {
    private val _alerts = MutableSharedFlow<DynamicAlert>(extraBufferCapacity = 8)
    val alerts = _alerts.asSharedFlow()

    fun emit(alert: DynamicAlert) {
        _alerts.tryEmit(alert)
    }
}
