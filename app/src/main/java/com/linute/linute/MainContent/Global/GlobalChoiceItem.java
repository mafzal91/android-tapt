package com.linute.linute.MainContent.Global;

import android.os.Parcel;
import android.os.Parcelable;

/**
 * Created by QiFeng on 5/14/16.
 */
public class GlobalChoiceItem implements Parcelable {

    public String title;
    public final String imageUrl;
    public final String key;
    private int unread;
    public String description;

    public final int type;

    public static final int TYPE_HEADER_HOT = 0;
    public static final int TYPE_HEADER_FRIEND = 1;
    public static final int TYPE_TREND = 2;
    public static final int TYPE_ARTICLE = 3;
    public static final int TYPE_SECTION_TEXT = 4;

    // The Hottest and Friends tiles start here: no new-post count has come from the server
    static final int UNREAD_UNKNOWN = Integer.MAX_VALUE;

    public GlobalChoiceItem(String title,
                            String description,
                            String imageUrl,
                            String key) {
        this.imageUrl = imageUrl;
        this.title = title;
        this.key = key;
        this.unread = 0;
        this.type = TYPE_TREND;
        this.description = description;
    }

    public GlobalChoiceItem(String title,
                            String description,
                            String imageUrl,
                            String key,
                            int type) {
        this.imageUrl = imageUrl;
        this.title = title;
        this.key = key;
        this.unread = 0;
        this.type = type;
        this.description = description;
    }



    public GlobalChoiceItem(String title, String key, int type) {
        this.imageUrl = null;
        this.title = title;
        this.key = key;
        this.unread = UNREAD_UNKNOWN;
        this.type = type;
        this.description = null;
    }


    protected GlobalChoiceItem(Parcel in) {
        title = in.readString();
        imageUrl = in.readString();
        key = in.readString();
        unread = in.readInt();
        description = in.readString();
        type = in.readInt();
    }

    public static final Creator<GlobalChoiceItem> CREATOR = new Creator<GlobalChoiceItem>() {
        @Override
        public GlobalChoiceItem createFromParcel(Parcel in) {
            return new GlobalChoiceItem(in);
        }

        @Override
        public GlobalChoiceItem[] newArray(int size) {
            return new GlobalChoiceItem[size];
        }
    };

    public void setUnread(int unread) {
        this.unread = unread;
    }

    public boolean hasUnread() {
        return unread > 0;
    }

    public int getUnread(){
        return unread;
    }

    /**
     * "1 new post" or "5 new posts" for a Hottest or Friends tile, or null when
     * there's no count to show: nothing new, or the count isn't known.
     */
    public String newPostsText() {
        if (unread <= 0 || unread == UNREAD_UNKNOWN) return null;
        return unread + (unread == 1 ? " new post" : " new posts");
    }

    /**
     * The smaller line under a Trends card's title: the trend's description, or null when
     * it has none. A News card shows the article's source there instead (see Article).
     */
    public String cardSubtitle() {
        return blankToNull(description);
    }

    // null for a missing or blank line, so the card hides it
    protected static String blankToNull(String text) {
        return text == null || text.trim().isEmpty() ? null : text;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(title);
        dest.writeString(imageUrl);
        dest.writeString(key);
        dest.writeInt(unread);
        dest.writeString(description);
        dest.writeInt(type);
    }


}
