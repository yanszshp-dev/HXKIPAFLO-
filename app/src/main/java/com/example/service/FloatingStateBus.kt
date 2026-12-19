package com.example.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class GuardEvent(
    val message: String,
    val sourcePackage: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isRisk: Boolean = true
)

data class SafeReplyLog(
    val sender: String,
    val incoming: String,
    val isSafe: Boolean,
    val replyOrReason: String,
    val timestamp: Long = System.currentTimeMillis()
)

sealed interface FloatingCommand {
    data class OpenBrowser(val url: String) : FloatingCommand
    data object OpenCalculator : FloatingCommand
    data object OpenNotes : FloatingCommand
    data object OpenAi : FloatingCommand
    data object OpenTranslate : FloatingCommand
    data class StartCrop(val mode: String) : FloatingCommand // "text" or "image"
    data object OpenDownloader : FloatingCommand
    data object TogglePanel : FloatingCommand
    data object ApplyStealth : FloatingCommand
}

object FloatingStateBus {
    private val _serviceConnected = MutableStateFlow(false)
    val serviceConnected: StateFlow<Boolean> = _serviceConnected.asStateFlow()

    private val _autoTranslateSubtitle = MutableStateFlow<Pair<String, String>?>(null) // translated to pronunciation
    val autoTranslateSubtitle: StateFlow<Pair<String, String>?> = _autoTranslateSubtitle.asStateFlow()

    private val _guardEvents = MutableStateFlow<List<GuardEvent>>(emptyList())
    val guardEvents: StateFlow<List<GuardEvent>> = _guardEvents.asStateFlow()

    private val _replyLogs = MutableStateFlow<List<SafeReplyLog>>(emptyList())
    val replyLogs: StateFlow<List<SafeReplyLog>> = _replyLogs.asStateFlow()

    private val _commandFlow = MutableStateFlow<FloatingCommand?>(null)
    val commandFlow: StateFlow<FloatingCommand?> = _commandFlow.asStateFlow()

    fun setServiceConnected(connected: Boolean) {
        _serviceConnected.value = connected
    }

    fun updateAutoTranslate(translated: String, pronunciation: String) {
        _autoTranslateSubtitle.value = translated to pronunciation
    }

    fun addGuardEvent(event: GuardEvent) {
        _guardEvents.value = (listOf(event) + _guardEvents.value).take(20)
    }

    fun addReplyLog(log: SafeReplyLog) {
        _replyLogs.value = (listOf(log) + _replyLogs.value).take(20)
    }

    fun sendCommand(cmd: FloatingCommand) {
        _commandFlow.value = cmd
    }

    fun clearCommand() {
        _commandFlow.value = null
    }
}
