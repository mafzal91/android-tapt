package com.linute.linute.MainContent.CreateContent.Gallery;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.FragmentManager;
import androidx.core.content.ContextCompat;

import com.linute.linute.MainContent.CreateContent.Share.ShareRules;
import com.linute.linute.MainContent.EditScreen.Dimens;
import com.linute.linute.MainContent.EditScreen.EditFragment;
import com.linute.linute.MainContent.EditScreen.PostOptions;
import com.linute.linute.R;
import com.linute.linute.SquareCamera.CameraActivity;
import com.linute.linute.UtilsAndHelpers.BaseSocketActivity;
import com.linute.linute.UtilsAndHelpers.StoragePermissions;

import java.io.IOException;

/**
 * Created by mikhail on 8/20/16.
 */

//// TODO: 8/30/16 Permission
public class GalleryActivity extends BaseSocketActivity {
    public static final String TAG = GalleryActivity.class.getSimpleName();
    public static final int REQ_READ_EXT_STORAGE = 52;

    private int mGalleryType;
    private int mReturnType;
    public static final String ARG_GALLERY_TYPE = "gallery_type";
    public static final String ARG_RETURN_TYPE = "return_type";
    public static final String ARG_POST_OPTIONS = "post_options";
    /** Share → Tapt: a file already in app storage to open straight in the composer. */
    public static final String ARG_SHARED_PATH = "shared_path";
    /** Share → Tapt: ShareRules.Kind name of ARG_SHARED_PATH. */
    public static final String ARG_SHARED_KIND = "shared_kind";


    public static final int PICK_IMAGE = 0;
    public static final int PICK_VIDEO = 1;
    public static final int PICK_ALL = 2;

    private PostOptions mPostOptions;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_gallery);

        Intent intent = getIntent();
        mGalleryType = intent.getIntExtra(ARG_GALLERY_TYPE, PICK_ALL);
        mReturnType = intent.getIntExtra(ARG_RETURN_TYPE, CameraActivity.RETURN_URI_AND_PRIVACY);
        mPostOptions = intent.getParcelableExtra(ARG_POST_OPTIONS);

        String sharedPath = intent.getStringExtra(ARG_SHARED_PATH);
        if (sharedPath != null) {
            // The composer restores itself after a recreate.
            if (savedInstanceState == null) openShared(sharedPath, intent.getStringExtra(ARG_SHARED_KIND));
            return;
        }

        getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);

        if (hasReadPermission()) {
            addPickerFragment();
        } else {
            addPermissionsFragment();
        }
    }

    /**
     * Opens a shared photo or video in the composer, the same way picking it from the gallery
     * does. The file is Tapt's own copy, so no storage permission is needed.
     */
    private void openShared(String path, String kindName) {
        if (mPostOptions == null) {
            mPostOptions = new PostOptions(PostOptions.ContentType.None, PostOptions.ContentSubType.Post, null);
        }
        Dimens dimens;
        try {
            if (ShareRules.Kind.VIDEO.name().equals(kindName)) {
                MediaMetadataRetriever info = new MediaMetadataRetriever();
                try {
                    info.setDataSource(path);
                    dimens = PickerFragment.videoDimens(info);
                } finally {
                    try {
                        info.release();
                    } catch (IOException ignored) {
                    }
                }
                mPostOptions.type = PostOptions.ContentType.UploadedVideo;
            } else {
                dimens = PickerFragment.imageDimens(path);
                mPostOptions.type = PostOptions.ContentType.UploadedPhoto;
            }
        } catch (RuntimeException e) {
            Toast.makeText(this, R.string.share_unreadable, Toast.LENGTH_LONG).show();
            setResult(RESULT_CANCELED);
            finish();
            return;
        }

        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container,
                        EditFragment.newInstance(Uri.parse(path), mReturnType, dimens, mPostOptions),
                        EditFragment.TAG)
                .commit();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mPermissionUpdated){
            mPermissionUpdated = false;
            if (hasReadPermission()) {
                addPickerFragment();
            } else {
                addPermissionsFragment();
            }
        }
    }

    private void addPickerFragment() {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, PickerFragment.newInstance(mGalleryType, mReturnType, mPostOptions)).commit();
    }


    private void addPermissionsFragment() {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, new PermissionFragment()).commit();
    }

    @Override
    public void onBackPressed() {
        if (getSupportFragmentManager().getBackStackEntryCount() == 0)
            setResult(RESULT_CANCELED);

        super.onBackPressed();

    }

    private boolean mPermissionUpdated = false;

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        //super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        switch (requestCode) {
            case REQ_READ_EXT_STORAGE:
                mPermissionUpdated = true;
                break;
        }
    }

    //Permissions
    private boolean hasPermission(String permission) {
        return ContextCompat.checkSelfPermission(this, permission)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasReadPermission() {
        return StoragePermissions.canRead(this);
    }

    public void getReadPermission() {
        ActivityCompat.requestPermissions(this, StoragePermissions.READ, REQ_READ_EXT_STORAGE);
    }
}
