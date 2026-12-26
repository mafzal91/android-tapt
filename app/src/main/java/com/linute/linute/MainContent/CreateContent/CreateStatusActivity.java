package com.linute.linute.MainContent.CreateContent;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import androidx.core.graphics.ColorUtils;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
import androidx.appcompat.widget.Toolbar;
import android.text.Editable;
import android.text.Layout;
import android.text.Selection;
import android.text.TextWatcher;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.linute.linute.UtilsAndHelpers.ObjectIds;
import com.linute.linute.MainContent.Uploading.PendingUploadPost;
import com.linute.linute.ModesDisabled;
import com.linute.linute.R;
import com.linute.linute.SquareCamera.ImageUtility;
import com.linute.linute.UtilsAndHelpers.BaseSocketActivity;
import com.linute.linute.UtilsAndHelpers.CustomBackPressedEditText;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;
import com.linute.linute.UtilsAndHelpers.Utils;


public class CreateStatusActivity extends BaseSocketActivity implements View.OnClickListener {
    public static final String TAG = CreateStatusActivity.class.getSimpleName();

    private CustomBackPressedEditText mPostEditText;
    private TextView mTextView;
    private TextView mEmptyTextView;
    private View mTextFrame;

    private View mPostButton;
    private View mProgressbar;

    private boolean mPostInProgress = false;

    private SwitchCompat vAnonPost;
    private SwitchCompat vAnonComments;

    private SharedPreferences mSharedPreferences;

    private int[] mPostBackgroundColors = new int[6];
    private int[] mPostTextColors = new int[6];
    private FrameLayout[] mPostColorSelectorViews = new FrameLayout[6];

    private int mCurrentlySelected = 0;
    private String mTrendId = null;

