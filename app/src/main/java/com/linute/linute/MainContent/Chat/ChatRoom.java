package com.linute.linute.MainContent.Chat;

import android.os.Parcel;
import android.os.Parcelable;

import com.linute.linute.UtilsAndHelpers.Utils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;

/**
 * Created by Arman on 1/16/16.
 */
public class ChatRoom implements Parcelable{

    public String roomId;
    public String roomName;
    public String roomImage;
    public String lastMessage; //last message
    public boolean hasUnread;
    public long time;
    public int roomType;
    public boolean isMuted;
    public long mutedUntil;

    public final ArrayList<User> users;


    public static final int ROOM_TYPE_DM = 0;
    public static final int ROOM_TYPE_GROUP = 1;


    // mutedUntil for a chat that stays muted until the user unmutes it.
    public static final long MUTED_UNTIL_UNMUTED = Long.MAX_VALUE;

    // The server sends isMuted, and unMuteAt in epoch ms: when a timed mute ends, 0 for a mute
    // that lasts until the user unmutes, or null when the chat isn't muted. The app reads a
    // mutedUntil of 0 as "not muted", so a mute with no end time maps to MUTED_UNTIL_UNMUTED.
    public static long mutedUntil(boolean isMuted, String unMuteAt) {
        if (!isMuted) return 0;
        if (unMuteAt == null || unMuteAt.equals("null")) return MUTED_UNTIL_UNMUTED;
        long until = Long.parseLong(unMuteAt);
        return until == 0 ? MUTED_UNTIL_UNMUTED : until;
    }

    // When a mute picked now ends. 0 minutes is "Until I Unmute".
    public static long muteEnd(int minutes, long now) {
        return minutes == 0 ? MUTED_UNTIL_UNMUTED : now + minutes * 60_000L;
    }

    // A timed mute can end while the app still holds its end time.
    public static boolean isMuteActive(long mutedUntil, long now) {
        return mutedUntil > now;
    }

    public ChatRoom(String roomId,
                    int roomType,
                    String roomName,
                    String roomImage,
                    ArrayList<User> users,
                    String lastMessage,
                    boolean hasUnread,
                    long time,
                    boolean isMuted,
                    long mutedUntil
    ) {
        this.roomId = roomId;
        this.roomType = roomType;
        this.roomName = Utils.stripUnsupportedCharacters(roomName);
        this.roomImage = roomImage;
        this.users = users;
        this.lastMessage = Utils.stripUnsupportedCharacters(lastMessage);
        this.hasUnread = hasUnread;
        this.time = time;
        this.isMuted = isMuted;
        this.mutedUntil = mutedUntil;
    }

    public ChatRoom(String mRoomId, ArrayList<User> users, String mLastMessage, boolean mHasUnread, long mTime) {
        this.roomId = mRoomId;
        this.users = users;
        this.lastMessage = Utils.stripUnsupportedCharacters(mLastMessage);
        this.hasUnread = mHasUnread;
        this.time = mTime;
    }

    public String getRoomName(){
        if("".equals(roomName) || roomName == null) {

            if (users.size() == 1){
                // A push notification carries only the first name
                return (users.get(0).firstName + " " + users.get(0).lastName).trim();
            }

            String name = "";
            for (int i = 0; i < users.size(); i++) {
                name += users.get(i).firstName;
                if (i != users.size() - 1) {
                    name += ", ";
                }
            }
            return name;
        }else{
            return roomName;
        }
    }

    public void setMute(boolean isMute, long muteUntil){
        this.isMuted = isMute;
        mutedUntil = muteUntil;
    }

    public boolean isDM(){
        return roomType == ROOM_TYPE_DM;
    }

    public void merge(ChatRoom rooms){
        lastMessage = rooms.lastMessage;
        time = rooms.time;
        hasUnread = rooms.hasUnread;
    }





    @Override
    public boolean equals(Object o) {
        if (!(o instanceof ChatRoom)) {
            return false;
        }

        return roomId.equals(((ChatRoom) o).roomId);
    }


    @Override
    public int hashCode() {
        return roomId.hashCode();
    }

    public static ChatRoom fromJSON(JSONObject json) throws JSONException {
        JSONArray usersJson = json.getJSONArray("users");
        ArrayList<User> usersList = new ArrayList<User>();
        for(int u = 0;u<usersJson.length();u++){
            JSONObject userJson = usersJson.getJSONObject(u);
            usersList.add(new User(
                    userJson.getString("id"),
                    userJson.getString("firstName"),
                    userJson.getString("lastName"),
                    userJson.getString("profileImage")
            ));
        }


        return new ChatRoom(
                json.getString("id"),
                usersList,
                "",
                false,
                0
        );
    }


    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel parcel, int i) {

         parcel.writeString(roomId);
         parcel.writeInt(roomType);
         parcel.writeString(roomName);
         parcel.writeString(roomImage);
         parcel.writeList(users);
         parcel.writeString(lastMessage);
         parcel.writeInt(hasUnread ? 1 : 0);
         parcel.writeLong(time);
         parcel.writeInt(isMuted ? 1 : 0);
         parcel.writeLong(mutedUntil);


    }

    public static final Parcelable.Creator<ChatRoom> CREATOR = new Parcelable.Creator<ChatRoom>(){
        @Override
        public ChatRoom createFromParcel(Parcel parcel) {
            return new ChatRoom(
                        parcel.readString()  ,
                        parcel.readInt()     ,
                        parcel.readString()  ,
                        parcel.readString()  ,
                        parcel.readArrayList(User.class.getClassLoader()),
                        parcel.readString()  ,
                        parcel.readInt() == 1,
                        parcel.readLong()    ,
                        parcel.readInt() == 1,
                        parcel.readLong()
                        );
        }

        @Override
        public ChatRoom[] newArray(int i) {
            return new ChatRoom[i];
        }
    };
}
