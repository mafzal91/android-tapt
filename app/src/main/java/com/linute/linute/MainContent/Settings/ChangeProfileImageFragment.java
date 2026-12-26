package com.linute.linute.MainContent.Settings;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Fragment;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import androidx.annotation.Nullable;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.signature.ObjectKey;
import com.bumptech.glide.util.Util;
import com.linute.linute.API.LSDKUser;
import com.linute.linute.LoginAndSignup.PreLoginActivity;
import com.linute.linute.LoginAndSignup.SignUpFragments.SignUpProfilePicture;
import com.linute.linute.ProfileCamera.ProfileCameraActivity;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;
import com.linute.linute.UtilsAndHelpers.LinuteUser;
import com.linute.linute.UtilsAndHelpers.Utils;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.disposables.Disposable;
import io.reactivex.rxjava3.schedulers.Schedulers;

public class ChangeProfileImageFragment extends Fragment {

    public static final String TAG = ChangeProfileImageFragment.class.getSimpleName();

    private boolean mHasChangedImage = false; //won't allow send unless user actually makes a change

    private TextView mEditButton;
    private TextView mSaveButton;
    private View mButtonLayer;

    private ImageView mImageView;
    private SharedPreferences mSharedPreferences;
    private ProgressBar mProgressBar;
    private Uri mImageUri;
    private Disposable mEncoding;
    private boolean mCloseOnResume = false; //saved while the app was in the background


    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View rootView = inflater.inflate(R.layout.fragment_change_profile_image, container, false);
        mSharedPreferences = getActivity().getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE);

        bindViews(rootView);
        setDefaultValues();
        setUpOnClickListeners();

        ((EditProfileInfoActivity) getActivity()).setTitle("Photo");

        return rootView;
    }

    private void bindViews(View rootView) {
        mSaveButton = (TextView) rootView.findViewById(R.id.changeprofileimage_save_button);
        mEditButton = (TextView) rootView.findViewById(R.id.changeprofileimage_change_button);
        mButtonLayer = rootView.findViewById(R.id.changeprofileimage_buttons);

        mImageView = (ImageView) rootView.findViewById(R.id.changeprofileimage_image);

        mProgressBar = (ProgressBar) rootView.findViewById(R.id.changeprofileimage_progressbar);
    }

    private void setUpOnClickListeners() {
        mEditButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());
                builder.setTitle("Image Source");
                String[] options = {"Camera", "Photo Gallery"};
                builder.setItems(options, actionListener);
                builder.create().show();
            }
        });
        mSaveButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!mHasChangedImage || getActivity() == null)
                    return; //no edits to image

                showProgress(true);
                saveImage();
            }
        });
    }


    //select between camera and photogallery
    DialogInterface.OnClickListener actionListener = new DialogInterface.OnClickListener() {
        @Override
        public void onClick(DialogInterface dialog, int which) {
            int type;
            int request;
            switch (which) {
                case 0:
                    type = ProfileCameraActivity.TYPE_CAMERA;
                    request = REQUEST_TAKE_PHOTO;
                    break;
                case 1:
                    type = ProfileCameraActivity.TYPE_GALLERY;
                    request = REQUEST_GALLERY;
                    break;
                default:
                    return;
            }

            Intent i = new Intent(getActivity(), ProfileCameraActivity.class);
            i.putExtra(ProfileCameraActivity.TYPE_KEY, type);
            startActivityForResult(i, request);
        }
    };


    private void setDefaultValues() {
        Glide.with(this)
                .asBitmap()
                .load(Utils.getImageUrlOfUser(mSharedPreferences.getString("profileImage", "")))
                .signature(new ObjectKey(mSharedPreferences.getString("imageSigniture", "000")))
                .placeholder(R.drawable.image_loading_background)
                .diskCacheStrategy(DiskCacheStrategy.RESOURCE) //only cache the scaled image
                .into(mImageView);
    }


    private void saveImage() {
        // Leaving the screen before the upload starts cancels it
        final Context context = getActivity().getApplicationContext();
        final Uri uri = mImageUri;
        mEncoding = Single
                .fromCallable(() -> Utils.encodeImageBase64(
                        Bitmap.createScaledBitmap(
                                MediaStore.Images.Media.getBitmap(context.getContentResolver(), uri),
                                1080, 1080, false)))
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(this::upload, e -> {
                    Log.e(TAG, "Can't read the picture", e);
                    Toast.makeText(getActivity(), R.string.crop_open_failed, Toast.LENGTH_SHORT).show();
                    showProgress(false);
                });
    }

    private void upload(String image) {
        final EditProfileInfoActivity activity = (EditProfileInfoActivity) getActivity();
        Map<String, Object> userInfo = new HashMap<>();
        userInfo.put("profileImage", image);

        new LSDKUser(activity).updateUserInfo(userInfo, null, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                activity.runOnUiThread(() -> {
                    Utils.showBadConnectionToast(activity);
                    if (isOnScreen()) showProgress(false);
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    try {
                        LinuteUser user = new LinuteUser(new JSONObject(response.body().string()));
                        persistData(user);

                        mHasChangedImage = false;

                        activity.runOnUiThread(() -> {
                            Utils.showSavedToast(activity);
                            activity.setMainActivityNeedsToUpdate(true);
                            if (!isOnScreen()) return;
                            showProgress(false);
                            if (isResumed()) getFragmentManager().popBackStack();
                            else mCloseOnResume = true; // going back now would crash
                        });
                    } catch (JSONException e) {
                        e.printStackTrace();
                        serverError();
                    }
                } else {
                    Log.v(TAG, response.body().string());
                    serverError();
                }
            }

            private void serverError() {
                activity.runOnUiThread(() -> {
                    Utils.showServerErrorToast(activity);
                    if (isOnScreen()) showProgress(false);
                });
            }
        });
    }

    /** False once the person has left, which can be while the picture uploads. */
    private boolean isOnScreen() {
        return isAdded() && getView() != null;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mCloseOnResume) {
            mCloseOnResume = false;
            getFragmentManager().popBackStack();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (mEncoding != null) mEncoding.dispose();
    }


    private static final int REQUEST_TAKE_PHOTO = 1;
    private static final int REQUEST_GALLERY = 111;

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if ((requestCode == REQUEST_TAKE_PHOTO || requestCode == REQUEST_GALLERY)
                && resultCode == Activity.RESULT_OK) { //got response from camera
            mImageUri = data.getData();
            if (mImageUri != null) {
                Glide.with(this)
                        .asBitmap()
                        .load(mImageUri)
                        .placeholder(android.R.color.black)
                        .dontAnimate()
                        .into(mImageView);

                mHasChangedImage = true;
            }
        }
    }


    private void persistData(LinuteUser user) {
        mSharedPreferences.edit().putString("profileImage", user.getProfileImage()).apply();
        mSharedPreferences.edit().putString("imageSigniture", new Random().nextInt() + "").apply();
    }

    private void showProgress(final boolean show) {
        int shortAnimTime = getResources().getInteger(android.R.integer.config_shortAnimTime);

        mButtonLayer.setVisibility(show ? View.GONE : View.VISIBLE);
        mButtonLayer.animate().setDuration(shortAnimTime).alpha(
                show ? 0 : 1).setListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                mButtonLayer.setVisibility(show ? View.GONE : View.VISIBLE);
            }
        });

        mProgressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        mProgressBar.animate().setDuration(shortAnimTime).alpha(
                show ? 1 : 0).setListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                mProgressBar.setVisibility(show ? View.VISIBLE : View.GONE);
            }
        });

        setFocusable(!show);
    }

    private void setFocusable(boolean focusable) {
        mImageView.setClickable(focusable);
    }

}

