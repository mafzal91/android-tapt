package com.linute.linute.LoginAndSignup.SignUpFragments;

import android.content.DialogInterface;
import android.os.Bundle;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;

import com.linute.linute.API.LSDKUser;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.Utils;

import java.io.IOException;
import java.util.Locale;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

/**
 * Created by QiFeng on 7/29/16.
 */
public class SignUpEmailFragment extends BaseSignUpFragment {

    public static final String TAG = SignUpEmailFragment.class.getSimpleName();

    private EditText vEmail;
    private EditText vPassword;
    private Button vButton;
    private View vProgress;

    private SignUpInfo mSignUpInfo;

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_sign_up_email, container, false);

        mSignUpInfo = ((SignUpParentFragment) getParentFragment()).getSignUpInfo();

        vEmail = (EditText) root.findViewById(R.id.email);
        vPassword = (EditText) root.findViewById(R.id.password);


        vEmail.addTextChangedListener(this);
        vEmail.setOnEditorActionListener(this);

        vPassword.setVisibility(View.VISIBLE);
        vPassword.setOnEditorActionListener(this);
        vPassword.addTextChangedListener(this);
        vEmail.setImeOptions(EditorInfo.IME_ACTION_NEXT);

        vButton = (Button) root.findViewById(R.id.button);
        vButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                vEmail.setError(null);
                vPassword.setError(null);
                String email = vEmail.getText().toString().trim().toLowerCase();

                // The server decides which addresses can sign up, and is-unique-email and
                // confirm-email answer with the reason when one can't.
                if (email.isEmpty()) {
                    vEmail.setError("Required field");
                    vEmail.requestFocus();
                    return;
                }

                String password = vPassword.getText().toString();
                if (!isValidPassword(password)) {
                    vPassword.setError("Passwords must be at least 6 characters");
                    vPassword.requestFocus();
                    return;
                }

                showConfirm(email, password);

            }
        });

        vProgress = root.findViewById(R.id.progress);

        return root;
    }


    @Override
    public boolean activateButton() {
        boolean password = vPassword.getVisibility() != View.VISIBLE || isValidPassword(vPassword.getText().toString());
        return !vEmail.getText().toString().trim().isEmpty() && password;
    }

    @Override
    public Button getButton() {
        return vButton;
    }

    @Override
    public String getButtonText(boolean buttonActive) {
        return buttonActive ? "Next" : "2 of 4";
    }

    @Override
    public void onDonePressed() {
        vButton.callOnClick();
    }

    @Override
    public void onViewCreated(View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        vEmail.setText(mSignUpInfo.getEmail());
    }

    private boolean isValidPassword(String pass) {
        return pass.length() >= 6 && !pass.contains(" ");
    }


    private void showConfirm(final String email, final String password) {
        if (getActivity() != null) {
            new AlertDialog.Builder(getActivity())
                    .setTitle("Confirm email")
                    .setMessage(String.format(Locale.ENGLISH, "Is this your correct email?\n%s\nWe will send a verification code to this email address.", email))
                    .setNegativeButton("no", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            dialog.dismiss();
                        }
                    })
                    .setPositiveButton("yep", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            checkEmail(email, password);
                        }
                    }).show();
        }
    }

    public void checkEmail(final String email, final String password) {
        if (getActivity() != null) {

            showProgress(true);
            new LSDKUser(getActivity()).isUniqueEmail(email, new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    if (getActivity() != null) {
                        getActivity().runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Utils.showBadConnectionToast(getContext());
                                showProgress(false);
                            }
                        });
                    }
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    //Log.d(TAG, "onResponse: "+response.body().string());
                    if (response.code() == 200) { //email was good
                        response.body().close();
                        if (getActivity() == null) return;
                        getActivity().runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                // Left this screen while the check was running. By now the sign-up
                                // can be about another address.
                                if (!isAdded()) return;
                                mSignUpInfo.setEmail(email);
                                mSignUpInfo.setPassword(password);
                                getPinCode();
                            }
                        });
                    } else if (response.code() == 404) { //another error
                        response.body().close();
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    showProgress(false);
                                    vEmail.setError("Email has already been taken");
                                    vEmail.requestFocus();
                                }
                            });
                        }
                    } else {
                        final String body = response.body().string();
                        Log.e(TAG, "onResponse: " + body);
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    showProgress(false);
                                    Utils.showServerErrorToast(getContext(), body);
                                }
                            });
                        }
                    }
                }
            });
        }
    }


    public void getPinCode() {
        new LSDKUser(getActivity()).getConfirmationCodeForEmail(mSignUpInfo.getEmail(), mSignUpInfo.getFirstName(), mSignUpInfo.getLastName(), new Callback() {
                    @Override
                    public void onFailure(Call call, IOException e) {
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    Utils.showBadConnectionToast(getContext());
                                    showProgress(false);
                                }
                            });
                        }
                    }

                    @Override
                    public void onResponse(Call call, Response response) throws IOException {
                        if (response.isSuccessful()) {

                            response.body().close();
                            //Log.d(TAG, "onResponse: " + stringResp);

                            if (getActivity() == null) return;
                            getActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    showProgress(false);
                                    SignUpParentFragment frag = (SignUpParentFragment) getParentFragment();
                                    if (frag != null) {
                                        frag.addFragment(SignUpPinFragment.newInstance(), SignUpPinFragment.TAG);
                                    }
                                }
                            });
                        } else

                        {
                            final String body = response.body().string();
                            Log.e(TAG, "onResponse: " + body);
                            if (getActivity() != null) {
                                getActivity().runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        Utils.showServerErrorToast(getContext(), body);
                                        showProgress(false);
                                    }
                                });
                            }
                        }
                    }
                }

        );
    }


    private void showProgress(boolean show) {
        if (show) {
            vProgress.setVisibility(View.VISIBLE);
            vButton.setVisibility(View.INVISIBLE);
        } else {
            vButton.setVisibility(View.VISIBLE);
            vProgress.setVisibility(View.GONE);
        }
    }

}
