package com.linute.linute.AnonChat

import android.view.View
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import com.linute.linute.API.API_Methods
import com.linute.linute.MainContent.EventBuses.NewMessageBus
import com.linute.linute.MainContent.EventBuses.NewMessageEvent
import com.linute.linute.MainContent.EventBuses.NotificationsCounterSingleton
import com.linute.linute.R
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.BaseTaptActivity
import com.linute.linute.UtilsAndHelpers.CustomSnackbar
import io.socket.client.Socket
import io.socket.emitter.Emitter
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject

/**
 * Keeps the store up to date while the app is open: puts the socket's events into it, loads again
 * what may have been missed, and says what is new in a small banner.
 *
 * The events come on the socket's thread. They hold whole chats, so nothing here may log them.
 */
class AnonChatLive private constructor(private val activity: BaseTaptActivity) : DefaultLifecycleObserver {

    private val chats = AnonChats(activity)
    private val store = AnonChats.store

    private var socket: TaptSocket? = null
    private var refreshing: Job? = null
    private var counting: Job? = null
    private var banner: CustomSnackbar? = null

    /** The messages that had their banner. The same event can come twice. */
    private val said = HashSet<String>()

    /** The account the socket belongs to. */
    @Volatile
    private var session = 0

    private val listeners = mapOf(
        Socket.EVENT_CONNECT to Emitter.Listener { missed(offline = false) },
        Socket.EVENT_DISCONNECT to Emitter.Listener { missed(offline = true) },
        "badge" to Emitter.Listener { counted(it.firstOrNull() as? JSONObject) },
        "anon chat" to listen(::chatChanged),
        "anon message" to listen(::messageCame),
        "anon read" to listen(::mineWasRead),
    )

