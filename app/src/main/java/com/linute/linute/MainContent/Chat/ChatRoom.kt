package com.linute.linute.MainContent.Chat

import android.os.Parcel
import android.os.Parcelable
import com.linute.linute.UtilsAndHelpers.Utils
import org.json.JSONException
import org.json.JSONObject

/**
 * A chat between two people or a group.
 *
 * The id is missing when somebody writes after the room could not be looked up. Only the room made
 * for a new message, to find the real one in the list, has no people.
 *
 * Created by Arman on 1/16/16.
 */
class ChatRoom(
    @JvmField var roomId: String?,
    @JvmField var roomType: Int,
    roomName: String?,
    @JvmField var roomImage: String?,
    @JvmField val users: ArrayList<User>?,
    lastMessage: String?,
    @JvmField var hasUnread: Boolean,
    @JvmField var time: Long,
    @JvmField var isMuted: Boolean,
    @JvmField var mutedUntil: Long,
) : Parcelable {

    /** The name somebody gave the chat, if any. [getRoomName] is the one to show. */
    @JvmField
    var roomName: String? = Utils.stripUnsupportedCharacters(roomName)

    @JvmField
    var lastMessage: String? = Utils.stripUnsupportedCharacters(lastMessage)

    constructor(roomId: String?, users: ArrayList<User>?, lastMessage: String?, hasUnread: Boolean, time: Long) : this(
        roomId = roomId,
        roomType = ROOM_TYPE_DM,
        roomName = null,
        roomImage = null,
        users = users,
        lastMessage = lastMessage,
        hasUnread = hasUnread,
        time = time,
        isMuted = false,
        mutedUntil = 0,
    )

    /** The given name, or else the names of the people. */
    fun getRoomName(): String {
        roomName?.let { if (it.isNotEmpty()) return it }

        val users = users!!
        // A push notification carries only the first name
        users.singleOrNull()?.let { return it.fullName.trim { c -> c <= ' ' } }
        return users.joinToString(", ") { it.firstName }
    }

    fun setMute(isMute: Boolean, muteUntil: Long) {
        isMuted = isMute
        mutedUntil = muteUntil
    }

    fun isDM(): Boolean = roomType == ROOM_TYPE_DM

    fun merge(room: ChatRoom) {
        lastMessage = room.lastMessage
        time = room.time
        hasUnread = room.hasUnread
    }

    /** By id, so that a new message finds its room in the list. Fails without an id. */
    override fun equals(other: Any?): Boolean = other is ChatRoom && roomId!! == other.roomId

    override fun hashCode(): Int = roomId!!.hashCode()

    override fun describeContents(): Int = 0

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeString(roomId)
        parcel.writeInt(roomType)
        parcel.writeString(roomName)
        parcel.writeString(roomImage)
        parcel.writeList(users)
        parcel.writeString(lastMessage)
        parcel.writeInt(if (hasUnread) 1 else 0)
        parcel.writeLong(time)
        parcel.writeInt(if (isMuted) 1 else 0)
        parcel.writeLong(mutedUntil)
    }

    companion object {
        const val ROOM_TYPE_DM = 0
        const val ROOM_TYPE_GROUP = 1

        /** mutedUntil for a chat that stays muted until the user unmutes it. */
        const val MUTED_UNTIL_UNMUTED = Long.MAX_VALUE

        /**
         * The server sends isMuted, and unMuteAt in epoch ms: when a timed mute ends, 0 for a mute
         * that lasts until the user unmutes, or null when the chat isn't muted. The app reads a
         * mutedUntil of 0 as "not muted", so a mute with no end time maps to MUTED_UNTIL_UNMUTED.
         */
        @JvmStatic
        fun mutedUntil(isMuted: Boolean, unMuteAt: String?): Long {
            if (!isMuted) return 0
            if (unMuteAt == null || unMuteAt == "null") return MUTED_UNTIL_UNMUTED
            val until = unMuteAt.toLong()
            return if (until == 0L) MUTED_UNTIL_UNMUTED else until
        }

        /** When a mute picked now ends. 0 minutes is "Until I Unmute". */
        @JvmStatic
        fun muteEnd(minutes: Int, now: Long): Long =
            if (minutes == 0) MUTED_UNTIL_UNMUTED else now + minutes * 60_000L

        /** A timed mute can end while the app still holds its end time. */
        @JvmStatic
        fun isMuteActive(mutedUntil: Long, now: Long): Boolean = mutedUntil > now

        /** Only the id and the people. Nobody calls this. */
        @JvmStatic
        @Throws(JSONException::class)
        fun fromJSON(json: JSONObject): ChatRoom {
            val usersJson = json.getJSONArray("users")
            val users = ArrayList<User>()
            for (i in 0 until usersJson.length()) {
                val user = usersJson.getJSONObject(i)
                users.add(
                    User(
                        user.getString("id"),
                        user.getString("firstName"),
                        user.getString("lastName"),
                        user.getString("profileImage"),
                    )
                )
            }
            return ChatRoom(json.getString("id"), users, "", false, 0)
        }

        @JvmField
        val CREATOR: Parcelable.Creator<ChatRoom> = object : Parcelable.Creator<ChatRoom> {
            // Named arguments run in the order written here, which must match writeToParcel.
            @Suppress("DEPRECATION", "UNCHECKED_CAST") // the typed readArrayList needs Android 13
            override fun createFromParcel(parcel: Parcel): ChatRoom = ChatRoom(
                roomId = parcel.readString(),
                roomType = parcel.readInt(),
                roomName = parcel.readString(),
                roomImage = parcel.readString(),
                users = parcel.readArrayList(User::class.java.classLoader) as ArrayList<User>?,
                lastMessage = parcel.readString(),
                hasUnread = parcel.readInt() == 1,
                time = parcel.readLong(),
                isMuted = parcel.readInt() == 1,
                mutedUntil = parcel.readLong(),
            )

            override fun newArray(size: Int): Array<ChatRoom?> = arrayOfNulls(size)
        }
    }
}
