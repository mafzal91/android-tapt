package com.linute.linute.UtilsAndHelpers;

import android.content.Context;
import android.util.AttributeSet;

import androidx.core.content.ContextCompat;

import com.linute.linute.R;


/**
 * Created by mikhail on 9/1/16.
 * <p/>
 * This class exists solely to make it easy to switch between rounded and circular
 * ImageViews for profile images. Just change what ProfileImageView extends
 */
public class ProfileImageView extends RoundImageView {

    public ProfileImageView(Context context) {
        super(context);
        setUpBorder();
    }

    public ProfileImageView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setUpBorder();
    }

    public ProfileImageView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        setUpBorder();
    }


    private void setUpBorder() {
        setBorder(getResources().getDimensionPixelSize(R.dimen.profile_border_width),
                ContextCompat.getColor(getContext(), R.color.seperator_color));
    }
}