    private fun listen(take: (JSONObject) -> Unit) = Emitter.Listener { args ->
        val event = args.firstOrNull() as? JSONObject
        when {
            // Only the settings say whether the feature is on
            !store.state.value.isOn -> refresh()
            event != null -> try {
                take(event)
            } catch (e: JSONException) {
                // Not something this version of the app can read
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        val socket = TaptSocket.getInstance() ?: return
        this.socket = socket
        session = store.state.value.session
        listeners.forEach(socket::on)
        counting = activity.lifecycleScope.launch { keepDot(socket) }
        // Back from another screen that kept the socket open. This one heard nothing meanwhile.
        missed(offline = !socket.socketConnected())
    }

    override fun onStop(owner: LifecycleOwner) {
        // Signing out may have replaced the app's socket by now
        listeners.forEach { (event, listener) -> socket?.off(event, listener) }
        socket = null
        counting?.cancel()
    }

    /** Events that were missed never come again. A chat on the screen sees to itself. */
    private fun missed(offline: Boolean) {
        store.change(session) { withMissedEvents(offline) }
        if (!offline) refresh()
    }

    /** Nothing says when I read a chat on another phone, except that the count goes to zero. */
    private fun counted(badge: JSONObject?) {
        if (badge?.optInt("anonChats", -1) == 0 && store.state.value.chats.any { it.unread > 0 }) refresh()
    }

    private fun refresh() = activity.runOnUiThread {
        refreshing?.cancel()
        refreshing = activity.lifecycleScope.launch {
            if (!store.state.value.isOn) chats.loadSettings()
            if (!store.state.value.isOn) return@launch
            chats.loadChats()
        }
    }

    /** The server counts what is unread, and only says so when it is asked. */
    private suspend fun keepDot(socket: TaptSocket) = store.state
        .map { state -> if (state.isOn) state.chats.filter { it.unread > 0 }.map { it.id }.toSet() else null }
        .distinctUntilChanged()
        .collect { unread ->
            // It can quote a chat of the account that just signed out
            if (unread == null) banner?.dismiss()
            val counter = NotificationsCounterSingleton.getInstance()
            if (unread != null) {
                socket.emit("${API_Methods.VERSION}:badge")
            } else if (counter.numAnonChats > 0) {
                counter.numAnonChats = 0
                NewMessageBus.getInstance().setNewMessage(NewMessageEvent(counter.hasMessage()))
            }
        }

    private fun chatChanged(event: JSONObject) {
        val chat = AnonChat.from(event) ?: return
        val isNew = store.state.value.chat(chat.id) == null
        val kept = store.change(session) { if (isOn) withChat(chat) else this }
        if (kept && isNew) showBanner(chat.id) { if (isRequestToMe) activity.getString(R.string.anon_alert_request) else null }
    }

    private fun messageCame(event: JSONObject) {
        val chat = AnonChat.from(event.getJSONObject("chat")) ?: return
        val message = AnonMessage.from(event.getJSONObject("message"))
        val wasThere = store.state.value.histories[chat.id]?.messages.orEmpty().any { it.id == message?.id }
        val kept = store.change(session) {
            if (!isOn) return@change this
            val changed = withChat(chat)
            if (message == null) changed else changed.withMessage(chat.id, message)
        }
        if (kept && message != null && !wasThere && said.add(message.id)) {
            showBanner(chat.id) { if (status == AnonChatStatus.ENDED) null else message.alert(this, activity.resources) }
        }
    }

    private fun mineWasRead(event: JSONObject) {
        val chat = AnonChat.from(event.getJSONObject("chat")) ?: return
        // When my last message is unread again, I sent it after they read the others
        val last = chat.lastMessage?.takeIf { !it.mine || it.read }
        store.change(session) {
            if (!isOn) return@change this
            withChat(chat).let { if (last == null) it else it.withMineRead(chat.id, last) }
        }
    }

    /**
     * The [words] are made from the chat in the store and not from the event's copy, which can be
     * older and still name someone who is hidden again.
     */
    private fun showBanner(id: String, words: AnonChat.() -> String?) = activity.runOnUiThread {
        // Since the event came, someone may have signed out or been banned
        val isOver = store.state.value.run { session != this@AnonChatLive.session || !isOn }
        if (socket == null || isOver || AnonChats.onScreen == id) return@runOnUiThread
        val text = store.state.value.chat(id)?.words() ?: return@runOnUiThread
        val banner = CustomSnackbar.make(activity.findViewById<View>(android.R.id.content), text, CustomSnackbar.LENGTH_SHORT)
        banner.view.setBackgroundColor(ContextCompat.getColor(activity, R.color.secondaryColor))
        banner.view.setOnClickListener {
            banner.dismiss()
            if (store.state.value.isOn) activity.addFragmentToContainer(AnonChatFragment.newInstance(id))
        }
        banner.view.hideFromRecents(activity)
        this.banner = banner
        banner.show()
    }

    companion object {
        /** Call it once, when the main screen is made. */
        @JvmStatic
        fun attach(activity: BaseTaptActivity) = activity.lifecycle.addObserver(AnonChatLive(activity))

        /** Whether the main screen shows this chat already. */
        @JvmStatic
        fun isOpen(activity: FragmentActivity, chat: String): Boolean =
            activity.supportFragmentManager.fragments.any { it is AnonChatFragment && it.chat == chat }

        /**
         * After a tap on a notification. The chat opens only once the server has it. If it is gone,
         * or the feature is off, whatever is on the screen stays.
         */
        @JvmStatic
        fun open(activity: BaseTaptActivity, chat: String) {
            activity.lifecycleScope.launch {
                when (AnonChats(activity).loadChat(chat)) {
                    // Without an answer the chat's own screen says so, and can try again
                    is AnonAnswer.Ok, AnonAnswer.Lost, AnonAnswer.Failed -> activity.lifecycle.withResumed {
                        if (!isOpen(activity, chat)) activity.addFragmentToContainer(AnonChatFragment.newInstance(chat))
                    }
                    else -> Unit
                }
            }
        }
    }
}
