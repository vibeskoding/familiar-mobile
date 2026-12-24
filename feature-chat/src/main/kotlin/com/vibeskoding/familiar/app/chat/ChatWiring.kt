package com.vibeskoding.familiar.app.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vibeskoding.familiar.adapter.cli.CliConversationReader
import com.vibeskoding.familiar.app.adapter.chat.WebPages
import com.vibeskoding.familiar.app.data.chat.ConversationActivity
import com.vibeskoding.familiar.app.data.chat.LiveConversations
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.ChatSlots
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.presentation.chat.ChatViewModel
import com.vibeskoding.familiar.app.presentation.chat.ofSession
import com.vibeskoding.familiar.app.ui.chat.ChatActions
import com.vibeskoding.familiar.app.ui.chat.ChatParts
import com.vibeskoding.familiar.app.ui.chat.ChatScreen
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.transcript.ConversationReader
import com.vibeskoding.familiar.host.transcript.SessionActivityFeed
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

    /** What a conversation does now. */
    val activity: SessionActivityFeed by lazy { ConversationActivity(conversations) { services.sessions } }

    /** The screens of this feature. */
    val feature: Feature = object : Feature {
        override fun owns(destination: Destination): Boolean = destination is Destination.Chat

        @Composable
        override fun Content(destination: Destination, navigator: Navigator, modifier: Modifier) {
            if (destination is Destination.Chat) Chat(destination.session, navigator, modifier)
        }
    }

    @Composable
    private fun Chat(session: SessionRef, navigator: Navigator, modifier: Modifier) {
        val holder = viewModel(key = "chat-${session.computerId}-${session.sessionId}") {
            ChatViewModel(
                live = conversations.of(session),
                turn = activity.turn(session),
                earlier = { reader.earlier(session, it) },
                reconnect = { services.connections.retry(session.computerId) },
                markdown = NativeMarkdown,
                work = work,
            )
        }
        val state by holder.state.collectAsStateWithLifecycle()
        val entry by remember(session) { services.sessions.session(session) }.collectAsStateWithLifecycle(null)
        val context = LocalContext.current
        val noBrowser = stringResource(R.string.chat_link_no_browser)
        val actions = remember(holder, navigator, context, noBrowser) {
            val pages = WebPages(context, noBrowser)
            ChatActions(navigator::back, holder::retry, holder::loadOlder, holder::toggle, pages::open)
        }
        val parts = remember(session, navigator) {
            ChatParts(
                now = services.platform.clock::nowMillis,
                outgoing = { slots.outgoing.Content(session, navigator, Modifier) },
                below = {
                    slots.decisions.Content(session, navigator, Modifier)
                    slots.composer.Content(session, navigator, Modifier)
                },
            )
        }
        CompositionLocalProvider(LocalProjectFolder provides entry?.row?.cwd) {
            ChatScreen(entry?.let(::titleOf), state.ofSession(entry?.row?.hasProcess == true), actions, parts, modifier)
        }
    }
}

/** The name of the session or of its folder, safe to show; `null` when it has neither. */
private fun titleOf(entry: SessionEntry): String? =
    listOf(entry.row.name, entry.row.cwd?.trimEnd('/')?.substringAfterLast('/'))
        .firstOrNull { !it.isNullOrBlank() }
        ?.let { visibleText(it).text }
