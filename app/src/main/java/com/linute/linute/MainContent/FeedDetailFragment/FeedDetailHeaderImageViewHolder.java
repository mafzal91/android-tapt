package com.linute.linute.MainContent.FeedDetailFragment;

import android.content.Context;
import android.view.View;

import com.bumptech.glide.RequestManager;
import com.linute.linute.UtilsAndHelpers.RingProgressView;
import com.linute.linute.MainContent.DiscoverFragment.ImageFeedHolder;
import com.linute.linute.MainContent.TaptUser.TaptUserProfileFragment;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.BaseFeedClasses.BaseFeedAdapter;
import com.linute.linute.UtilsAndHelpers.BaseTaptActivity;
import com.linute.linute.UtilsAndHelpers.CustomSnackbar;

/**
 * Created by QiFeng on 2/4/16.
 */
public class FeedDetailHeaderImageViewHolder extends ImageFeedHolder {

    public static final String TAG = FeedDetailHeaderImageViewHolder.class.getSimpleName();


    public FeedDetailHeaderImageViewHolder(final View itemView, Context context, RequestManager manager, BaseFeedAdapter.PostAction action) {
        super(itemView, context, manager, action);
        itemView.findViewById(R.id.more).setVisibility(View.INVISIBLE);
    }

    @Override
    public void onClick(View v) {
        final BaseTaptActivity activity = (BaseTaptActivity) mContext;

        if (activity == null || mPost == null || mPost.getUserId() == null) return;

        //tap image or name
        if ((v == vUserImage || v == vPostUserName) && mPost.getPrivacy() == 0) {
            activity.addFragmentToContainer(
                    TaptUserProfileFragment.newInstance(
                            mPost.getUserName()
                            , mPost.getUserId())
            );
        }

        //like button pressed
        else if (v == vLikeButton) {
            vLikesHeart.toggle();
        }else if(v == vShareButton){
            vShareButton.findViewById(R.id.shareProgress).setVisibility(View.VISIBLE);
            vShareButton.findViewById(R.id.postShare).setVisibility(View.GONE);
            mPostAction.startShare(mPost, new BaseFeedAdapter.ShareProgressListener() {
                @Override
                public void updateShareProgress(final int progress) {
                    vShareButton.post(new Runnable() {
                        @Override
                        public void run() {
                            final RingProgressView ringProgress = (RingProgressView) vShareButton.findViewById(R.id.shareProgress);
                            ringProgress.setProgress(progress);
                            if(progress == 100 || progress == -1){
                                if(progress == -1){
                                    CustomSnackbar.make(activity.findViewById(android.R.id.content), "Share Failed", CustomSnackbar.LENGTH_SHORT).setBackgroundColor(R.color.white).show();
//                                            Toast.makeText(mContext, "Share failed", Toast.LENGTH_SHORT).show();
                                    ringProgress.setProgress(100);
                                    ringProgress.setText("X");
                                    int red = mContext.getResources().getColor(R.color.red);
                                    ringProgress.setColor(red);
                                }else{
                                    ringProgress.setProgress(100);
                                    ringProgress.setText("✓");
                                    int green = mContext.getResources().getColor(R.color.green_color);
                                    ringProgress.setColor(green);

                                }
                                vShareButton.postDelayed(new Runnable() {
                                    @Override
                                    public void run() {
                                        vShareButton.findViewById(R.id.shareProgress).setVisibility(View.GONE);
                                        ringProgress.setProgress(0);
                                        ringProgress.setText(null);
                                        int blue = mContext.getResources().getColor(R.color.blue_color);
                                        ringProgress.setColor(blue);
                                        vShareButton.findViewById(R.id.postShare).setVisibility(View.VISIBLE);
                                    }
                                },1500);
                            }
                        }
                    });
                }
            });
        }

    }

}
