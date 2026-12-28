package com.linute.linute.LoginAndSignup;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.content.Context;
import android.os.Bundle;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.appcompat.widget.Toolbar;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ViewFlipper;

import com.linute.linute.API.LSDKUser;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.Utils;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Locale;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

/**
 * Created by QiFeng on 2/6/16.
 */
public class ForgotPasswordFragment extends Fragment {

    public final String TAG = ForgotPasswordFragment.class.getSimpleName();

    private ViewFlipper mViewFlipper;

    private String mEmailString;

    private int mCurrentViewFlipperIndex;

    private ProgressBar mProgressBar1;
    private ProgressBar mProgressBar2;
    private ProgressBar mProgressBar3;

    private EditText mEmailView;
    private EditText mPinCodeView;
    private EditText mPasswordView;

    //layer 1
    private Button mNextButton;

    //layer 2
    private View mLayerTwoButtons;

    //layer 3
    private Button mChangePassButton;

    private TextView mEmailConfirmTextView;

    private Toolbar mToolbar;

    public ForgotPasswordFragment() {

    }


    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View rootView = inflater.inflate(R.layout.fragment_forgot_password, container, false);

        mViewFlipper = (ViewFlipper) rootView.findViewById(R.id.forgotPass_view_flipper);
        mPasswordView = (EditText) rootView.findViewById(R.id.forgotPas_password_text);



        setUpViewFlipper(rootView);
        bindViews(rootView);

        setUpOnClickListeners();

        return rootView;
    }


    @Override
    public void onResume() {
        super.onResume();
        if (mViewFlipper.getDisplayedChild() != mCurrentViewFlipperIndex)
            mViewFlipper.setDisplayedChild(mCurrentViewFlipperIndex);
    }

    private void setUpViewFlipper(View root) {
        mViewFlipper.setInAnimation(getActivity(), R.anim.slide_in_right);
        mViewFlipper.setOutAnimation(getActivity(), R.anim.slide_out_left);
    }

    private void setUpOnClickListeners() {
        mNextButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                checkEmailAndGetPinCode();
            }
        });

        mChangePassButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                updateUserInfo();
            }
        });
    }


    @Override
    public void onSaveInstanceState(Bundle outState) {
        outState.putString("mSavedEmail", mEmailString);
        outState.putInt("mCurrentFlipperIndex", mCurrentViewFlipperIndex);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onViewStateRestored(Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        if (savedInstanceState != null) {
            mCurrentViewFlipperIndex = savedInstanceState.getInt("mCurrentFlipperIndex");
            mEmailString = savedInstanceState.getString("mSavedEmail");
            if (mEmailString != null) {
                mEmailView.setText(mEmailString);
                mEmailConfirmTextView.setText(mEmailString);
            }
        }
    }


    private void bindViews(View root) {
        mEmailView = (EditText) root.findViewById(R.id.forgot_password_email_text);

        mProgressBar1 = (ProgressBar) root.findViewById(R.id.forgotPass_progress_bar0);
        mProgressBar2 = (ProgressBar) root.findViewById(R.id.forgotPass_progress_bar1);
        mProgressBar3 = (ProgressBar) root.findViewById(R.id.forgotPass_progress_bar2);

        mNextButton = (Button) root.findViewById(R.id.forgot_password_verify_email_button);
        mLayerTwoButtons = root.findViewById(R.id.forgotPass_code_verify_buttons);

        mPinCodeView = (EditText) root.findViewById(R.id.forgotPass_verify_code);

        mEmailConfirmTextView = (TextView) root.findViewById(R.id.forgotPass_email_confirm_text_view);

        mChangePassButton = (Button) root.findViewById(R.id.forgotPass_change_password);

        mToolbar = (Toolbar) root.findViewById(R.id.toolbar);
        mToolbar.setBackgroundColor(0);
        mToolbar.setNavigationIcon(R.drawable.ic_action_navigation_arrow_back_inverted);
        mToolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switch(mCurrentViewFlipperIndex){
                    case 1:

                        enterNewEmail();
                        break;
                    case 2:
                        mViewFlipper.showPrevious();
                        mCurrentViewFlipperIndex--;
                        break;
                    default:
                        getActivity().getSupportFragmentManager().popBackStack();
                        break;

                }
            }
        });