    public static final String EXTRA_TREND_ID = "trend_id";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_status);
        mSharedPreferences = getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, MODE_PRIVATE);

        Intent intent = getIntent();
        if (intent != null) {
            mTrendId = intent.getStringExtra(EXTRA_TREND_ID);
        }


        final Toolbar toolbar = (Toolbar) findViewById(R.id.postContentToolbar);
        mPostButton = toolbar.findViewById(R.id.create_page_post_button);
        mProgressbar = toolbar.findViewById(R.id.create_page_progress_bar);
        toolbar.setNavigationIcon(R.drawable.ic_action_navigation_close);
        toolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mProgressbar.getVisibility() == View.VISIBLE) return;
                hideKeyboard();
                if (mPostEditText.getText().toString().isEmpty()) {
                    setResult(RESULT_CANCELED);
                    finish();
                } else {
                    showTextView();
                    showConfirmDialog();
                }
            }
        });

        toolbar.setTitle("Status");

        mPostEditText = (CustomBackPressedEditText) findViewById(R.id.post_create_text);

        mTextView = (TextView) findViewById(R.id.textView);
        mPostButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mPostEditText.hasFocus()) {
                    hideKeyboard();
                    mPostEditText.clearFocus();
                    if (!mPostEditText.getText().toString().isEmpty()) {
                        showTextView();
                        // Runs once the text view is laid out, which the picture is taken of
                        mTextFrame.post(CreateStatusActivity.this::postContent);
                    }
                } else {
                    postContent();
                }
            }
        });
        mEmptyTextView = (TextView) findViewById(R.id.text_empty);


        mPostEditText.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View view, int i, int i1, int i2, int i3, int i4, int i5, int i6, int i7) {
                if (view.getHeight() > 0) {
                    // The view the picture is drawn from has the same padding above and below
                    int maxLines = RejectOverflowWatcher.linesThatFit(mPostEditText.getHeight(),
                            mPostEditText.getPaddingTop() + mPostEditText.getPaddingBottom(),
                            mPostEditText.getLineHeight());
                    mPostEditText.setLines(maxLines);
                    mTextView.setLines(maxLines);
                    view.removeOnLayoutChangeListener(this);
                }
            }
        });

        mTextView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mTextView.setVisibility(View.GONE);
                mPostEditText.setVisibility(View.VISIBLE);
                mPostEditText.requestFocus();
                showKeyboard();
            }
        });

        Typeface font = Typeface.createFromAsset(getAssets(), "Veneer.otf");
        mPostEditText.setTypeface(font);
        mTextView.setTypeface(font);
        mEmptyTextView.setTypeface(font);


        mPostEditText.setBackAction(new CustomBackPressedEditText.BackButtonAction() {
            @Override
            public void backPressed() {
                if (!mPostEditText.getText().toString().isEmpty()) {
                    showTextView();
                }else {
                    mPostEditText.clearFocus();
                }
            }
        });

        mPostEditText.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    hideKeyboard();
                    if (!mPostEditText.getText().toString().isEmpty())
                        showTextView();
                }
                return false;
            }
        });

        makeRoomForKeyboard();

        mPostEditText.addTextChangedListener(new RejectOverflowWatcher(new RejectOverflowWatcher.Field() {
            @Override
            public int getSelectionStart() {
                return mPostEditText.getSelectionStart();
            }

            @Override
            public int getSelectionEnd() {
                return mPostEditText.getSelectionEnd();
            }

            @Override
            public void setSelection(int start, int end) {
                mPostEditText.setSelection(start, end);
            }

            @Override
            public void replace(int start, int end, CharSequence text) {
                mPostEditText.getText().replace(start, end, text);
            }

            @Override
            public boolean hasTooManyLines() {
                return mPostEditText.getLineCount() > mPostEditText.getMaxLines();
            }

            @Override
            public boolean isLastLineTooWide() {
                Layout layout = mPostEditText.getLayout();
                return layout != null && layout.getLineWidth(layout.getLineCount() - 1) > layout.getWidth();
            }

            @Override
            public void onRejected() {
                // The keyboard still holds what was taken back, so have it read the field again
                InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                imm.restartInput(mPostEditText);
            }
        }));

        mPostEditText.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                // show hint text
                mEmptyTextView.setVisibility(s.length() == 0 ? View.VISIBLE : View.GONE);
            }
        });


        View leftSwitch = findViewById(R.id.anon_post);
        TextView postingAsHeader = (TextView) leftSwitch.findViewById(R.id.text_heading_top);
        TextView postingAsLeftText = (TextView) leftSwitch.findViewById(R.id.text_heading_left);
        TextView postingAsRightText = (TextView) leftSwitch.findViewById(R.id.text_heading_right);
        vAnonPost = (SwitchCompat) leftSwitch.findViewById(R.id.switch_main);
        postingAsHeader.setText("Posting as");

        View rightSwitch = findViewById(R.id.anon_comments);
        TextView anonCommentsHeader = (TextView) rightSwitch.findViewById(R.id.text_heading_top);
        TextView anonCommentsLeftText = (TextView) rightSwitch.findViewById(R.id.text_heading_left);
        TextView anonCommentsRightText = (TextView) rightSwitch.findViewById(R.id.text_heading_right);
        vAnonComments = (SwitchCompat) rightSwitch.findViewById(R.id.switch_main);
        anonCommentsHeader.setText("Anon comments");


