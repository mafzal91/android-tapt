package com.linute.linute.MainContent.DiscoverFragment

import android.content.Context
import android.os.Parcel
import android.os.Parcelable
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * A poll in the feed. Every screen shows the same object, see [PollsSingleton].
 *
 * Created by QiFeng on 10/22/16.
 */
class Poll : BaseFeedItem, Parcelable {

    var title: String
    private val description: String
    private val position: Int
    val trendIds: Array<String>

    var totalCount: Int
        private set

    /** The id of your choice, or null before you vote. */
    var votedFor: String?

    var pollChoiceItems: ArrayList<PollChoiceItem>
        private set

    /** The post that holds the comments. */
    val postId: String
    val isAnonymousCommentsDisabled: Boolean
    var numberOfComments: Int

    var isHidden: Boolean
    var isMuted: Boolean

    @Throws(JSONException::class)
    constructor(json: JSONObject) : super(json.getString("id")) {
        title = json.getString("title")
        description = json.getString("description")
        position = json.getInt("position")

        val trends = json.getJSONArray("trends")
        trendIds = Array(trends.length()) { trends.getJSONObject(it).getString("id") }

        pollChoiceItems = ArrayList()
        readChoices(json.getJSONArray("options"))

        isHidden = json.getBoolean("isHidden")
        isMuted = readMuted(json)
        totalCount = json.getInt("totalVotes")
        votedFor = readVote(json)

        val post = json.getJSONObject("post")
        postId = post.getString("id")
        isAnonymousCommentsDisabled = post.getBoolean("isAnonymousCommentsDisabled")
        numberOfComments = post.getInt("numberOfComments")
    }

    // Reads in the order of writeToParcel
    private constructor(parcel: Parcel) : super(parcel) {
        title = parcel.readString().orEmpty()
        description = parcel.readString().orEmpty()
        totalCount = parcel.readInt()
        trendIds = parcel.createStringArray() ?: emptyArray()
        parcel.readByte()
        pollChoiceItems = ArrayList()
        @Suppress("DEPRECATION") // the typed readList needs Android 13
        parcel.readList(pollChoiceItems, PollChoiceItem::class.java.classLoader)
        position = parcel.readInt()
        votedFor = parcel.readString()

        postId = parcel.readString().orEmpty()
        isAnonymousCommentsDisabled = parcel.readByte() == 1.toByte()
        numberOfComments = parcel.readInt()

        isHidden = parcel.readByte() == 1.toByte()
        isMuted = parcel.readByte() == 1.toByte()
    }

    /** Takes over a new answer from the server, but not whether the poll is hidden. */
    @Throws(JSONException::class)
    fun update(json: JSONObject) {
        totalCount = json.getInt("totalVotes")
        votedFor = readVote(json)
        isMuted = readMuted(json)

        try {
            numberOfComments = json.getJSONObject("post").getInt("numberOfComments")
        } catch (e: JSONException) {
            e.printStackTrace()
        }

        val options = json.getJSONArray("options")
        pollChoiceItems.clear()
        readChoices(options)
    }

    /** Takes over a newer copy of this poll. Both share one list of choices afterwards. */
    fun update(p: Poll) {
        totalCount = p.totalCount
        votedFor = p.votedFor
        numberOfComments = p.numberOfComments
        isMuted = p.isMuted
        isHidden = p.isHidden
        pollChoiceItems = p.pollChoiceItems
    }

    private fun readChoices(options: JSONArray) {
        for (i in 0 until options.length()) {
            pollChoiceItems.add(PollChoiceItem(options.getJSONObject(i)))
        }
    }

    fun incrementTotalCount() {
        totalCount++
    }

    // There is no hashCode to match, as before: a HashSet does not find an equal poll.
    @Suppress("EqualsOrHashCode")
    override fun equals(other: Any?): Boolean = other is Poll && other.id == id

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        super.writeToParcel(parcel, flags)
        parcel.writeString(title)
        parcel.writeString(description)
        parcel.writeInt(totalCount)
        parcel.writeStringArray(trendIds)
        parcel.writeByte(0) // was "show trend", which nothing ever set
        parcel.writeList(pollChoiceItems)
        parcel.writeInt(position)
        parcel.writeString(votedFor)

        parcel.writeString(postId)
        parcel.writeByte(if (isAnonymousCommentsDisabled) 1 else 0)
        parcel.writeInt(numberOfComments)

        parcel.writeByte(if (isHidden) 1 else 0)
        parcel.writeByte(if (isMuted) 1 else 0)
    }

    override fun getShareUri(context: Context?, callback: OnUriReadyListener) {
        callback.onUriFail(IllegalArgumentException("Polls cannot be shared"))
    }

    companion object {
        private fun readVote(json: JSONObject): String? =
            if (json.isNull("vote")) null else json.getString("vote")

        private fun readMuted(json: JSONObject): Boolean = try {
            json.getBoolean("isMuted")
        } catch (e: JSONException) {
            false
        }

        @JvmField
        val CREATOR: Parcelable.Creator<Poll> = object : Parcelable.Creator<Poll> {
            override fun createFromParcel(parcel: Parcel): Poll = Poll(parcel)

            override fun newArray(size: Int): Array<Poll?> = arrayOfNulls(size)
        }
    }
}
