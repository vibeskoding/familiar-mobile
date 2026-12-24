package com.vibeskoding.familiar.app.adapter.approvals

import com.vibeskoding.familiar.adapter.cli.hooks.HookRecords
import com.vibeskoding.familiar.adapter.cli.hooks.HookSource
import com.vibeskoding.familiar.adapter.cli.hooks.HostHookPackages
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.approval.CardsState
import com.vibeskoding.familiar.host.approval.InstallError
import com.vibeskoding.familiar.host.approval.InstallPlan
import com.vibeskoding.familiar.host.approval.PlannedUse
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.security.AnswerKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.util.UUID
import kotlin.io.path.appendText
import kotlin.io.path.deleteExisting
import kotlin.io.path.exists
import kotlin.io.path.readBytes
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Consent, install, drift and removal (TE-27, TE-28, TE-161) with the real scripts in a scratch home. */
class HookPackagesTest {
    private val computer = ShellComputer(SETTINGS)
    private val phone = Phone(computer)

    @AfterTest
    fun close() {
        assertEquals(0, computer.running())
        computer.delete()
    }

    private suspend fun Phone.installed(confirmed: Set<String> = emptySet()): InstallPlan {
        val plan = assertNotNull(packages.plan(ID).getOrNull())
        assertEquals(null, packages.install(plan, confirmed).errorOrNull())
        return plan
    }

    @Test
    fun aPlanWritesNothingAndTellsNoSecret() = runBlocking {
        val before = computer.contents()
        val plan = assertNotNull(phone.packages.plan(ID).getOrNull())
        assertEquals(before, computer.contents())
        assertEquals("${computer.settingsFile}", plan.settingsPath)
        assertTrue(plan.entries.any { it.startsWith("hooks.PermissionRequest: ") })
        assertFalse("CANARY" in "$plan")
    }

