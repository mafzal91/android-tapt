package com.linute.linute.UtilsAndHelpers.BaseFeedClasses;

import androidx.recyclerview.widget.RecyclerView;
import android.util.Log;

import com.bumptech.glide.RequestManager;
import com.linute.linute.MainContent.DiscoverFragment.BaseFeedItem;
import com.linute.linute.MainContent.DiscoverFragment.VideoFeedHolder;
import com.linute.linute.UtilsAndHelpers.LoadMoreViewHolder;

/**
 * Created by QiFeng on 9/2/16.
 */
public abstract class BaseFeedAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public static final int IMAGE_POST = 0;
    public static final int STATUS_POST = 1;
    public static final int VIDEO_POST = 2;
    public static final int POLL = 3;

    protected short mLoadState;
    protected RequestManager mRequestManager;
    protected LoadMoreViewHolder.OnLoadMore mGetMoreFeed; //interface that gets more feed
    protected PostAction mPostAction;

    @Override
    public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
        loadMoreFeed();
    }

    protected void loadMoreFeed(){
        if (mGetMoreFeed != null)
            mGetMoreFeed.loadMore();
    }


    /**
     * How many rows to tell the adapter were removed after taking a post out of its list.
     * A feed shows no rows at all once it has no posts, but while it has some it also shows
     * the load-more footer. So removing the last post removes the footer with it, and
     * announcing only the post leaves RecyclerView expecting a row that's gone.
     *
     * @param postsLeft how many posts remain after the removal
     */
    public static int removedRowCount(int postsLeft) {
        return postsLeft == 0 ? 2 : 1;
    }

    /** Call after removing the post that was at position from the adapter's list. */
    public void notifyPostRemoved(int position, int postsLeft) {
        notifyItemRangeRemoved(position, removedRowCount(postsLeft));
    }

    public void setPostAction(PostAction action){
        mPostAction = action;
    }

    public void setLoadState(short loadState) {
        mLoadState = loadState;
    }

    public short getLoadState() {
        return mLoadState;
    }

    public RequestManager getRequestManager() {
        return mRequestManager;
    }

    public void setRequestManager(RequestManager manager) {
        mRequestManager = manager;
    }

    public void setGetMoreFeed(LoadMoreViewHolder.OnLoadMore moreFeed) {
        mGetMoreFeed = moreFeed;
    }


    @Override
    public void onViewRecycled(RecyclerView.ViewHolder holder) {
        if (holder instanceof VideoFeedHolder)
            ((VideoFeedHolder)holder).stopVideo();

        super.onViewRecycled(holder);
    }


    public interface PostAction{
        void clickedOptions(BaseFeedItem bfi, int position);
        void startShare(BaseFeedItem bfi, ShareProgressListener progressListener);
    }

    public interface ShareProgressListener{
        public void updateShareProgress(int progress);
    }
}
