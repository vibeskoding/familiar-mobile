package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.signing.Sha256
import kotlin.test.assertNotNull

internal const val SESSION = "7b0c1a52-9f3e-4d21-8a77-0123456789ab"
internal const val REQUEST_ID = "0123456789abcdef0123456789abcdef"
internal const val NPM_RULE = """[{"type":"addRules","rules":[{"toolName":"Bash","ruleContent":"npm test:*"}],""" +
    """"behavior":"allow","destination":"localSettings"}]"""

private const val HASH_BYTES = 32
private const val INT_BYTES = 4
private const val BYTE_BITS = 8

/** Not a real hash: 32 bytes that change with the text, enough for tests that only compare. */
internal val fakeSha256 = Sha256 { bytes ->
    ByteArray(HASH_BYTES) { (bytes.contentHashCode() shr it % INT_BYTES * BYTE_BITS).toByte() }
}

internal fun requestText(
    tool: String = "Bash",
    input: String = """{"command":"npm test"}""",
    extra: String = "",
): String = """{"session_id":"$SESSION","cwd":"/srv/app","permission_mode":"default",""" +
    """"tool_name":"$tool","tool_input":$input$extra}"""

internal fun read(text: String): ApprovalRequest? = read(text.encodeToByteArray())

internal fun read(bytes: ByteArray): ApprovalRequest? =
    RequestReader(fakeSha256).read(RequestTicket(computerId = 1, id = REQUEST_ID, receivedAtMillis = 5), bytes)

internal fun request(text: String): ApprovalRequest = assertNotNull(read(text), text)