//        profileImageView = (ImageView) findViewById(R.id.image_anon);
        vAnonComments = (SwitchCompat) findViewById(R.id.anon_comments).findViewById(R.id.switch_main);
        vAnonPost = (SwitchCompat) findViewById(R.id.anon_post).findViewById(R.id.switch_main);

        if (!vAnonPost.getShowText()) {
            vAnonPost.setShowText(false);
            postingAsLeftText.setText("Self");
            postingAsRightText.setText("Anon");

            vAnonComments.setShowText(false);
            anonCommentsLeftText.setText("Yes");
            anonCommentsRightText.setText("No");

        } else {
            vAnonPost.setTextOff("Self");
            vAnonPost.setTextOn("Anon");

            vAnonComments.setTextOff("No");
            vAnonComments.setTextOn("Yes");
        }


        final ImageView profileImageView = (ImageView) findViewById(R.id.image_profile);
        final String profileImageUrl = Utils.getImageUrlOfUser(profileImageView.getContext().getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).getString("profileImage", ""));

        ModesDisabled disabled = ModesDisabled.getInstance();
        if (disabled.anonPosts() || disabled.realPosts()){
            vAnonPost.setClickable(false);
            vAnonPost.setChecked(disabled.realPosts());
            Glide.with(this).load(disabled.realPosts() ? R.drawable.anon_switch_on : profileImageUrl).into(profileImageView);
        }else {
            Glide.with(this).load(profileImageUrl).into(profileImageView);
            vAnonPost.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton compoundButton, boolean b) {
                    if (b) {
                        Glide.with(CreateStatusActivity.this)
                                .load(R.drawable.anon_switch_on)
                                .into(profileImageView);
                    } else {
                        Glide.with(CreateStatusActivity.this)
                                .load(profileImageUrl)
                                .into(profileImageView);
                    }
                }
            });
        }

        mTextFrame = findViewById(R.id.post_create_frame);

        mPostColorSelectorViews[0] = (FrameLayout) findViewById(R.id.post_create_0);
        mPostColorSelectorViews[1] = (FrameLayout) findViewById(R.id.post_create_1);
        mPostColorSelectorViews[2] = (FrameLayout) findViewById(R.id.post_create_2);
        mPostColorSelectorViews[3] = (FrameLayout) findViewById(R.id.post_create_3);
        mPostColorSelectorViews[4] = (FrameLayout) findViewById(R.id.post_create_4);
        mPostColorSelectorViews[5] = (FrameLayout) findViewById(R.id.post_create_5);

        //wont let me generate signed apk if using same id
        SharedPreferences sharedPrefs = getSharedPreferences(getPackageName(), Context.MODE_PRIVATE);
        setItem(R.id.selector_text0, 0, sharedPrefs, font);
        setItem(R.id.selector_text1, 1, sharedPrefs, font);
        setItem(R.id.selector_text2, 2, sharedPrefs, font);
        setItem(R.id.selector_text3, 3, sharedPrefs, font);
        setItem(R.id.selector_text4, 4, sharedPrefs, font);
        setItem(R.id.selector_text5, 5, sharedPrefs, font);


        //set to first color
