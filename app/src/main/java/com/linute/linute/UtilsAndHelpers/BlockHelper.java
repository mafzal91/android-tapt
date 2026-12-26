package com.linute.linute.UtilsAndHelpers;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Handler;
import android.os.Looper;

import com.linute.linute.API.API_Methods;
import com.linute.linute.MainContent.DiscoverFragment.Post;
import com.linute.linute.MainContent.FeedDetailFragment.Comment;
import com.linute.linute.Socket.TaptSocket;

import org.json.JSONException;
import org.json.JSONObject;

import io.socket.client.AckWithTimeout;

/**
 * Created by mikhail on 11/19/16.
 */

public class BlockHelper {

    private static final long ANSWER_TIMEOUT_MS = 10_000;

    public static AlertDialog blockUserFromCommentDialog(final Context context, final Comment comment){
        return new AlertDialog.Builder(context)
                .setTitle( "Block "+ (comment.isAnon() ? "this Anon" : comment.getCommentUserName()) + "?")
                .setMessage("You will not see any posts or comments from this user")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Block", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (comment.isAnon()) block(context, "author", "comment", comment.getCommentPostId());
                        else block(context, "real", "user", comment.getCommentUserId());
                    }
                }).create();
    }

    public static AlertDialog blockUserFromPostDialog(final Context context, final Post post){
        return new AlertDialog.Builder(context)
                .setTitle( "Block "+ (post.getPrivacy() == 1 ? "this Anon" : post.getUserName()) + "?")
                .setMessage("You will not see any posts or comments from this user")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Block", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (post.getPrivacy() == 1) block(context, "author", "event", post.getId());
                        else block(context, "real", "user", post.getUserId());
                    }
                }).create();
    }

    /**
     * Sends users:block:real (a person, by "user" id) or users:block:author (whoever wrote an
     * "event" or a "comment"), and says so when the server didn't store the block.
     */
    private static void block(Context context, String kind, String idName, String id) {
        // the answer can arrive after the screen is closed
        final Context appContext = context.getApplicationContext();

        JSONObject object = new JSONObject();
        try {
            object.put("block", true);
            object.put(idName, id);
        } catch (JSONException e) {
            e.printStackTrace();
        }

        TaptSocket.getInstance().emit(API_Methods.VERSION + ":users:block:" + kind, object,
                new AckWithTimeout(ANSWER_TIMEOUT_MS) {
                    @Override
                    public void onSuccess(Object... args) {
                        final Object answer = args.length > 0 ? args[0] : null;
                        if (answer instanceof JSONObject && ((JSONObject) answer).optBoolean("blocked")) return;
                        onMainThread(() -> Utils.showServerErrorToast(appContext, String.valueOf(answer)));
                    }

                    @Override
                    public void onTimeout() {
                        // A lost connection calls this without stopping the timer, which would call it again
                        cancelTimer();
                        onMainThread(() -> Utils.showBadConnectionToast(appContext));
                    }
                });
    }

    private static void onMainThread(Runnable runnable) {
        new Handler(Looper.getMainLooper()).post(runnable);
    }
}