    @Test
    fun installAndUninstallLeaveEveryOtherByteOfTheSettings() = runBlocking {
        phone.installed()
        assertEquals(CardsState.Watching, phone.packages.state(ID).first())
        assertTrue("familiar-hook" in computer.settingsFile.readText())
        val hook = computer.config.resolve("familiar/hooks/current/familiar-hook")
        assertEquals("r-x------", PosixFilePermissions.toString(Files.getPosixFilePermissions(hook)))
        assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(hook.parent)))
        val backups = computer.contents().filterKeys { "/familiar/backup/" in it }
        assertEquals(listOf(SETTINGS), backups.values.toList())
        assertFalse("CANARY" in phone.stored(), "the phone keeps nothing of the settings")

        computer.settingsFile.writeText(computer.settingsFile.readText().replace("\"theme\": 1", "\"theme\": 2"))
        assertEquals(null, phone.packages.uninstall(ID).errorOrNull())
        assertEquals(SETTINGS.replace("\"theme\": 1", "\"theme\": 2"), computer.settingsFile.readText())
        assertFalse(computer.config.resolve("familiar/hooks").exists())
        assertEquals(CardsState.Off(declined = false), phone.packages.state(ID).first())
    }

    @Test
    fun thePlanNamesEverythingAnInstallAddsAndNothingElse() = runBlocking {
        val before = computer.contents().keys
        val plan = phone.installed()
        val added = (computer.contents().keys - before).map { "${computer.root.resolve(it)}" }
        val named = plan.files.map { it.path } + plan.backupFolder
        // The bundle is there twice: in its folder and through the link to the current one, which is not followed.
        assertEquals(emptyList(), added.filterNot { file -> named.any { file == it || file.startsWith("$it/") } })
        assertEquals(PlannedUse.entries, plan.files.map { it.use })
        assertTrue(plan.files.all { Path.of(it.path).exists(LinkOption.NOFOLLOW_LINKS) })
        assertEquals(emptyList(), plan.replaced)
        assertEquals(plan.entries.toSet(), assertNotNull(phone.packages.plan(ID).getOrNull()).replaced.toSet())
    }

    @Test
    fun theCopyIsOfferedOnlyWhenItDiffersFromWhatARemovalLeaves() = runBlocking {
        phone.installed()
        assertEquals(Outcome.Success(null), phone.packages.backup(ID))
        computer.settingsFile.writeText(computer.settingsFile.readText().replace("\"theme\": 1", "\"theme\": 2"))
        // A later install copies a file that has our entries already: that copy is never the one to put back.
        phone.installed()
        val later = computer.config.resolve("familiar/backup/settings.20991231T235959Z.json")
        later.writeText(computer.settingsFile.readText())
        val offer = assertNotNull(phone.packages.backup(ID).getOrNull())
        assertEquals("${computer.settingsFile}", offer.settingsPath)
        assertFalse("CANARY" in "$offer")
        assertEquals(null, phone.packages.uninstall(ID, offer).errorOrNull())
        assertEquals(SETTINGS, computer.settingsFile.readText())
        assertFalse(computer.config.resolve("familiar/hooks").exists())
        assertFalse(computer.config.resolve("familiar/backup/next").exists())
        assertEquals(CardsState.Off(declined = false), phone.packages.state(ID).first())
    }

    @Test
    fun aCopyDoesNotReplaceSettingsThatNobodySaw() = runBlocking {
        phone.installed()
        val edited = computer.settingsFile.readText().replace("\"theme\": 1", "\"theme\": 2")
        computer.settingsFile.writeText(edited)
        val offer = assertNotNull(phone.packages.backup(ID).getOrNull())
        val again = edited.replace("\"theme\": 2", "\"theme\": 3")
        computer.settingsFile.writeText(again)
        assertEquals(InstallError.SettingsChanged, phone.packages.uninstall(ID, offer).errorOrNull())
        val crafted = listOf(offer.copy(name = "../../x"), offer.copy(name = "settings.\$(id).json"))
        crafted.forEach { assertIs<InstallError.Host>(phone.packages.uninstall(ID, it).errorOrNull()) }
        assertEquals(again, computer.settingsFile.readText())
        phone.look()
        assertEquals(CardsState.Watching, phone.packages.state(ID).first())
    }

    @Test
    fun aComputerThatCannotBeReachedIsNotTakenForOneWithoutCards() = runBlocking {
        assertEquals(Outcome.Success(Unit), phone.packages.check(ID))
        assertEquals(CardsState.Off(declined = false), phone.packages.state(ID).first())
        phone.installed()
        phone.connections.links.clear()
        assertEquals(Outcome.Failure(HostError.NotConnected), phone.packages.check(ID))
        assertEquals(InstallError.Host(HostError.NotConnected), phone.packages.plan(ID).errorOrNull())
    }

    @Test
    fun aRenewalDoesNotAddASecondSet() = runBlocking {
        phone.installed()
        val once = computer.settingsFile.readText()
        phone.installed()
        assertEquals(once, computer.settingsFile.readText())
    }

    @Test
    fun settingsThatChangeInBetweenAreNotOverwritten() = runBlocking {
        val plan = assertNotNull(phone.packages.plan(ID).getOrNull())
        val other = SETTINGS.replace("1", "3")
        computer.beforeReplace = { path ->
            if (path.endsWith("settings.json")) computer.settingsFile.writeText(other)
        }
        assertEquals(InstallError.SettingsChanged, phone.packages.install(plan, emptySet()).errorOrNull())
        assertEquals(other, computer.settingsFile.readText())
    }

    @Test
    fun aComputerWhereCardsCannotWorkIsLeftAlone() = runBlocking {
        computer.settingsFile.writeText("""{"disableAllHooks":true}""")
        assertEquals(InstallError.HooksDisabled, phone.packages.plan(ID).errorOrNull())
        computer.settingsFile.writeText("{ not json")
        assertEquals(InstallError.SettingsUnreadable, phone.packages.plan(ID).errorOrNull())
        computer.settingsFile.writeText(SETTINGS)
        val elsewhere = computer.folder("home/other")
        computer.environment["CLAUDE_CONFIG_DIR"] = "$elsewhere"
        computer.userHome.resolve(".profile").writeText("export CLAUDE_CONFIG_DIR=${computer.config}\n")
        assertEquals(
            InstallError.TwoConfigFolders("$elsewhere", "${computer.config}"),
            phone.packages.plan(ID).errorOrNull(),
        )
        computer.environment.clear()
        computer.userHome.resolve(".profile").writeText("export CLAUDE_CONFIG_DIR=$elsewhere\n")
        assertEquals(
            InstallError.TwoConfigFolders("${computer.config}", "$elsewhere"),
            phone.packages.plan(ID).errorOrNull(),
        )
        assertFalse(computer.config.resolve("familiar").exists())
    }

    @Test
    fun aChangeOfAnyFileOfOursTurnsTheCardsOff() = runBlocking {
        val familiar = computer.config.resolve("familiar")
        val hook = familiar.resolve("hooks/current/familiar-hook")
        val changes = mapOf<String, () -> Unit>(
            "hook" to { rewrite(hook, hook.readBytes() + '\n'.code.toByte()) },
            "extra file beside the hook" to { hook.resolveSibling("awk").writeText("x") },
            "hidden file beside the hook" to { hook.resolveSibling(".x").writeText("x") },
            "manifest" to { familiar.resolve("host.json").appendText(" ") },
            "signers, one byte" to {
                val file = familiar.resolve("allowed_signers")
                file.writeText(file.readText().replaceFirst("namespaces=", "Namespaces="))
            },
            "signers, a line less" to {
                val file = familiar.resolve("allowed_signers")
                file.writeText(file.readText().lines().first() + "\n")
            },
            "current link" to {
                familiar.resolve("hooks/current").deleteExisting()
                Files.createSymbolicLink(familiar.resolve("hooks/current"), computer.folder("elsewhere"))
            },
            "settings entry" to {
                computer.settingsFile.writeText(computer.settingsFile.readText().replace("\"600\"", "\"601\""))
            },
            "deny rule" to {
                computer.settingsFile.writeText(computer.settingsFile.readText().replace("Edit(~", "Edit(~~"))
            },
            "hooks off" to {
                val text = computer.settingsFile.readText()
                computer.settingsFile.writeText(text.replaceFirst("{", """{"disableAllHooks":true,"""))
            },
        )
        for ((name, change) in changes) {
            phone.installed()
            assertTrue(computer.root.resolve("run/familiar/lease").exists(), name)
            change()
            phone.look()
            assertEquals(CardsState.Changed, phone.packages.state(ID).first(), name)
            assertFalse(computer.root.resolve("run/familiar/lease").exists(), name)
            computer.settingsFile.writeText(SETTINGS)
        }
    }

    /** The bundle is read-only, so a change has to replace it. */
    private fun rewrite(file: Path, bytes: ByteArray) {
        file.deleteExisting()
        Files.write(file, bytes)
    }

    @Test
    fun aSettingsFileThatAnotherToolWroteAnewIsNoChange() = runBlocking {
        phone.installed()
        val spaced = computer.settingsFile.readText().replace(""""args":[""", """"args": [   """) + "\n\n"
        computer.settingsFile.writeText(spaced)
        phone.look()
        assertEquals(CardsState.Watching, phone.packages.state(ID).first())
    }

    @Test
    fun aSecondPhoneNeedsTheConfirmationOfTheFirst() = runBlocking {
        phone.installed()
        val second = Phone(computer, name = "Tablet")
        val plan = assertNotNull(second.packages.plan(ID).getOrNull())
        assertEquals(listOf("Phone"), plan.otherPhones.map { it.name })
        second.installed(plan.otherPhones.map { it.fingerprint }.toSet())
        assertEquals(CardsState.Watching, second.packages.state(ID).first())

        phone.look()
        val added = assertIs<CardsState.NewPhones>(phone.packages.state(ID).first()).phones
        assertEquals(listOf("Tablet"), added.map { it.name })
        phone.packages.confirmPhones(ID, setOf("SHA256:wrong"))
        assertIs<CardsState.NewPhones>(phone.packages.state(ID).first())
        phone.packages.confirmPhones(ID, added.map { it.fingerprint }.toSet())
        assertEquals(CardsState.Watching, phone.packages.state(ID).first())
        second.look()
        assertEquals(CardsState.Watching, second.packages.state(ID).first())
    }

    @Test
    fun aSignerThatNobodyConfirmedIsShownAndDroppedByAReinstall() = runBlocking {
        phone.installed()
        val signers = computer.config.resolve("familiar/allowed_signers")
        val before = signers.readText()
        signers.appendText("* ssh-ed25519 AAAA planted\n")
        phone.look()
        val shown = assertIs<CardsState.NewPhones>(phone.packages.state(ID).first()).phones.single()
        assertEquals("* ssh-ed25519 AAAA planted", shown.fingerprint)
        phone.installed()
        assertEquals(before, signers.readText())
        assertEquals(CardsState.Watching, phone.packages.state(ID).first())
    }

    @Test
    fun aCommandBelowTheFloorTurnsTheCardsOffUntilItIsUpdated() = runBlocking {
        phone.isCliSupported.value = false
        assertNull(phone.packages.check(ID).errorOrNull())
        assertEquals(CardsState.CliTooOld(installed = false), phone.packages.state(ID).first())
        phone.isCliSupported.value = true
        phone.installed()
        phone.isCliSupported.value = false
        phone.look()
        assertEquals(CardsState.CliTooOld(installed = true), phone.packages.state(ID).first())
        phone.isCliSupported.value = true
        phone.look()
        assertEquals(CardsState.Watching, phone.packages.state(ID).first())
    }

    @Test
    fun aPhoneThatLostItsKeyIsNotPairedAnyMoreUntilItInstallsAgain() = runBlocking {
        phone.installed()
        phone.keys.renewApproveKey()
        phone.look()
        assertEquals(CardsState.Off(declined = false), phone.packages.state(ID).first())
        phone.installed()
        assertEquals(CardsState.Watching, phone.packages.state(ID).first())
        assertEquals(2, computer.config.resolve("familiar/allowed_signers").readText().lines().count { "Phone" in it })
    }

    /** Each line is accepted by `ssh-keygen` for a planted key, but tries to look like the known phone. */
    @Test
    fun aCraftedSignerLineNeverPassesForAKnownPhone() = runBlocking {
        phone.installed()
        val signers = computer.config.resolve("familiar/allowed_signers")
        val before = signers.readText()
        val known = before.lines().first()
        val (_, _, type, blob) = known.split(' ')
        val planted = SoftwareKeys().public(AnswerKey.Approve).keyFileFields()
        val crafted = listOf(
            "familiar-phone namespaces=\"familiar-decision $type $blob\" $planted Phone",
            """familiar-phone namespaces="familiar-decision",namespaces="x $blob" $planted Phone""",
            "familiar-phone namespaces=\"familiar-decision\"  $planted Phone",
            """familiar-phone namespaces="familiar-deny",namespaces="familiar-decision" $planted Phone""",
            "familiar-phone,x namespaces=\"familiar-decision\" $planted Phone",
            "familiar-phone namespaces=\"familiar-decision\" $type $blob= Phone",
            """familiar-phone namespaces="familiar-decision" $type $blob Phone""" + "\tx",
            "familiar-phone $planted Phone",
        )
        crafted.forEach { line ->
            signers.writeText("$before$line\n")
            phone.look()
            val shown = assertIs<CardsState.NewPhones>(phone.packages.state(ID).first(), line).phones.single()
            assertEquals(line, shown.fingerprint)
            // Not even an explicit confirmation lets it in, and a reinstall drops it.
            phone.packages.confirmPhones(ID, setOf(line, shown.fingerprint))
            assertIs<CardsState.NewPhones>(phone.packages.state(ID).first(), line)
            phone.installed(setOf(line))
            assertEquals(before, signers.readText(), line)
        }
    }

    @Test
    fun nothingThatAFileOrALinkIsNamedCanTurnTheCardsOn() = runBlocking {
        val familiar = computer.config.resolve("familiar")
        val forged = "\nlease yes\nlease"
        val changes = listOf<() -> Unit>(
            { familiar.resolve("hooks/current/x$forged").writeText("x") },
            {
                val sha = Files.readSymbolicLink(familiar.resolve("hooks/current"))
                familiar.resolve("hooks/current").deleteExisting()
                Files.createSymbolicLink(familiar.resolve("hooks/current"), Path.of("$sha$forged"))
            },
        )
        changes.forEachIndexed { index, change ->
            phone.installed()
            change()
            phone.look()
            val state = phone.packages.state(ID).first()
            assertFalse(state == CardsState.Watching || state == CardsState.Outdated, "$index: $state")
        }
    }

    @Test
    fun aScriptThatOnlyClaimsSuccessIsNotBelieved() = runBlocking {
        phone.installed()
        val claims = listOf(
            "now 1\nlease yes\n",
            "now 1\nlease \n",
            "lease yes",
        )
        claims.forEach { output ->
            computer.scripted = output
            val fresh = phone.restarted(computer)
            fresh.look()
            assertFalse(fresh.packages.state(ID).first() == CardsState.Watching, output)
            computer.scripted = null
        }
    }

    @Test
    fun aComputerCannotTakeTheIdOfAnotherOne() = runBlocking {
        phone.installed()
        val other = ShellComputer(SETTINGS)
        phone.connections.links[OTHER_ID] = other
        val manifest = computer.config.resolve("familiar/host.json").readText()
        other.folder("home/.claude/familiar").resolve("host.json").writeText(manifest)
        val plan = assertNotNull(phone.packages.plan(OTHER_ID).getOrNull())
        assertEquals(null, phone.packages.install(plan, emptySet()).errorOrNull())
        val ids = listOf(ID, OTHER_ID).map { idIn(phone.stored(), it) }
        assertEquals(2, ids.toSet().size, "$ids")
        assertFalse(ids.first() in other.settingsFile.readText())
        assertEquals(CardsState.Watching, phone.packages.state(OTHER_ID).first())
        // The same computer keeps its id, also for a second phone.
        val second = Phone(computer)
        second.installed(assertNotNull(second.packages.plan(ID).getOrNull()).otherPhones.map { it.fingerprint }.toSet())
        assertEquals(ids.first(), idIn(second.stored(), ID))
        other.delete()
    }

    private fun idIn(stored: String, computerId: Long): String =
        stored.substringAfter("hook:$computerId=").substringAfter("""hostId\":\"""").substringBefore("""\"""")

    @Test
    fun sayingNoChangesNothingOnTheComputer() = runBlocking {
        val before = computer.contents()
        phone.packages.decline(ID)
        assertEquals(CardsState.Off(declined = true), phone.packages.state(ID).first())
        assertEquals(before, computer.contents())
    }
}

