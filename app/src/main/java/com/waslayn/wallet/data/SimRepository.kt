package com.waslayn.wallet.data

import android.content.Context
import com.waslayn.wallet.domain.SimState
import com.waslayn.wallet.domain.SimTransaction
import com.waslayn.wallet.domain.TransferEngine
import com.waslayn.wallet.domain.TransferIntent
import com.waslayn.wallet.domain.TransferIntentStatus
import com.waslayn.wallet.domain.TransferResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local simulation ledger. Single JSON file in filesDir, guarded by one lock.
 *
 * Idempotency rules (Phase 1 acceptance P20/P21):
 *  - A transfer is only deducted inside [completeTransfer], exactly once.
 *  - Repeating a completed idempotency key returns the stored result, no new deduction.
 *  - An intent in EXECUTING state survives process death; it is resolved by
 *    re-checking the same intent, never by creating a new transfer.
 */
@Singleton
class SimRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val lock = Any()
    private val _state = MutableStateFlow(loadLocked())
    val state: StateFlow<SimState> = _state.asStateFlow()

    fun current(): SimState = _state.value

    /** Stores the review intent before any execution attempt. */
    fun saveIntent(intent: TransferIntent) {
        synchronized(lock) {
            val updated = _state.value.copy(pendingIntent = intent)
            saveLocked(updated)
            _state.value = updated
        }
    }

    fun markExecuting(intentId: String) {
        synchronized(lock) {
            val current = _state.value
            val intent = current.pendingIntent?.takeIf { it.id == intentId } ?: return
            if (intent.status != TransferIntentStatus.CREATED) return
            val updated = current.copy(
                pendingIntent = intent.copy(status = TransferIntentStatus.EXECUTING),
            )
            saveLocked(updated)
            _state.value = updated
        }
    }

    /**
     * Atomically applies the deduction and stores the result.
     * Returns the existing result if this idempotency key already completed.
     */
    fun completeTransfer(
        intent: TransferIntent,
        nowMillis: Long,
    ): TransferResult {
        synchronized(lock) {
            val current = _state.value
            current.lastResult?.takeIf {
                it.idempotencyKey == intent.idempotencyKey
            }?.let { return it }

            val result = TransferResult(
                success = true,
                reference = intent.reference,
                recipientDigits = intent.recipientDigits,
                amount = intent.amount,
                fee = intent.fee,
                reason = null,
                createdAtMillis = nowMillis,
                idempotencyKey = intent.idempotencyKey,
            )
            val transaction = SimTransaction(
                id = intent.id,
                recipientDigits = intent.recipientDigits,
                amount = intent.amount,
                fee = intent.fee,
                reference = intent.reference,
                createdAtMillis = nowMillis,
            )
            val updated = current.copy(
                available = current.available - intent.amount - intent.fee,
                transactions = current.transactions + transaction,
                pendingIntent = intent.copy(status = TransferIntentStatus.COMPLETED),
                lastResult = result,
            )
            saveLocked(updated)
            _state.value = updated
            return result
        }
    }

    /** Records a failure for an intent without touching balances. */
    fun failIntent(intent: TransferIntent, reason: TransferEngine.ValidationReason): TransferResult {
        synchronized(lock) {
            val current = _state.value
            current.lastResult?.takeIf {
                it.idempotencyKey == intent.idempotencyKey && !it.success
            }?.let { return it }
            val result = TransferResult(
                success = false,
                reference = null,
                recipientDigits = intent.recipientDigits,
                amount = intent.amount,
                fee = intent.fee,
                reason = reason,
                createdAtMillis = System.currentTimeMillis(),
                idempotencyKey = intent.idempotencyKey,
            )
            val updated = current.copy(
                pendingIntent = intent.copy(status = TransferIntentStatus.FAILED),
                lastResult = result,
            )
            saveLocked(updated)
            _state.value = updated
            return result
        }
    }

    /** Clears a finished intent so a new send can start cleanly. Balances are kept. */
    fun clearPendingIntent() {
        synchronized(lock) {
            val current = _state.value
            if (current.pendingIntent == null) return
            val updated = current.copy(pendingIntent = null)
            saveLocked(updated)
            _state.value = updated
        }
    }

    /** Resets only the demo ledger (used by tests / future owner review). */
    fun resetDemo() {
        synchronized(lock) {
            val fresh = SimState()
            saveLocked(fresh)
            _state.value = fresh
        }
    }

    // ---- persistence ----

    private fun file() = java.io.File(context.filesDir, "waslayn_sim.json")

    private fun loadLocked(): SimState {
        return try {
            val text = file().readText()
            if (text.isBlank()) SimState() else parse(text)
        } catch (_: Exception) {
            SimState()
        }
    }

    private fun saveLocked(state: SimState) {
        try {
            val tmp = java.io.File(context.filesDir, "waslayn_sim.tmp")
            tmp.writeText(serialize(state))
            tmp.renameTo(file())
        } catch (_: Exception) {
            // Simulation must never crash the UI; in-memory state remains authoritative.
        }
    }

    private fun serialize(state: SimState): String {
        val root = JSONObject().apply {
            put("available", state.available)
            put("reserved", state.reserved)
            val txArray = JSONArray()
            state.transactions.forEach { tx ->
                txArray.put(JSONObject().apply {
                    put("id", tx.id)
                    put("recipientDigits", tx.recipientDigits)
                    put("amount", tx.amount)
                    put("fee", tx.fee)
                    put("reference", tx.reference)
                    put("createdAtMillis", tx.createdAtMillis)
                })
            }
            put("transactions", txArray)
            state.pendingIntent?.let { put("pendingIntent", intentJson(it)) }
                ?: put("pendingIntent", JSONObject.NULL)
            state.lastResult?.let { put("lastResult", resultJson(it)) }
                ?: put("lastResult", JSONObject.NULL)
        }
        return root.toString()
    }

    private fun intentJson(i: TransferIntent): JSONObject = JSONObject().apply {
        put("id", i.id)
        put("recipientDigits", i.recipientDigits)
        put("amount", i.amount)
        put("fee", i.fee)
        put("createdAtMillis", i.createdAtMillis)
        put("idempotencyKey", i.idempotencyKey)
        put("reference", i.reference)
        put("status", i.status.name)
    }

    private fun resultJson(r: TransferResult): JSONObject = JSONObject().apply {
        put("success", r.success)
        r.reference?.let { put("reference", it) } ?: put("reference", JSONObject.NULL)
        put("recipientDigits", r.recipientDigits)
        put("amount", r.amount)
        put("fee", r.fee)
        r.reason?.let { put("reason", it.name) } ?: put("reason", JSONObject.NULL)
        put("createdAtMillis", r.createdAtMillis)
        put("idempotencyKey", r.idempotencyKey)
    }

    private fun parse(text: String): SimState {
        val root = JSONObject(text)
        val txArray = root.optJSONArray("transactions")
        val transactions = mutableListOf<SimTransaction>()
        if (txArray != null) {
            for (i in 0 until txArray.length()) {
                val o = txArray.getJSONObject(i)
                transactions += SimTransaction(
                    id = o.getString("id"),
                    recipientDigits = o.getString("recipientDigits"),
                    amount = o.getLong("amount"),
                    fee = o.getLong("fee"),
                    reference = o.getString("reference"),
                    createdAtMillis = o.getLong("createdAtMillis"),
                )
            }
        }
        val pending = root.optJSONObject("pendingIntent")?.let { o ->
            TransferIntent(
                id = o.getString("id"),
                recipientDigits = o.getString("recipientDigits"),
                amount = o.getLong("amount"),
                fee = o.getLong("fee"),
                createdAtMillis = o.getLong("createdAtMillis"),
                idempotencyKey = o.getString("idempotencyKey"),
                reference = o.getString("reference"),
                status = runCatching { TransferIntentStatus.valueOf(o.getString("status")) }
                    .getOrDefault(TransferIntentStatus.CREATED),
            )
        }
        val last = root.optJSONObject("lastResult")?.let { o ->
            TransferResult(
                success = o.getBoolean("success"),
                reference = o.optString("reference").takeIf { it.isNotEmpty() },
                recipientDigits = o.getString("recipientDigits"),
                amount = o.getLong("amount"),
                fee = o.getLong("fee"),
                reason = o.optString("reason").takeIf { it.isNotEmpty() }
                    ?.let { runCatching { TransferEngine.ValidationReason.valueOf(it) }.getOrNull() },
                createdAtMillis = o.getLong("createdAtMillis"),
                idempotencyKey = o.optString("idempotencyKey"),
            )
        }
        return SimState(
            available = root.optLong("available", TransferEngine.INITIAL_AVAILABLE),
            reserved = root.optLong("reserved", TransferEngine.INITIAL_RESERVED),
            transactions = transactions,
            pendingIntent = pending,
            lastResult = last,
        )
    }
}
