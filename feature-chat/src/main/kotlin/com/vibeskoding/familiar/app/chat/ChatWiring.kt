package com.vibeskoding.familiar.app.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vibeskoding.familiar.adapter.cli.CliConversationReader
import com.vibeskoding.familiar.adapter.cli.agents.CliAgentsReader
import com.vibeskoding.familiar.app.adapter.chat.WebPages
import com.vibeskoding.familiar.app.data.chat.AgentSources
import com.vibeskoding.familiar.app.data.chat.ConversationActivity
import com.vibeskoding.familiar.app.data.chat.LiveConversations
import com.vibeskoding.familiar.app.data.chat.SessionAgents
import com.vibeskoding.familiar.app.data.chat.live
import com.vibeskoding.familiar.app.data.chat.liveReplies
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.ChatSlots
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.presentation.chat.AgentConversation
import com.vibeskoding.familiar.app.presentation.chat.AgentPlace
import com.vibeskoding.familiar.app.presentation.chat.AgentsModel
import com.vibeskoding.familiar.app.presentation.chat.ChatState
import com.vibeskoding.familiar.app.presentation.chat.ChatViewModel
import com.vibeskoding.familiar.app.presentation.chat.ofSession
import com.vibeskoding.familiar.app.presentation.chat.recordProblems
import com.vibeskoding.familiar.app.presentation.chat.sentCounts
import com.vibeskoding.familiar.app.ui.chat.AgentsActions
import com.vibeskoding.familiar.app.ui.chat.AgentsPanel
import com.vibeskoding.familiar.app.ui.chat.ChatActions
import com.vibeskoding.familiar.app.ui.chat.ChatParts
import com.vibeskoding.familiar.app.ui.chat.ChatScreen
import com.vibeskoding.familiar.app.ui.chat.MainAgent
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.core.report.ReportAction
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.host.transcript.ConversationReader
import com.vibeskoding.familiar.host.transcript.SessionActivityFeed
import com.vibeskoding.familiar.ui.system.render.LocalPathLinks
import com.vibeskoding.familiar.ui.system.render.LocalProjectFolder
import com.vibeskoding.familiar.ui.system.render.NativeMarkdown
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * The conversation and its reader.
 *
 * Package P5 of docs/build/parallel-plan.md. It must not read a port of [services] while it is built.
 */
