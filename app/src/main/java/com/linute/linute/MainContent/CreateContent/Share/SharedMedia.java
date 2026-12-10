package com.linute.linute.MainContent.CreateContent.Share;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Media shared into Tapt from another app: reading the share intent, copying the item into app
 * storage (the composer works on file paths, like the in-app gallery), and holding it until the
 * composer opens, which can be after sign-in.
 */
public final class SharedMedia {

    private static final String DIR = "shared";
    private static final String PREF_PATH = "sharedMediaPath";
    private static final String PREF_KIND = "sharedMediaKind";
    private static final String PREF_AT = "sharedMediaAt";

    /** A copied item waiting for the composer. */
    public static final class Pending {
        public final String path;
        public final ShareRules.Kind kind;

        Pending(String path, ShareRules.Kind kind) {
            this.path = path;
            this.kind = kind;
        }
    }

    /** Thrown when a shared item can't be used; carries the message to show. */
    public static final class ShareException extends Exception {
        @StringRes
        public final int messageRes;

        ShareException(@StringRes int messageRes) {
            super();
            this.messageRes = messageRes;
        }
    }

    private SharedMedia() {
    }

    /** Every content URI in an ACTION_SEND / ACTION_SEND_MULTIPLE intent, in order. */
    @SuppressWarnings("deprecation")
    public static List<Uri> streams(Intent intent) {
        List<Uri> uris = new ArrayList<>();
        String action = intent.getAction();
        if (Intent.ACTION_SEND.equals(action)) {
            Uri uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (uri != null) uris.add(uri);
        } else if (Intent.ACTION_SEND_MULTIPLE.equals(action)) {
            ArrayList<Uri> list = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if (list != null) {
                for (Uri uri : list) if (uri != null) uris.add(uri);
            }
        }
        // Some apps only fill ClipData.
        if (uris.isEmpty() && intent.getClipData() != null) {
            ClipData clip = intent.getClipData();
            for (int i = 0; i < clip.getItemCount(); i++) {
                Uri uri = clip.getItemAt(i).getUri();
                if (uri != null) uris.add(uri);
            }
        }
        return uris;
    }

    /** The provider's MIME type for {@code uri}, or null if it won't say. */
    @Nullable
    public static String typeOf(Context context, Uri uri) {
        try {
            return context.getContentResolver().getType(uri);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * Checks a shared item against the in-app posting limits and copies it into app storage.
     * Runs off the main thread. Videos are checked before copying so a long one isn't copied.
     */
    public static File importMedia(Context context, Uri uri, ShareRules.Kind kind, @Nullable String mime)
            throws ShareException {
        if (kind == ShareRules.Kind.VIDEO) {
            checkVideoLength(context, uri);
        }

        File dir = new File(context.getFilesDir(), DIR);
        clearDir(dir);
        if (!dir.isDirectory() && !dir.mkdirs()) throw new ShareException(R.string.share_unreadable);

        File out = new File(dir, "share-" + System.currentTimeMillis() + ShareRules.extensionFor(kind, mime));
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new ShareException(R.string.share_unreadable);
            try (OutputStream os = new FileOutputStream(out)) {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) != -1) os.write(buf, 0, n);
            }
        } catch (IOException | RuntimeException e) {
            // RuntimeException: SecurityException when the grant is missing, and similar.
            out.delete();
            throw new ShareException(R.string.share_unreadable);
        }

        if (kind == ShareRules.Kind.IMAGE) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(out.getPath(), options);
            if (options.outWidth <= 0 || options.outHeight <= 0) {
                out.delete();
                throw new ShareException(R.string.share_unreadable);
            }
        }
        return out;
    }

    private static void checkVideoLength(Context context, Uri uri) throws ShareException {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        long duration;
        try {
            retriever.setDataSource(context, uri);
            String value = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (value == null) throw new ShareException(R.string.share_unreadable);
            duration = Long.parseLong(value);
        } catch (RuntimeException e) {
            throw new ShareException(R.string.share_unreadable);
        } finally {
            try {
                retriever.release();
            } catch (IOException | RuntimeException ignored) {
            }
        }
        if (!ShareRules.isVideoLengthOk(duration)) throw new ShareException(R.string.share_video_length);
    }

    private static void clearDir(File dir) {
        File[] old = dir.listFiles();
        if (old == null) return;
        for (File f : old) f.delete();
    }

    public static void savePending(Context context, File file, ShareRules.Kind kind) {
        prefs(context).edit()
                .putString(PREF_PATH, file.getPath())
                .putString(PREF_KIND, kind.name())
                .putLong(PREF_AT, System.currentTimeMillis())
                .apply();
    }

    /** The waiting share, if any; it is cleared either way. */
    @Nullable
    public static Pending takePending(Context context) {
        SharedPreferences prefs = prefs(context);
        String path = prefs.getString(PREF_PATH, null);
        String kindName = prefs.getString(PREF_KIND, null);
        long at = prefs.getLong(PREF_AT, 0);
        if (path == null) return null;
        prefs.edit().remove(PREF_PATH).remove(PREF_KIND).remove(PREF_AT).apply();

        if (!ShareRules.isPendingFresh(at, System.currentTimeMillis()) || !new File(path).isFile()) {
            return null;
        }
        try {
            ShareRules.Kind kind = ShareRules.Kind.valueOf(kindName);
            if (kind == ShareRules.Kind.UNSUPPORTED) return null;
            return new Pending(path, kind);
        } catch (IllegalArgumentException | NullPointerException e) {
            return null;
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE);
    }
}