internal const val ID = 1L
private const val OTHER_ID = 2L

/** Has a secret that must never leave the computer. */
internal val SETTINGS = """
    {
      "env": { "API_TOKEN": "CANARY-1" },
      "apiKeyHelper": "/bin/CANARY-2",
      "theme": 1,
      "hooks": { "Stop": [ { "hooks": [ { "type": "command", "command": "true" } ] } ] },
      "permissions": { "allow": [ "Read" ] }
    }
""".trimIndent() + "\n"

/** One phone with its own keys and its own memory, connected to [computer]. */
internal class Phone(
    computer: ShellComputer,
    name: String = "Phone",
    val state: InMemoryPhoneState = InMemoryPhoneState(),
    val keys: SoftwareKeys = SoftwareKeys(),
) {
    /** What the last check-up said about the version of the command there. */
    val isCliSupported = MutableStateFlow(true)
    val connections = FakeConnections(mutableMapOf(ID to computer))
    val records = HookRecords(state)
    val packages = HostHookPackages(
        connections = connections,
        records = records,
        keys = keys,
        sha256 = JvmSha256,
        source = HookSource(
            hook = { Path.of(checkNotNull(System.getProperty("familiar.hook.bundle")), "familiar-hook").readBytes() },
            name = name,
            newId = { "${UUID.randomUUID()}" },
        ),
        supported = { isCliSupported },
    )

    /** One look at the computer, as the desk does every 15 s. */
    suspend fun look() {
        packages.check(ID)
    }

    /** The same phone after a new start of the app. */
    fun restarted(computer: ShellComputer) = Phone(computer, state = state, keys = keys)

    suspend fun stored(): String = "${state.entries("approvals").first()}"
}