class ChatWiring(
    val services: AppServices,
    val slots: ChatSlots,
    private val work: CoroutineDispatcher = Dispatchers.Default,
) {
    private val reader: ConversationReader by lazy { CliConversationReader(services.connections) }

    private val conversations by lazy { LiveConversations({ reader }, services.platform.scope, work) }

    private val agentsReader by lazy { CliAgentsReader(services.connections) }

    private val agents: SessionAgents by lazy {
        val sources = AgentSources(conversations, { activity.turn(it) }, { services.sessions })
        SessionAgents({ agentsReader }, sources, services.platform.clock, services.platform.scope, work)
    }

    /** What a conversation does now. */
    val activity: SessionActivityFeed by lazy { ConversationActivity(conversations, { agents }) { services.sessions } }

    /** The texts of the open chats, for the redactor of a report (US-212); read when asked and never stored. */
    fun texts(): Sequence<String> = conversations.texts()

    /** The screens of this feature. */
    val feature: Feature = object : Feature {
        override fun owns(destination: Destination): Boolean =
            destination is Destination.Chat || destination is Destination.Agents

        // Both places draw the chat, which reaches the bottom of its pane.
        override fun hasDock(destination: Destination): Boolean = owns(destination)

        @Composable
        override fun Content(destination: Destination, navigator: Navigator, modifier: Modifier) {
            if (destination is Destination.Chat) Chat(destination.session, navigator, modifier)
            if (destination is Destination.Agents) AgentsPlace(destination.session, navigator, modifier)
        }
    }

    /** The agents as a place of their own, for who is not in the chat: the panel over it, and back when it closes. */
    @Composable
    private fun AgentsPlace(session: SessionRef, navigator: Navigator, modifier: Modifier) {
        val panel = panelOf(session)
        LaunchedEffect(panel) { panel.openList() }
        Chat(session, navigator, modifier, onPanelClosed = navigator::back)
    }

    @Composable
    private fun panelOf(session: SessionRef): AgentsModel =
        viewModel(key = "agents-${session.computerId}-${session.sessionId}") {
            AgentsModel(agents.of(session), { agent -> conversationOf(session, agent) }, NativeMarkdown, work)
        }

    @Composable
    private fun Chat(session: SessionRef, navigator: Navigator, modifier: Modifier, onPanelClosed: () -> Unit = {}) {
        val holder = viewModel(key = "chat-${session.computerId}-${session.sessionId}") {
            ChatViewModel(
                live = conversations.of(session),
                turn = activity.turn(session),
                agents = agents.of(session),
                earlier = { reader.earlier(session, it) },
                reconnect = { services.connections.retry(session.computerId) },
                markdown = NativeMarkdown,
                work = work,
            )
        }
        val panel = panelOf(session)
        LaunchedEffect(holder) {
            services.problems.action(ReportAction.OpenSession)
            recordProblems(holder.state, services.problems)
        }
        val state by holder.state.collectAsStateWithLifecycle()
        val entry by remember(session) { services.sessions.session(session) }.collectAsStateWithLifecycle(null)
        val context = LocalContext.current
        val noBrowser = stringResource(R.string.chat_link_no_browser)
        val actions = remember(holder, navigator, context, noBrowser) {
            val pages = WebPages(context, noBrowser)
            ChatActions(
                onBack = navigator::back,
                onRetry = holder::retry,
                onLoadOlder = holder::loadOlder,
                onToggle = holder::toggle,
                onOpenLink = pages::open,
                onAgents = panel::openList,
                onAgent = panel::open,
            )
        }
        // A part of this screen that asks for the agents gets the panel over the chat it stands in.
        val within = remember(session, navigator, panel) { AgentsOverChat(navigator, session, panel::openList) }
        val counts = remember(session) { services.prompts.outgoing(session).sentCounts() }
        val sent = counts.collectAsStateWithLifecycle(0)
        val writing = remember(session) {
            liveReplies(services.platform.settings, services.terminal, session)
        }.collectAsStateWithLifecycle(emptyList())
        val parts = remember(session, within, sent, writing) {
            ChatParts(
                now = services.platform.clock::nowMillis,
                outgoing = { slots.outgoing.Content(session, within, Modifier) },
                below = {
                    slots.decisions.Content(session, within, Modifier)
                    slots.composer.Content(session, within, Modifier)
                },
                sent = { sent.value },
                writing = { writing.value },
            )
        }
        val pathLinks = rememberPathLinks(services, session, navigator, entry?.row?.cwd)
        val title = entry?.let(::titleOf)
        val shown = state.ofSession(entry?.row?.hasProcess == true)
        CompositionLocalProvider(LocalProjectFolder provides entry?.row?.cwd, LocalPathLinks provides pathLinks) {
            ChatScreen(title, shown, actions, parts, modifier)
            val main = MainAgent(title.orEmpty(), (shown as? ChatState.Content)?.working)
            Panel(panel, main, actions, parts.now, onPanelClosed)
        }
    }

    @Composable
    private fun Panel(model: AgentsModel, main: MainAgent, chat: ChatActions, now: () -> Long, onClosed: () -> Unit) {
        val place by model.place.collectAsStateWithLifecycle()
        if (place == AgentPlace.Closed) return
        val state by model.state.collectAsStateWithLifecycle()
        val close by rememberUpdatedState(onClosed)
        val actions = remember(model, chat) {
            AgentsActions(
                onClose = {
                    model.close()
                    close()
                },
                onList = model::openList,
                onOpen = model::open,
                onToggle = model::toggle,
                onShowAllCalls = model::showAllCalls,
                onRetry = chat.onRetry,
                onOpenLink = chat.onOpenLink,
            )
        }
        AgentsPanel(place, state, main, actions, now)
    }

    /** Only its panel reads the conversation of an agent, so it is not shared and is forgotten with the panel. */
    private fun conversationOf(session: SessionRef, agent: AgentId): AgentConversation {
        val reader = agentsReader.conversation(agent)
        var openings = 0L
        return AgentConversation(
            live = reader.live(session, start = null) { ++openings },
            earlier = { reader.earlier(session, it) },
            beginning = { reader.beginning(session, it) },
        )
    }
}

/** Opens the agents of [session] with [onAgents] and leaves every other place to [navigator]. */
private class AgentsOverChat(
    private val navigator: Navigator,
    private val session: SessionRef,
    private val onAgents: () -> Unit,
) : Navigator by navigator {
    override fun open(destination: Destination) =
        if (destination == Destination.Agents(session)) onAgents() else navigator.open(destination)
}

/** The name of the session or of its folder, safe to show; `null` when it has neither. */
private fun titleOf(entry: SessionEntry): String? =
    listOf(entry.row.name, entry.row.cwd?.trimEnd('/')?.substringAfterLast('/'))
        .firstOrNull { !it.isNullOrBlank() }
        ?.let { visibleText(it).text }
