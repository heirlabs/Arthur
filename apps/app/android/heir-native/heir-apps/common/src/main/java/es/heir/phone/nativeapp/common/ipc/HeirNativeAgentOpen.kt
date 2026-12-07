package es.heir.phone.nativeapp.common.ipc

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Parcel
import android.os.RemoteException
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Shared contract for signature-protected `es.heir.phone.action.AGENT_OPEN` deep links
 * (`heir://<view>/<path>?...`) and `IHeirActionCallback` oneway replies.
 */
object HeirAgentOpenContract {
    const val ACTION_AGENT_OPEN: String = "es.heir.phone.action.AGENT_OPEN"
    const val SCHEME_HEIR: String = "heir"
    const val EXTRA_CLAIM_ID: String = "heir.claimId"
    const val EXTRA_TICKET: String = "heir.ticket"
    const val EXTRA_NONCE: String = "heir.nonce"
    const val EXTRA_PAYLOAD: String = "heir.payload"
    const val EXTRA_CALLBACK: String = "heir.callback"
    const val EXTRA_INTERNAL_HANDOFF: String = "heir.native.internal.handoff"

    const val ACTION_CALLBACK_DESCRIPTOR: String = "es.heir.phone.ipc.IHeirActionCallback"
    const val TRANSACTION_CALLBACK_ON_RESULT: Int = IBinder.FIRST_CALL_TRANSACTION + 0
    const val MAX_INTENT_PAYLOAD_BYTES: Int = 32_768

    const val FAIL_UNAUTHORIZED: String = "Unauthorized"
    const val FAIL_TOO_LARGE: String = "TooLarge"
    const val FAIL_NOT_READY: String = "NotReady"
    const val FAIL_BROKEN: String = "Broken"
    const val FAIL_ROUTE_REFUSED: String = "RouteRefused"
}

/** Parsed target extracted from a verified `heir://<host>/<path>?<query>` deep link. */
data class AgentOpenTarget(
    val host: String,
    val pathSegments: List<String>,
    val queryParams: Map<String, String>,
    val payloadJson: String?,
) {
    fun firstSegment(): String? = pathSegments.firstOrNull()?.takeIf { it.isNotBlank() }

    fun secondSegment(): String? = pathSegments.getOrNull(1)?.takeIf { it.isNotBlank() }

    fun query(vararg keys: String): String? {
        for (key in keys) {
            val value = queryParams[key]?.trim()
            if (!value.isNullOrEmpty()) return value
        }
        return null
    }

    fun payloadString(vararg keys: String): String? =
        BinderJsonCodec.extractStringField(payloadJson, *keys)

    fun queryOrPayload(vararg keys: String): String? =
        query(*keys) ?: payloadString(*keys)
}

/** Pure-Kotlin parser and validator for verified `ACTION_AGENT_OPEN` `heir://` URIs. */
object HeirAgentOpenRouter {
    private val VALID_HOST_PATTERN = Regex("^[a-z0-9][a-z0-9._-]*$")

    fun parse(rawUri: String?, payloadJson: String? = null): AgentOpenTarget? {
        val trimmed = rawUri?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (!HeirAgentOpenContract.SCHEME_HEIR.equals(parsed.scheme, ignoreCase = true)) {
            return null
        }
        if (parsed.rawUserInfo != null || parsed.port != -1) {
            return null
        }
        val rawHost = parsed.host
            ?: parsed.rawAuthority?.takeIf { auth ->
                auth.isNotEmpty() && !auth.contains('@') && !auth.contains(':')
            }
        val host = rawHost?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (host.isEmpty() || !VALID_HOST_PATTERN.matches(host)) return null
        if (payloadJson != null &&
            payloadJson.toByteArray(StandardCharsets.UTF_8).size > HeirAgentOpenContract.MAX_INTENT_PAYLOAD_BYTES
        ) {
            return null
        }
        val segments = parsed.rawPath
            .orEmpty()
            .split('/')
            .filter { it.isNotEmpty() }
            .map { decodeComponent(it) }
            .filter { it.isNotEmpty() }
        val query = parseQuery(parsed.rawQuery)
        return AgentOpenTarget(
            host = host,
            pathSegments = segments,
            queryParams = query,
            payloadJson = payloadJson,
        )
    }

