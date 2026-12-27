package com.linute.linute.LoginAndSignup.SignUpFragments;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.core.content.ContextCompat;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.linute.linute.API.CodeProof;
import com.linute.linute.API.LSDKUser;
import com.linute.linute.LoginAndSignup.PreLoginActivity;
import com.linute.linute.ProfileCamera.ProfileCameraActivity;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;
import com.linute.linute.UtilsAndHelpers.LinuteUser;
import com.linute.linute.UtilsAndHelpers.Utils;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.HashMap;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

import io.reactivex.rxjava3.schedulers.Schedulers;

/**
 * Created by QiFeng on 7/31/16.
 */
public class SignUpProfilePicture extends Fragment implements DialogInterface.OnClickListener {

    public static final String TAG = SignUpProfilePicture.class.getSimpleName();
    private ImageView vProfileImage;
    private SignUpInfo mSignUpInfo;
    private Button vButton;

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_sign_up_profile, container, false);

        vProfileImage = (ImageView) root.findViewById(R.id.profile_image);
        mSignUpInfo = ((SignUpParentFragment) getParentFragment()).getSignUpInfo();

        vButton = (Button) root.findViewById(R.id.create);

        if (mSignUpInfo.getImage() != null) {
            Glide.with(this)
                    .asBitmap()
                    .load(mSignUpInfo.getImage())
                    .placeholder(R.color.seperator_color)
                    .into(vProfileImage);

            activateButton(true);
        } else {
            activateButton(false);
        }

        vProfileImage.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startCameraChoices();
            }
        });

        root.findViewById(R.id.button).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startCameraChoices();
            }
        });

        vButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                createAccount();
            }
        });

        return root;
    }


    private void startCameraChoices() {
        if (getActivity() == null) return;
        String[] options = {"Camera", "Photo Gallery"};
        new AlertDialog.Builder(getActivity())
                .setItems(options, this)
                .show();
    }

    private static final int REQUEST_PHOTO = 34;

    @Override
    public void onClick(DialogInterface dialog, int which) {
        switch (which) {
            case 0:
                startCamera(ProfileCameraActivity.TYPE_CAMERA);
                break;
            case 1:
                startCamera(ProfileCameraActivity.TYPE_GALLERY);
                break;
            default:
                break;
        }
    }


    private void startCamera(int type) {
        Intent i = new Intent(getActivity(), ProfileCameraActivity.class);
        i.putExtra(ProfileCameraActivity.TYPE_KEY, type);
        startActivityForResult(i, REQUEST_PHOTO);
    }

    private void createAccount() {
        if (getContext() == null) return;

        final ProgressDialog dialog = ProgressDialog.show(getContext(), "", "Creating account...", true, false);
        Schedulers.io().scheduleDirect(new Runnable() {
            @Override
            public void run() {
                sendInfoToServer(getParams(), dialog);
            }
        });
    }


    private HashMap<String, Object> getParams() {
        HashMap<String, Object> info = new HashMap<>();

        info.put("email", mSignUpInfo.getEmail());
        info.put("password", mSignUpInfo.getPassword());
        info.put("firstName", mSignUpInfo.getFirstName());
        info.put("lastName", mSignUpInfo.getLastName());
        info.put("timeZone", Utils.getTimeZone());
        String college = mSignUpInfo.collegeIdToSend();
        if (college != null) info.put("college", college);
        if (mSignUpInfo.getProof() != null) info.put("proof", mSignUpInfo.getProof());

        try {
            if (mSignUpInfo.getImage() != null) {
                info.put("profileImage",
                        Utils.encodeImageBase64(
                                Bitmap.createScaledBitmap(
                                        MediaStore.Images.Media.getBitmap(getActivity().getContentResolver(), mSignUpInfo.getImage()),
                                        720,
                                        720,
                                        false)));
            }
        } catch (IOException | NullPointerException e) {
            e.printStackTrace();
        }


        return info;
    }


    private void sendInfoToServer(HashMap<String, Object> params, final ProgressDialog dialog) {
        if (getActivity() == null) return;
        final String proof = (String) params.get("proof");

        new LSDKUser(getActivity()).createUser(params, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            dialog.dismiss();
                            Utils.showBadConnectionToast(getActivity());
                        }
                    });
                }
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    mSignUpInfo.setProof(null); // the account exists, it is used up
                    try {
                        String responseString = response.body().string();
                        PreLoginActivity activity = (PreLoginActivity) getActivity();
                        if (activity != null) {
                            persistData(new LinuteUser(new JSONObject(responseString)), activity); //save data
                            activity.runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    dialog.dismiss();
                                }
                            });
                            activity.goToNextActivity();
                        }

                    } catch (JSONException e) {
                        e.printStackTrace();
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    dialog.dismiss();
                                    Utils.showServerErrorToast(getActivity());
                                }
                            });
                        }
                    }


                } else {
                    final int status = response.code();
                    final String body = response.body().string();
                    Log.e(TAG, "onResponse: " + body);
                    if (getActivity() != null) {
                        getActivity().runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                dialog.dismiss();
                                if (!CodeProof.showIfStale(getActivity(), proof, status))
                                    Utils.showServerErrorToast(getActivity(), body);
                            }
                        });
                    }
                }
            }
        });
    }


    private void persistData(LinuteUser user, PreLoginActivity activity) {
        SharedPreferences.Editor sharedPreferences = activity.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).edit();
        sharedPreferences.putString("profileImage", user.getProfileImage());
        sharedPreferences.putString("userID", user.getUserID());
        sharedPreferences.putString("firstName", user.getFirstName());
        sharedPreferences.putString("lastName", user.getLastName());
        sharedPreferences.putString("status", user.getStatus());
        sharedPreferences.putString("dob", user.getDob());
        sharedPreferences.putInt("sex", user.getSex());
        sharedPreferences.putString("phone", user.getPhone());
        sharedPreferences.putString("collegeName", user.getCollegeName());
        sharedPreferences.putString("collegeId", user.getCollegeId());
        sharedPreferences.putString("campus", user.getCampus());
        sharedPreferences.putString("socialFacebook", user.getSocialFacebook());
        sharedPreferences.putString("email", user.getEmail());

        sharedPreferences.putString("userToken", user.getUserToken());
        sharedPreferences.putString("userName", user.getUserName());
        sharedPreferences.putString("points", user.getPoints());

        sharedPreferences.putString("lastLoginEmail", user.getEmail());

        sharedPreferences.putBoolean("isLoggedIn", true);

        sharedPreferences.putBoolean("notif_follow", true);
        sharedPreferences.putBoolean("notif_message", true);
        sharedPreferences.putBoolean("notif_mention", true);
        sharedPreferences.putBoolean("notif_alsoComment", true);
        sharedPreferences.putBoolean("notif_comment", true);
        sharedPreferences.putBoolean("notif_like", true);
        sharedPreferences.putBoolean("notif_campusPosts", false);
        sharedPreferences.apply();
    }


    private void activateButton(boolean act) {
        if (act) {
            vButton.setBackgroundResource(R.drawable.active_button);
            vButton.setTextColor(ContextCompat.getColor(vButton.getContext(), R.color.pure_white));
            vButton.setText("Finish");
        } else {
            vButton.setBackgroundResource(R.drawable.inactive_button);
            vButton.setTextColor(ContextCompat.getColor(vButton.getContext(), R.color.secondaryColor));
            vButton.setText("Skip");
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if ((requestCode == REQUEST_PHOTO) && resultCode == Activity.RESULT_OK) { //photo came back from crop
            Uri image = data.getData();
            if (getActivity() == null || image == null) return;
            mSignUpInfo.setImage(image);
            Glide.with(this)
                    .asBitmap()
                    .load(image)
                    .into(vProfileImage);
            activateButton(true);
        }
    }
}
