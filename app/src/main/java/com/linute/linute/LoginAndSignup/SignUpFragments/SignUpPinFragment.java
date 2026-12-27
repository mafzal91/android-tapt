package com.linute.linute.LoginAndSignup.SignUpFragments;

import android.content.Context;
import android.os.Bundle;
import android.os.CountDownTimer;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.fragment.app.Fragment;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.linute.linute.API.CodeProof;
import com.linute.linute.API.LSDKUser;
import com.linute.linute.LoginAndSignup.College;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.Utils;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

/**
 * Created by QiFeng on 7/29/16.
 */
public class SignUpPinFragment extends Fragment {

    public static final String TAG = SignUpPinFragment.class.getSimpleName();

    private Button vResend;
    private EditText vPinCode;
    private View vProgress;

    private boolean mCanResend = true;
    private int mTime = 30;

    private ButtonCountDownTimer mButtonCountDownTimer;

    private Button vConfirm;

    private SignUpInfo mSignUpInfo;


    public static SignUpPinFragment newInstance() {
        return new SignUpPinFragment();
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_sign_up_pin_code, container, false);

        mSignUpInfo = ((SignUpParentFragment) getParentFragment()).getSignUpInfo();
        // Coming here from the email step or back from a later step. The next correct code
        // decides the college again, and brings a new proof.
        mSignUpInfo.clearPinAnswer();
        vResend = (Button) root.findViewById(R.id.resend);

        vConfirm = (Button) root.findViewById(R.id.confirm);
        vPinCode = (EditText) root.findViewById(R.id.pincode);
        vProgress = root.findViewById(R.id.progress);

        if (mButtonCountDownTimer != null) mButtonCountDownTimer.cancel();

        if (vPinCode.getText().length() < 4) {
            mButtonCountDownTimer = new ButtonCountDownTimer(30000, 1000);
            mButtonCountDownTimer.start();
        } else {
            vConfirm.setVisibility(View.VISIBLE);
            vResend.setVisibility(View.INVISIBLE);
        }

        vResend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mCanResend) {
                    resendPin();
                }
            }
        });

        vConfirm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                checkPin();
            }
        });


        vPinCode.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (s.length() == 4) {
                    vResend.setVisibility(View.INVISIBLE);
                    vConfirm.setVisibility(View.VISIBLE);
                } else {
                    vResend.setVisibility(View.VISIBLE);
                    vConfirm.setVisibility(View.INVISIBLE);
                }
            }
        });

        vPinCode.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE && vPinCode.getText().length() == 4) {
                        checkPin();
                }
                return false;
            }
        });

        return root;
    }

    private void showProgress(boolean show) {
        if (show) {
            vConfirm.setVisibility(View.INVISIBLE);
            vProgress.setVisibility(View.VISIBLE);
        } else {
            vConfirm.setVisibility(View.VISIBLE);
            vProgress.setVisibility(View.INVISIBLE);
        }
    }

    private void checkPin() {
        if (getActivity() == null) return;
        vPinCode.setError(null);
        showProgress(true);

        new LSDKUser(getContext()).checkSignUpPincode(mSignUpInfo.getEmail(), vPinCode.getText().toString(), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (getActivity() != null)
                                Utils.showBadConnectionToast(getActivity());
                            showProgress(false);
                        }
                    });
                }
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    try {
                        JSONObject body = new JSONObject(response.body().string());
                        boolean valid = body.getBoolean("confirm");

                        if (valid) {
                            final College assigned = assignedCollege(body);
                            final String proof = CodeProof.from(body);
                            if (getActivity() != null) {
                                getActivity().runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        // Left this screen while the check was running.
                                        if (!isAdded()) return;
                                        showProgress(false);
                                        mSignUpInfo.setAssignedCollege(assigned);
                                        mSignUpInfo.setProof(proof);
                                        SignUpParentFragment frag = (SignUpParentFragment) getParentFragment();
                                        if (frag != null) {
                                            if (assigned != null) {
                                                frag.addFragment(new SignUpProfilePicture(), SignUpProfilePicture.TAG);
                                            } else {
                                                frag.addFragment(new SignUpCollegeFragment(), SignUpCollegeFragment.TAG);
                                            }
                                        }
                                    }
                                });
                            }
                        } else {
                            if (getActivity() != null)
                                getActivity().runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
                                        showProgress(false);
                                        vPinCode.setError("Invalid pin");
                                        vPinCode.requestFocus();
                                    }
                                });
                        }
                    } catch (JSONException e) {
                        // Not logged: it can quote the answer, which holds the proof.
                        if (getActivity() != null)
                            getActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    showProgress(false);
                                    if (getActivity() != null)
                                        Utils.showServerErrorToast(getContext());
                                }
                            });
                    }
                } else {
                    Log.d(TAG, "onResponse: " + response.code() + response.body().string());
                    if (getActivity() != null)
                        getActivity().runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                showProgress(false);
                                vPinCode.setError("Invalid pin");
                                vPinCode.requestFocus();
                            }
                        });
                }
            }
        });
    }


    // The invite's college from a correct code's response, or null when the invite has none.
    // A server that doesn't send assignedCollege also gets null, so the college step shows.
    @VisibleForTesting
    static College assignedCollege(JSONObject response) {
        JSONObject college = response.optJSONObject("assignedCollege");
        if (college == null || college.isNull("id")) return null;

        String id = college.optString("id");
        if (id.isEmpty()) return null;

        String name = college.isNull("name") ? "" : college.optString("name");
        return new College(name, id, "");
    }


    public void resendPin() {
        if (getContext() == null) return;

        if (getActivity() != null) {
            getActivity().runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (mButtonCountDownTimer != null) mButtonCountDownTimer.cancel();
                    mButtonCountDownTimer = new ButtonCountDownTimer(30000, 1000);
                    mButtonCountDownTimer.start();
                    Toast.makeText(getActivity(), "Pincode Resent", Toast.LENGTH_SHORT).show();
                }
            });
        }

        new LSDKUser(getActivity()).getConfirmationCodeForEmail(mSignUpInfo.getEmail(), mSignUpInfo.getFirstName(), mSignUpInfo.getLastName(), new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Utils.showBadConnectionToast(getContext());
                        }
                    });
                }
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    response.body().close();
                } else {
                    final String body = response.body().string();
                    Log.e(TAG, "onResponse: " + body);
                    if (getActivity() != null) {
                        getActivity().runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Utils.showServerErrorToast(getContext(), body);
                            }
                        });
                    }
                }
            }
        });
    }


    @Override
    public void onStop() {
        super.onStop();
        hideKeyboard();
    }

    private void hideKeyboard() {
        if (getActivity() != null) {
            InputMethodManager imm = (InputMethodManager) getActivity().getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(vPinCode.getWindowToken(), 0);
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mButtonCountDownTimer != null) mButtonCountDownTimer.cancel();
    }


    public class ButtonCountDownTimer extends CountDownTimer {
        public ButtonCountDownTimer(long startTime, long interval) {
            super(startTime, interval);
            mCanResend = false;
            vResend.setText("Resend in " + mTime);
        }

        @Override
        public void onFinish() {
            vResend.setText("Resend pin");
            mCanResend = true;
        }

        @Override
        public void onTick(long millisUntilFinished) {
            mTime = (int) (millisUntilFinished / 1000);
            vResend.setText("Resend in " + mTime);
        }
    }

}