    fun hostMatchesView(host: String, expectedView: String): Boolean {
        val normalizedHost = host.trim().lowercase(Locale.ROOT)
        val normalizedView = expectedView.trim().lowercase(Locale.ROOT)
        return normalizedHost == normalizedView || normalizedHost == "native_$normalizedView"
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            val key = decodeComponent(if (eq >= 0) pair.substring(0, eq) else pair).trim()
            if (key.isEmpty()) continue
            val value = if (eq >= 0) decodeComponent(pair.substring(eq + 1)) else ""
            out[key] = value
        }
        return out
    }

    private fun decodeComponent(raw: String): String =
        runCatching { URLDecoder.decode(raw, StandardCharsets.UTF_8.name()) }.getOrDefault(raw)
}

fun interface AgentOpenReplySink {
    fun onResult(claimId: String, switched: Boolean, resultJson: String?, errorCode: String?)
}

/**
 * Single-use process-private record minted exclusively by [HeirNativeAgentOpenActivity]
 * after verifying HeirCore signing certificate and API 34+ caller identity.
 */
class VerifiedAgentOpen(
    val uri: String,
    val claimId: String?,
    val ticket: Int,
    val nonce: String?,
    val payload: String?,
    private val replySink: AgentOpenReplySink? = null,
) {
    private val replied = AtomicBoolean(false)

    fun parseTarget(): AgentOpenTarget? = HeirAgentOpenRouter.parse(uri, payload)

    fun reply(switched: Boolean, resultJson: String? = null, errorCode: String? = null): Boolean {
        if (!replied.compareAndSet(false, true)) return false
        val sink = replySink ?: return false
        runCatching {
            sink.onResult(claimId.orEmpty(), switched, resultJson, errorCode)
        }
        return true
    }
}

/**
 * Signature-permission-guarded entry trampoline for `es.heir.phone.action.AGENT_OPEN`
 * shared by the four flagship pure-native Heir apps. Verifies HeirCore caller identity
 * fail-closed and forwards verified requests in-process via a single-use handoff token.
 */
class HeirNativeAgentOpenActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            handleIncoming(intent)
        } finally {
            finish()
        }
    }

    private fun handleIncoming(incoming: Intent?) {
        if (incoming == null || incoming.action != HeirAgentOpenContract.ACTION_AGENT_OPEN) return
        val claimId = incoming.getStringExtra(HeirAgentOpenContract.EXTRA_CLAIM_ID)
        val callbackSink = extractCallbackSink(incoming.extras)
        if (!isVerifiedCoreCaller()) {
            deliverReply(callbackSink, claimId, false, null, HeirAgentOpenContract.FAIL_UNAUTHORIZED)
            return
        }
        val rawUri = incoming.dataString?.trim().orEmpty()
        if (HeirAgentOpenRouter.parse(rawUri, null) == null) {
            deliverReply(callbackSink, claimId, false, null, HeirAgentOpenContract.FAIL_ROUTE_REFUSED)
            return
        }
        val payload = incoming.getStringExtra(HeirAgentOpenContract.EXTRA_PAYLOAD)
        if (payload != null &&
            payload.toByteArray(StandardCharsets.UTF_8).size > HeirAgentOpenContract.MAX_INTENT_PAYLOAD_BYTES
        ) {
            deliverReply(callbackSink, claimId, false, null, HeirAgentOpenContract.FAIL_TOO_LARGE)
            return
        }
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch == null) {
            deliverReply(callbackSink, claimId, false, null, HeirAgentOpenContract.FAIL_NOT_READY)
            return
        }
        val token = enqueueHandoff(
            VerifiedAgentOpen(
                uri = rawUri,
                claimId = claimId,
                ticket = incoming.getIntExtra(HeirAgentOpenContract.EXTRA_TICKET, 0),
                nonce = incoming.getStringExtra(HeirAgentOpenContract.EXTRA_NONCE),
                payload = payload,
                replySink = callbackSink,
            ),
        )
        launch.action = HeirAgentOpenContract.ACTION_AGENT_OPEN
        launch.data = incoming.data
        launch.putExtra(HeirAgentOpenContract.EXTRA_INTERNAL_HANDOFF, token)
        launch.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP,
        )
        val started = runCatching {
            startActivity(launch)
            true
        }.getOrDefault(false)
        if (!started) {
            consumeHandoffToken(token)
            deliverReply(callbackSink, claimId, false, null, HeirAgentOpenContract.FAIL_BROKEN)
        }
    }

    private fun isVerifiedCoreCaller(): Boolean {
        val signatureMatch = runCatching {
            packageManager.checkSignatures(packageName, HeirBinderContract.CORE_PACKAGE) ==
                PackageManager.SIGNATURE_MATCH
        }.getOrDefault(false)
        if (!signatureMatch) return false
        if (Build.VERSION.SDK_INT >= 34) {
            return launchedFromPackage == HeirBinderContract.CORE_PACKAGE
        }
        return true
    }

    companion object {
        private const val HANDOFF_TTL_MS: Long = 30_000L
        private const val MAX_PENDING_HANDOFFS: Int = 16

        private data class PendingEntry(
            val verified: VerifiedAgentOpen,
            val createdAtMs: Long,
        )

        private val pendingHandoffs = ConcurrentHashMap<String, PendingEntry>()

        fun enqueueHandoff(verified: VerifiedAgentOpen, nowMs: Long = System.currentTimeMillis()): String {
            evictStaleLocked(nowMs)
            val token = UUID.randomUUID().toString()
            pendingHandoffs[token] = PendingEntry(verified, nowMs)
            return token
        }

        fun consumeHandoffToken(token: String?, nowMs: Long = System.currentTimeMillis()): VerifiedAgentOpen? {
            if (token.isNullOrEmpty()) return null
            val entry = pendingHandoffs.remove(token) ?: return null
            if (nowMs - entry.createdAtMs > HANDOFF_TTL_MS) {
                entry.verified.reply(false, null, HeirAgentOpenContract.FAIL_NOT_READY)
                return null
            }
            return entry.verified
        }

        private fun evictStaleLocked(nowMs: Long) {
            val iterator = pendingHandoffs.entries.iterator()
            while (iterator.hasNext()) {
                val item = iterator.next()
                if (nowMs - item.value.createdAtMs > HANDOFF_TTL_MS) {
                    iterator.remove()
                    item.value.verified.reply(false, null, HeirAgentOpenContract.FAIL_NOT_READY)
                }
            }
            while (pendingHandoffs.size >= MAX_PENDING_HANDOFFS) {
                val oldest = pendingHandoffs.entries.minByOrNull { it.value.createdAtMs } ?: break
                if (pendingHandoffs.remove(oldest.key, oldest.value)) {
                    oldest.value.verified.reply(false, null, HeirAgentOpenContract.FAIL_NOT_READY)
                }
            }
        }

        fun consumeHandoff(intent: Intent?): VerifiedAgentOpen? {
            if (intent == null || intent.action != HeirAgentOpenContract.ACTION_AGENT_OPEN) {
                return null
            }
            val token = intent.getStringExtra(HeirAgentOpenContract.EXTRA_INTERNAL_HANDOFF)
            intent.removeExtra(HeirAgentOpenContract.EXTRA_INTERNAL_HANDOFF)
            return consumeHandoffToken(token)
        }

        private fun extractCallbackSink(extras: Bundle?): AgentOpenReplySink? {
            val binder = extras?.getBinder(HeirAgentOpenContract.EXTRA_CALLBACK) ?: return null
            return AgentOpenReplySink { claimId, switched, resultJson, errorCode ->
                sendBinderCallback(binder, claimId, switched, resultJson, errorCode)
            }
        }

        private fun deliverReply(
            sink: AgentOpenReplySink?,
            claimId: String?,
            switched: Boolean,
            resultJson: String?,
            errorCode: String?,
        ) {
            if (sink == null) return
            runCatching { sink.onResult(claimId.orEmpty(), switched, resultJson, errorCode) }
        }

        private fun sendBinderCallback(
            binder: IBinder,
            claimId: String,
            switched: Boolean,
            resultJson: String?,
            errorCode: String?,
        ) {
            val data = Parcel.obtain()
            try {
                data.writeInterfaceToken(HeirAgentOpenContract.ACTION_CALLBACK_DESCRIPTOR)
                data.writeString(claimId)
                data.writeInt(if (switched) 1 else 0)
                data.writeString(resultJson)
                data.writeString(errorCode)
                binder.transact(
                    HeirAgentOpenContract.TRANSACTION_CALLBACK_ON_RESULT,
                    data,
                    null,
                    IBinder.FLAG_ONEWAY,
                )
            } catch (_: RemoteException) {
            } catch (_: RuntimeException) {
            } finally {
                data.recycle()
            }
        }
    }
}
