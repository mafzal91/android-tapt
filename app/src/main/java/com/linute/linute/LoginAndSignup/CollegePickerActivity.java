package com.linute.linute.LoginAndSignup;

import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.appcompat.widget.SearchView;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.linute.linute.API.LSDKCollege;
import com.linute.linute.API.LSDKUser;
import com.linute.linute.MainContent.MainActivity;
import com.linute.linute.MainContent.Settings.SettingActivity;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.DividerItemDecoration;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;
import com.linute.linute.UtilsAndHelpers.LinuteUser;
import com.linute.linute.UtilsAndHelpers.Utils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;

/**
 * Where someone without a college ends up. Only staff can pick one here, because the server takes a college from
 * nobody else. Everyone else can write to support or log out.
 */
public class CollegePickerActivity extends AppCompatActivity implements SearchView.OnQueryTextListener{

    public static final String TAG = CollegePickerActivity.class.getSimpleName();

    private RecyclerView mRecyclerView;
    private TextView mEmptyView;
    private List<College> mColleges = new ArrayList<>();
    private CollegeListAdapter mCollegeListAdapter;
    private SearchView mSearchView;
    private Call mSearchCall;
    private ProgressBar mProgressBar;
    private View mLogOut;

    private static final String INIT_STRING = "Search for your college by entering your college's name into the search bar";
    private static final String ERROR_STRING = "Error communicating to the server";
    private static final String NO_INTERNET = "No internet connection found";
    private static final String NO_COLLEGES = "No colleges found";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!Utils.isStaff(this)) {
            setContentView(R.layout.activity_no_college);
            offerWayOut(R.id.noCollege_text, R.string.no_college_text, findViewById(R.id.noCollege_log_out));
            return;
        }
        setContentView(R.layout.activity_college_picker);

        mRecyclerView = (RecyclerView) findViewById(R.id.collegePicker_recycler_view);
        mEmptyView = (TextView) findViewById(R.id.collegePicker_empty_results);
        mSearchView = (SearchView) findViewById(R.id.collegePicker_search_view);
        mProgressBar = (ProgressBar) findViewById(R.id.collegePicker_progress_bar);

        mLogOut = findViewById(R.id.collegePicker_log_out);

        mEmptyView.setText(INIT_STRING);

        LinearLayoutManager llm = new LinearLayoutManager(this);
        llm.setOrientation(LinearLayoutManager.VERTICAL);
        mRecyclerView.setLayoutManager(llm);

        mCollegeListAdapter = new CollegeListAdapter(this, mColleges);

        mRecyclerView.setAdapter(mCollegeListAdapter);
        mRecyclerView.addItemDecoration(new DividerItemDecoration(this, null));

        setupSearchView();
        if (!hasCollege()) {
            findViewById(R.id.collegePicker_way_out).setVisibility(View.VISIBLE);
            offerWayOut(R.id.collegePicker_help, R.string.college_picker_help, mLogOut);
        }
    }

    /** Someone with a college came here from the settings, and can go back. */
    private boolean hasCollege() {
        SharedPreferences pref = getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, MODE_PRIVATE);
        return pref.getString("collegeName", null) != null && pref.getString("collegeId", null) != null;
    }

    private void offerWayOut(int helpId, int words, View logOut) {
        TextView help = findViewById(helpId);
        help.setText(getString(words, LinuteConstants.SUPPORT_EMAIL));
        logOut.setOnClickListener(view -> SettingActivity.logOut(this));
    }

    private void setupSearchView() {
        mSearchView.setOnQueryTextListener(this);
        mSearchView.setIconifiedByDefault(false);
        mSearchView.setInputType(InputType.TYPE_CLASS_TEXT);
        mSearchView.setIconified(false);
        mSearchView.setQueryHint("Search College");
    }


    @Override
    public boolean onQueryTextSubmit(String query) {
        return false;
    }

    //this will run if user stops typing
    final Handler mSearchHandler = new Handler();

    @Override
    public boolean onQueryTextChange(String newText) {

        mSearchHandler.removeCallbacks(getColleges); //don't search

        if (TextUtils.isEmpty(newText)){
            mColleges.clear();
            if (mSearchCall != null) mSearchCall.cancel();
            if (mEmptyView.getVisibility() == View.GONE){
                mEmptyView.setVisibility(View.VISIBLE);
                mEmptyView.setText(INIT_STRING);
                mCollegeListAdapter.notifyDataSetChanged();
            }
        }else {
            if (mEmptyView.getVisibility() == View.VISIBLE){
                mEmptyView.setVisibility(View.GONE);
            }
            mSearchHandler.postDelayed(getColleges, 350);
        }
        return true;
    }

    @Override
    protected void onPause() {
        super.onPause();
        mSearchHandler.removeCallbacks(getColleges);
    }

    private Runnable getColleges = new Runnable() {
        @Override
        public void run() {
            retrieveColleges();
        }
    };

    private void retrieveColleges(){
        if (mSearchCall != null) mSearchCall.cancel();
        Map<String, Object> params = new HashMap<>();
        params.put("name", mSearchView.getQuery().toString());
        params.put("limit", "40"); //40 is enough ?

        mSearchCall = new LSDKCollege(this).getColleges(params, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                if (call.isCanceled()) return;

                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (mColleges.isEmpty()) {
                            mEmptyView.setText(NO_INTERNET);

                            if (mEmptyView.getVisibility() == View.GONE)
                                mEmptyView.setVisibility(View.VISIBLE);

                        } else {
                            Utils.showBadConnectionToast(CollegePickerActivity.this);
                        }
                    }
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    try {
                        JSONArray colleges = (new JSONObject(response.body().string())).getJSONArray("colleges");

                        if (colleges == null) { //shouldn't be null
                            Log.e(TAG, "SHIT! Colleges JSONArray was null");
                            return;
                        }

                        ArrayList<College> tempColleges = new ArrayList<>();

                        for (int i = 0; i < colleges.length(); i++) { //add new college results
                            try {
                                tempColleges.add(new College(colleges.getJSONObject(i)));
                            }catch (JSONException e){
                                e.printStackTrace();
                            }
                        }

                        mColleges.clear(); //clear colleges
                        mColleges.addAll(tempColleges);


                        if (mColleges.isEmpty()) { //if empty, tell user no result found
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    mEmptyView.setText(NO_COLLEGES);
                                    if (mEmptyView.getVisibility() == View.GONE)
                                        mEmptyView.setVisibility(View.VISIBLE);
                                }
                            });
                        }

                        notifyChange();

                    } catch (JSONException e) {
                        e.printStackTrace();
                        showServerErrorToast();
                    }
                } else {
                    Log.e(TAG, "onResponse: " + response.body().string());
                    showServerErrorToast();
                }
            }
        });
    }

    private void showServerErrorToast(){
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Utils.showServerErrorToast(CollegePickerActivity.this);
            }
        });
    }

    private void notifyChange(){
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                mCollegeListAdapter.notifyDataSetChanged();
            }
        });
    }

    public void showConfirmationDialog(String collegName, final String collegeId){
        new AlertDialog.Builder(CollegePickerActivity.this)
                .setTitle("Confirm College")
                .setMessage("Set your school to "+collegName+"?")
                .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.cancel();
                    }
                })
                .setPositiveButton("Confirm", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        updateCollege(collegeId);
                    }
                })
                .create()
                .show();
    }

    private void updateCollege(String collegeId){
        Map<String, Object> newInfo = new HashMap<>();
        newInfo.put("college", collegeId);

        showProgressBar(true);

        LSDKUser user = new LSDKUser(this);
        user.updateUserInfo(newInfo, null, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Utils.showBadConnectionToast(CollegePickerActivity.this);
                        showProgressBar(false);
                    }
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String responseString = response.body().string();
                    //Log.i(TAG, "onResponse: " + responseString);
                    try {
                        LinuteUser.CollegeNameAndID college = LinuteUser.getCollegeFromJson(new JSONObject(responseString));

                        // Logging out is on the main thread too, so neither comes in the middle of the other
                        runOnUiThread(() -> {
                            // Android can make this screen again during a slow save, and the new one lets them log out
                            if (!user.getToken().equals(getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, MODE_PRIVATE)
                                    .getString("userToken", null))) return;

                            if (saveCollege(college)) //we saved college
                                goToMainActivity();
                            else //problem saving college
                                showServerErrorAndHideProgressBar();
                        });

                    } catch (JSONException e) {
                        e.printStackTrace();
                        showServerErrorAndHideProgressBar();
                    }
                } else {
                    showServerErrorAndHideProgressBar();
                    Log.e(TAG, response.body().string());
                }
            }
        });
    }

    private void showProgressBar(boolean show){
        mProgressBar.setVisibility(show ? View.VISIBLE : View.GONE);
        mRecyclerView.setVisibility(show ? View.INVISIBLE : View.VISIBLE);
        mLogOut.setEnabled(!show); // the answer opens the app
    }

    private boolean saveCollege(LinuteUser.CollegeNameAndID college){
        if (college == null) return false;

        SharedPreferences.Editor sharedPref = getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, MODE_PRIVATE).edit();
        sharedPref.putString("collegeName", college.getCollegeName());
        sharedPref.putString("collegeId", college.getCollegeId());
        sharedPref.apply();
        return true;
    }

    private void showServerErrorAndHideProgressBar(){
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Utils.showServerErrorToast(CollegePickerActivity.this);
                showProgressBar(false);
            }
        });
    }

    private void goToMainActivity(){
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
        this.finish();
    }
}
