package com.linute.linute.MainContent.CreateContent.Share;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import com.linute.linute.LaunchActivity;
import com.linute.linute.MainContent.MainActivity;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Share target ("Share → Tapt" from the gallery or another app). Copies the first shared image or
 * video into app storage while the sender's permission grant is still valid, then hands it to
 * MainActivity, which opens the post composer. When nobody is signed in, the share waits in
 * SharedMedia until sign-in reaches MainActivity.
 */
public class ShareActivity extends Activity {

    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private final Handler mMain = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        ProgressBar progress = new ProgressBar(this);
        root.addView(progress, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        setContentView(root);

        // Recreated after process death: the grant is gone and the copy either finished or didn't.
        if (savedInstanceState != null) {
            finish();
            return;
        }
        handle(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handle(intent);
    }

    @Override
    protected void onDestroy() {
        mExecutor.shutdown();
        super.onDestroy();
    }

    private void handle(Intent intent) {
        List<Uri> uris = intent == null ? null : SharedMedia.streams(intent);
        if (uris == null || uris.isEmpty()) {
            fail(R.string.share_unsupported);
            return;
        }

        final Uri uri = uris.get(0);
        final String mime = SharedMedia.typeOf(this, uri);
        final ShareRules.Kind kind = ShareRules.kindOf(mime, intent.getType());
        if (kind == ShareRules.Kind.UNSUPPORTED) {
            fail(R.string.share_unsupported);
            return;
        }
        if (uris.size() > 1) {
            Toast.makeText(this, R.string.share_first_only, Toast.LENGTH_LONG).show();
        }

        final Context app = getApplicationContext();
        mExecutor.execute(() -> {
            try {
                File file = SharedMedia.importMedia(app, uri, kind, mime);
                mMain.post(() -> openComposer(app, file, kind));
            } catch (SharedMedia.ShareException e) {
                mMain.post(() -> fail(e.messageRes));
            }
        });
    }

    private void openComposer(Context app, File file, ShareRules.Kind kind) {
        // Backed out while the copy ran.
        if (isFinishing() || isDestroyed()) return;
        SharedMedia.savePending(app, file, kind);

        Intent next;
        if (isSignedIn(app)) {
            // Brings a running Tapt forward (MainActivity.onNewIntent) or starts it fresh.
            next = new Intent(app, MainActivity.class);
            next.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        } else {
            Toast.makeText(app, R.string.share_sign_in_first, Toast.LENGTH_LONG).show();
            // Sign-in, sign-up and the college picker all end in MainActivity, which picks it up.
            next = new Intent(app, LaunchActivity.class);
            next.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        }
        startActivity(next);
        finish();
    }

    private static boolean isSignedIn(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, MODE_PRIVATE);
        return prefs.getBoolean("isLoggedIn", false)
                && prefs.getString("userToken", null) != null
                && prefs.getString("collegeName", null) != null
                && prefs.getString("collegeId", null) != null;
    }

    private void fail(int messageRes) {
        Toast.makeText(getApplicationContext(), messageRes, Toast.LENGTH_LONG).show();
        finish();
    }
}
