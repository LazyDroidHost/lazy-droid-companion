package io.github.lazydroidhost.companion.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Whether the app may talk to a phone on the network this device is on now. With plain http, others on the network could read the key,
 * so the user has to say yes once for each network. That is only kept in memory: after a start of the app, it asks again.
 */
class NetworkGate {
    /** What the user said yes to: this [address], on this [network]. With another one of either, it no longer counts. */
    data class Approved(val address: String, val network: Long)

    private val _approvals = MutableStateFlow<Map<String, Approved>>(emptyMap())

    /** By [Phone.id]. */
    val approvals: StateFlow<Map<String, Approved>> = _approvals.asStateFlow()

    /** [network] is the handle that Android gives the network, or null without one. Nobody can read along with HTTPS or on this device itself. */
    fun allowed(phone: Phone, network: Long?): Boolean =
        !Address.isOpen(phone.address) || network != null && approvals.value[phone.id] == Approved(phone.address, network)

    fun approve(phone: Phone, network: Long?) {
        if (network != null && Address.isOpen(phone.address)) _approvals.update { it + (phone.id to Approved(phone.address, network)) }
    }

    fun forget(id: String) = _approvals.update { it - id }
}
