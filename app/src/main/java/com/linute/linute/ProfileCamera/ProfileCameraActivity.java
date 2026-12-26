package com.linute.linute.ProfileCamera;

import androidx.activity.OnBackPressedCallback;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.core.content.ContextCompat;
import androidx.appcompat.app.AppCompatActivity;
import android.util.Log;

import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.BaseSocketActivity;
import com.linute.linute.UtilsAndHelpers.StoragePermissions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Created by QiFeng on 7/5/16.
 */
public class ProfileCameraActivity extends BaseSocketActivity {

    public static final String TAG = ProfileCameraActivity.class.getSimpleName();
    public static final int TYPE_GALLERY = 99;
    public static final int TYPE_CAMERA = 100;
    public static final String TYPE_KEY = "profile_cam_type";

    private int mType;

    /**
     * Needs intent:
     * TYPE - Gallery for picking and cropping
     * Camera for taking pictures
     */

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.squarecamera__activity_camera);

        Intent i = getIntent();
        if (i != null) mType = i.getIntExtra(TYPE_KEY, TYPE_CAMERA);
        else mType = TYPE_CAMERA;

        // From the gallery, back leaves the confirm step too
        if (mType == TYPE_GALLERY) {
            getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
                @Override
                public void handleOnBackPressed() {
                    finish();
                }
            });
        }

        if (savedInstanceState == null) {
            if (mType == TYPE_GALLERY) {
                replaceWithoutAddingToBackstack(new ProfilePictureGalleryFragment());
            } else {
                requestPermissions();
                if (mHasWriteAndCameraPermission) {
                    replaceWithoutAddingToBackstack(new ProfilePictureCamera());
                }
            }
        }
    }


    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putInt(TYPE_KEY, mType);
        super.onSaveInstanceState(outState);
    }


    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        mType = savedInstanceState.getInt(TYPE_KEY);
    }


    @Override
    protected void onResume() {
        super.onResume();

        if (mReceivedRequestPermissionResults) { //only runs if we have updated permissions information
            clearBackStack();
            if (mHasWriteAndCameraPermission)
                replaceWithoutAddingToBackstack(new ProfilePictureCamera());
            else replaceWithoutAddingToBackstack(new ProfilePermissionRationalFragment());
            mReceivedRequestPermissionResults = false;
        }
    }

    protected static final int REQUEST_PERMISSIONS = 23;

    public void requestPermissions() {
        List<String> permissions = new ArrayList<>();
        //check for camera
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.CAMERA);
        }
        //check for write
        if (!StoragePermissions.canWrite(this)) {
            Collections.addAll(permissions, StoragePermissions.WRITE);
        }

        //we need permissions
        if (!permissions.isEmpty()) {
            ActivityCompat.requestPermissions(this,
                    permissions.toArray(new String[permissions.size()]),
                    REQUEST_PERMISSIONS);
        } else {
            //we have permissions : show camera
            mHasWriteAndCameraPermission = true;
        }
    }

    protected boolean mReceivedRequestPermissionResults = false;
    private boolean mHasWriteAndCameraPermission = false;

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        switch (requestCode) {
            case REQUEST_PERMISSIONS:

                mReceivedRequestPermissionResults = true;

                for (int result : grantResults) // if we didn't get approved for a permission, show permission needed frag
                    if (result != PackageManager.PERMISSION_GRANTED) {
                        mHasWriteAndCameraPermission = false;
                        return;
                    }

                mHasWriteAndCameraPermission = true;
                break;
            default:
                super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        }
    }

    public void replaceFragment(Fragment fragment) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment, TAG)
                .addToBackStack(null)
                .commit();
    }

    private void clearBackStack() {
        getSupportFragmentManager().popBackStack(TAG, FragmentManager.POP_BACK_STACK_INCLUSIVE);
    }

    public void replaceWithoutAddingToBackstack(Fragment fragment) {
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
    }


    public int getType() {
        return mType;
    }
}