//        onClick(mPostColorSelectorViews[0]);

        selectStyle((int) (Math.random() * mPostColorSelectorViews.length));

    }

    /**
     * Before Android 11 a fullscreen window doesn't resize for the keyboard; Android slides it up
     * instead, taking the toolbar and its POST button with it. Ending the layout above the keyboard
     * prevents that. Newer versions resize the layout themselves, which leaves nothing to add.
     */
    private void makeRoomForKeyboard() {
        final View root = findViewById(R.id.create_status_root);
        final Rect visible = new Rect();
        root.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override
            public void onGlobalLayout() {
                root.getWindowVisibleDisplayFrame(visible);
                // The layout's own height, so a keyboard Android already made room for isn't counted
                int hidden = root.getHeight() - visible.height();
                // Less than a quarter of the screen is system bars or a cutout, not a keyboard
                int padding = hidden > root.getHeight() / 4 ? hidden : 0;
                if (padding == root.getPaddingBottom()) return;

                root.setPadding(0, 0, 0, padding);
                // Scroll to the line being typed, once there is less room
                root.post(new Runnable() {
                    @Override
                    public void run() {
                        mPostEditText.bringPointIntoView(mPostEditText.getSelectionStart());
                    }
                });
            }
        });
    }

    private void setItem(int res, int index, SharedPreferences preferences, Typeface typeface) {
        mPostTextColors[index] = preferences.getInt("status_color_" + index + "_text", 0xFF000000);
        mPostBackgroundColors[index] = preferences.getInt("status_color_" + index + "_bg", 0xFF000000);
        mPostColorSelectorViews[index].getChildAt(0).getBackground().setColorFilter(mPostBackgroundColors[index], PorterDuff.Mode.SRC_ATOP);
        mPostColorSelectorViews[index].setOnClickListener(this);
    }


    private void showConfirmDialog() {
        new AlertDialog.Builder(this)
                .setTitle("You sure?")
                .setMessage("Would you like to throw away what you have currently?")
                .setPositiveButton("yes", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        setResult(RESULT_CANCELED);
                        finish();
                    }
                })
                .setNegativeButton("no", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                    }
                }).show();
    }


    private void postContent() {
        if (mPostInProgress ||
                mPostEditText.getText().toString().trim().isEmpty())
            return;

        mPostInProgress = true;

        mProgressbar.setVisibility(View.VISIBLE);
        mPostButton.setVisibility(View.INVISIBLE);


        Uri image = ImageUtility.savePictureForUpload(
                this, getBitmapFromView(mTextFrame), Bitmap.CompressFormat.PNG);


        if (image != null) {
            PendingUploadPost post =
                    new PendingUploadPost(
                            ObjectIds.next(),
                            mSharedPreferences.getString("collegeId", ""),
                            (vAnonPost.isChecked() ? 1 : 0),
                            vAnonComments.isChecked() ? 1 : 0,
                            mPostEditText.getText().toString(),
                            0,
                            image.toString(),
                            null,
                            null,
                            null,
                            mSharedPreferences.getString("userID", ""),
                            mSharedPreferences.getString("userToken", ""),
                            mTrendId
                    );


            Intent result = new Intent();
            result.putExtra(PendingUploadPost.PENDING_POST_KEY, post);
            Toast.makeText(this, "Uploading status in background...", Toast.LENGTH_SHORT).show();

            setResult(Activity.RESULT_OK, result);

            finish();
            mPostInProgress = false;
        } else {
            Toast.makeText(this, "An error occurred while saving your status", Toast.LENGTH_SHORT).show();
            mProgressbar.setVisibility(View.GONE);
            mPostButton.setVisibility(View.VISIBLE);
            mPostInProgress = false;
        }
    }

    @Override
    public void onClick(View v) {
        int viewId = v.getId();

        int selected = 0;
        switch (viewId) {
            case R.id.post_create_0:
                selected = 0;
                break;
            case R.id.post_create_1:
                selected = 1;
                break;
            case R.id.post_create_2:
                selected = 2;
                break;
            case R.id.post_create_3:
                selected = 3;
                break;
            case R.id.post_create_4:
                selected = 4;
                break;
            case R.id.post_create_5:
                selected = 5;
                break;
            default:
                selected = mCurrentlySelected;
                break;
        }
        selectStyle(selected);
    }

    public void selectStyle(int selected) {
        //change text view and edit text colors
        mPostEditText.setTextColor(mPostTextColors[selected]);
        mTextView.setTextColor(mPostTextColors[selected]);
        mEmptyTextView.setTextColor(mPostTextColors[selected]);
        mEmptyTextView.setHintTextColor(ColorUtils.setAlphaComponent(mPostTextColors[selected], 80)); //hint will be 80% of text color
        mTextFrame.setBackgroundColor(mPostBackgroundColors[selected]);

        //set selected background
        mPostColorSelectorViews[mCurrentlySelected].setBackground(null);
        mPostColorSelectorViews[selected].setBackgroundResource(R.drawable.post_background);
        mCurrentlySelected = selected;
    }

    @Override
    protected void onPause() {
        super.onPause();
        mPostEditText.clearFocus();
        if (!mPostEditText.getText().toString().isEmpty())
            showTextView();
        hideKeyboard();
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(mPostEditText.getWindowToken(), 0);
        mPostEditText.clearFocus(); //release focus from EditText and hide keyboard
    }

    private void showKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        imm.showSoftInput(mPostEditText, InputMethodManager.SHOW_IMPLICIT);
    }

    private void showTextView() {
        // Trailing spaces would push the last line off centre in the picture, which is taken of this
        mTextView.setText(mPostEditText.getText().toString().replaceAll(" +$", ""));
        mTextView.setVisibility(View.VISIBLE);
        mPostEditText.setVisibility(View.GONE);
    }


    //cuts a bitmap from our RelativeLayout
    public static Bitmap getBitmapFromView(View view) {
        Bitmap returnedBitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);

        Canvas canvas = new Canvas(returnedBitmap);
        Drawable bgDrawable = view.getBackground();
        if (bgDrawable != null)
            bgDrawable.draw(canvas);
        else
            canvas.drawColor(Color.WHITE);
        view.draw(canvas);

        Bitmap scaledBitmap = Bitmap.createScaledBitmap(returnedBitmap, 720, 720, false);
        returnedBitmap.recycle();
        return scaledBitmap;
    }

}