/*

        root.findViewById(R.id.forgotPass_enter_new_email).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                enterNewEmail();
            }
        });
*/


        root.findViewById(R.id.forgotPass_verify_code_button).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                verifyCode();
            }
        });
    }


    public void enterNewEmail() {
        setToGoBackAnimation(true); //change animations
        mPinCodeView.setText("");
        mViewFlipper.showPrevious();
        mCurrentViewFlipperIndex--;
        mEmailString = null;
        setToGoBackAnimation(false);  //change animations
    }


    public void verifyCode() {
        mPinCodeView.setError(null);
        if (getContext() != null) {
            showProgress(true, 1);
            new LSDKUser(getContext()).checkPincode(mEmailString, mPinCodeView.getText().toString(), new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    if (getActivity() != null){
                        getActivity().runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (getActivity() != null)
                                    Utils.showBadConnectionToast(getActivity());

                                showProgress(false, 1);
                            }
                        });
                    }
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {

                    if (response.isSuccessful()){
                        if (getActivity() != null){
                            getActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    mCurrentViewFlipperIndex++;
                                    mViewFlipper.showNext();
                                }
                            });
                        }
                    }else {
                        if (getActivity() != null){
                            getActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    showProgress(false, 1);
                                    mPinCodeView.setError("Invalid pin");
                                    mPinCodeView.requestFocus();
                                }
                            });
                        }
                    }
                    response.body().close();
                }
            });
        }
    }

    private void setToGoBackAnimation(boolean goBack) {
        if (getActivity() == null) return;
        mViewFlipper.setInAnimation(getActivity(), goBack ? R.anim.slide_in_left : R.anim.slide_in_right);
        mViewFlipper.setOutAnimation(getActivity(), goBack ? R.anim.slide_out_right : R.anim.slide_out_left);

    }

    private void showProgress(final boolean show, final int currentViewIndex) {

        int shortAnimTime = getResources().getInteger(android.R.integer.config_shortAnimTime);

        final View progressBar;
        final View button;

        switch (currentViewIndex) {
            case 0:
                progressBar = mProgressBar1;
                button = mNextButton;
                break;
            case 1:
                progressBar = mProgressBar2;
                button = mLayerTwoButtons;
                break;
            case 2:
                progressBar = mProgressBar3;
                button = mChangePassButton;
                break;
            default:
                return;
        }

        button.setVisibility(show ? View.GONE : View.VISIBLE);
        button.animate().setDuration(shortAnimTime).alpha(
                show ? 0 : 1).setListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                button.setVisibility(show ? View.GONE : View.VISIBLE);
            }
        });

        progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        progressBar.animate().setDuration(shortAnimTime).alpha(
                show ? 1 : 0).setListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
            }
        });
    }


    private void checkEmailAndGetPinCode() {

        final String email = normalizeResetEmail(mEmailView.getText().toString());

        if (checkEmail(email)) {

            mEmailString = email;
            mEmailConfirmTextView.setText(mEmailString);

            if (getActivity() == null) return;

            showProgress(true, 0);

            new LSDKUser(getActivity()).resetPassword(email, new Callback() {

                @Override
                public void onFailure(Call call, IOException e) {
                    failedConnectionWithCurrentView(0);
                }

                @Override
                public void onResponse(Call call, Response response) {
                    final int error;
                    try (Response ignored = response) {
                        error = resetEmailError(response.code(), response.body().string());
                    } catch (IOException e) {
                        failedConnectionWithCurrentView(0);
                        return;
                    }

                    if (getActivity() != null) {
                        getActivity().runOnUiThread(() -> {
                            showProgress(false, 0);
                            if (error == 0) {
                                mViewFlipper.showNext();
                                mCurrentViewFlipperIndex++;
                            } else {
                                mEmailView.setError(getString(error));
                            }
                        });
                    }
                }
            });
        } else {
            showProgress(false, 0);
        }
    }


    static String normalizeResetEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    static int resetEmailError(int status, String responseBody) {
        if (status == 200 || status == 404) {
            try {
                Object reset = new JSONObject(responseBody).opt("reset");
                if (status == 200 && Boolean.TRUE.equals(reset)) {
                    return 0;
                }
                if (Boolean.FALSE.equals(reset)) {
                    return status == 404 ? R.string.forgot_password_unknown_email
                            : R.string.forgot_password_external_account;
                }
            } catch (JSONException ignored) {
                // An unexpected body cannot confirm that a code was sent.
            }
        }
        switch (status) {
            case 400:
                return R.string.forgot_password_invalid_request;
            case 429:
                return R.string.forgot_password_rate_limited;
            case 500:
                return R.string.forgot_password_send_failed;
            default:
                return R.string.error_communicating_server;
        }
    }

    private boolean checkEmail(String emailString) {
        //if empty return false
        if (TextUtils.isEmpty(emailString)) {
            mEmailView.setError(getString(R.string.error_field_required));
            mEmailView.requestFocus();
            return false;
        }

        //invalid email
        else if (!emailString.contains("@") || emailString.startsWith("@") || emailString.contains("@.")) {
            mEmailView.setError(getString(R.string.error_invalid_email));
            mEmailView.requestFocus();
            return false;
        }

        //good email
        else {
            return true;
        }
    }


    private boolean isPasswordValid(String password) {
        //longer than 5 and doesn't contain whitespace
        return password.length() >= 6 && !password.contains(" ");
    }

    private void failedConnectionWithCurrentView(final int index) {
        if (getActivity() == null) return;
        getActivity().runOnUiThread(new Runnable() {
            @Override
            public void run() {
                showProgress(false, index);
                Utils.showBadConnectionToast(getActivity());
            }
        });
    }


    private void updateUserInfo() {
        final String password = mPasswordView.getText().toString();

        if (isPasswordValid(password)) {
            if (getActivity() == null) return;

            showProgress(true, 2);
            new LSDKUser(getActivity()).resetPassword(mEmailString, mPinCodeView.getText().toString(), password, new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    if (getActivity() != null){
                        getActivity().runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Utils.showBadConnectionToast(getActivity());
                                showProgress(false, 2);
                            }
                        });
                    }
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    if (response.isSuccessful()){
                        //Log.i(TAG, "onResponse: "+response.body().string());
                        if (getActivity() != null){
                            getActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    showProgress(false, 2);
                                    Toast.makeText(getActivity(), R.string.password_reset_done, Toast.LENGTH_LONG).show();
                                    getFragmentManager().popBackStack();
                                }
                            });
                        }
                    }else {
                        Log.i(TAG, "onResponse: "+response.body().string());
                        if (getActivity() != null){
                            getActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    showProgress(false, 2);
                                    Utils.showServerErrorToast(getActivity());
                                }
                            });
                        }
                    }
                }
            });
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        if (mEmailView.hasFocus()){
            final InputMethodManager imm = (InputMethodManager) getActivity().getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(mEmailView.getWindowToken(), 0);
        }
    }
}
