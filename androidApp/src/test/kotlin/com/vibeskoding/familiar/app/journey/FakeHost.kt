package com.vibeskoding.familiar.app.journey

import java.nio.file.Path
import java.util.concurrent.TimeUnit

private const val IMAGE = "fam-fakehost/debian-12:openssh-9.2p1"
private const val STUB = "/opt/familiar/fakehost/stub"
private const val HOST_KEY = "/etc/fakehost/hostkeys/ssh_host_ed25519_key.pub"
private const val COMMAND_SECONDS = 60L
private const val TRIES = 100
private const val PAUSE_MILLIS = 200L
private const val NAME_BYTES = 4
private const val HEX = 16

/** What sshd needs and nothing else. It records each login on a terminal, and ends the connection when it may not. */
private val CAPABILITIES = listOf(
    "CHOWN", "DAC_OVERRIDE", "FOWNER", "SETUID", "SETGID", "SYS_CHROOT", "KILL", "NET_BIND_SERVICE", "AUDIT_WRITE",
)

/**
 * One container of `fakehost/`: a real OpenSSH server and the stub of the agent command, which draws its screens in a
 * terminal of its own. It runs the stub of this worktree, not the one the image was built with. [close] removes it.
 */
internal class FakeHost private constructor(private val name: String) : AutoCloseable {
    val port: Int by lazy { docker("port", name, "22/tcp").substringAfterLast(':').trim().toInt() }

    /** The type and the key of the server, as `ssh-ed25519 AAAA…`. */
    val hostKey: String by lazy {
        eventually("a host key") {
            // Only root may look into that folder.
            docker("exec", name, "sh", "-c", "cat $HOST_KEY 2>/dev/null || true").takeIf(String::isNotBlank)
        }
    }

    /** Runs [script] as the test user with a login profile and returns what it prints. */
    fun sh(script: String, input: String = ""): String =
        docker("exec", "--interactive", "--user", USER, name, "bash", "-lc", script, input = input)

    /** Lets every later turn answer with [text], in which `{{prompt}}` is the message. */
    fun answers(text: String) {
        val scenario = """{"schema":1,"name":"answer","description":"","permissionMode":"default",""" +
            """"steps":[{"op":"say","text":"$text"}]}"""
        docker(
            "exec",
            "--interactive",
            name,
            "sh",
            "-c",
            "cat > $STUB/scenarios/answer.json",
            input = scenario,
        )
        sh("echo answer > ~/.fake-claude/scenario")
    }

    /** Lets every later turn first ask [question], with [options] to choose from. */
    fun asks(question: String, options: List<String>) {
        val labels = options.joinToString(",") { """{"label":"$it","description":""}""" }
        val scenario = """{"schema":1,"name":"asks","description":"","permissionMode":"default","steps":[""" +
            """{"op":"ask","questions":[{"question":"$question","options":[$labels]}]},{"op":"say","text":"Going on"}]}"""
        docker("exec", "--interactive", name, "sh", "-c", "cat > $STUB/scenarios/asks.json", input = scenario)
        sh("echo asks > ~/.fake-claude/scenario")
    }

    /** What the terminals of the sessions received, one JSON object for each event. */
    fun terminalEvents(): List<String> = sh("cat ~/.fake-claude/tui-events.jsonl 2>/dev/null || true").trim().lines()

    override fun close() {
        docker("rm", "--force", "--volumes", name)
    }

    companion object {
        const val USER = "famtest"

        /** Starts a computer that lets the owner of [authorizedKey] in. [repository] is the root of this worktree. */
        fun start(repository: Path, authorizedKey: String): FakeHost {
            val name = "fam-fakehost-journey-" +
                java.security.SecureRandom().generateSeed(NAME_BYTES).joinToString("") {
                    it.toUByte().toString(HEX).padStart(2, '0')
                }
            docker(
                "run", "--detach", "--name", name, "--label", "fam-fakehost=1", "--publish", "127.0.0.1::22",
                "--cap-drop", "ALL", *CAPABILITIES.flatMap { listOf("--cap-add", it) }.toTypedArray(),
                "--security-opt", "no-new-privileges", "--pids-limit", "256", "--memory", "256m",
                "--env", "FAKEHOST_AUTHORIZED_KEY=$authorizedKey", IMAGE,
            )
            return FakeHost(name).also { host ->
                try {
                    docker("cp", "$repository/fakehost/stub", "$name:/opt/familiar/fakehost/")
                    host.sh("mkdir -p ~/.fake-claude ~/work && touch ~/.fake-claude/terminal")
                } catch (failed: IllegalStateException) {
                    host.close()
                    throw failed
                }
            }
        }

        /** Asks [read] until it answers, for at most [TRIES] times [PAUSE_MILLIS]. */
        fun <T : Any> eventually(what: String, read: () -> T?): T {
            repeat(TRIES) {
                read()?.let { return it }
                Thread.sleep(PAUSE_MILLIS)
            }
            error("$what did not come")
        }

        private fun docker(vararg arguments: String, input: String = ""): String {
            val process = ProcessBuilder("docker", *arguments).redirectErrorStream(true).start()
            process.outputStream.bufferedWriter().use { it.write(input) }
            val text = process.inputStream.bufferedReader().readText()
            check(process.waitFor(COMMAND_SECONDS, TimeUnit.SECONDS)) { "docker ${arguments.first()} does not end" }
            check(process.exitValue() == 0) { "docker ${arguments.first()} failed: $text" }
            return text
        }
    }
}
