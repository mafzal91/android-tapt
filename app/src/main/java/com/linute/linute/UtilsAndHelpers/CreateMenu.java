package com.linute.linute.UtilsAndHelpers;

import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.TimeInterpolator;
import android.content.Context;
import android.os.Bundle;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The plus button that opens a column of small buttons above it, the ones given in the layout.
 * Moves like FloatingActionsMenu from getbase's android-floating-action-button (Apache 2.0).
 */
public class CreateMenu extends ViewGroup {

    private static final int DURATION = 300;
    private static final float OPEN_ROTATION = 135; // the plus becomes an x

    private final CircleButton mAddButton;
    private final int mSpacing = (int) (4 * getResources().getDisplayMetrics().density);
    private boolean mExpanded;
    private Animator mAnimation;

    public CreateMenu(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mAddButton = new CircleButton(context, null);
        mAddButton.setOnClickListener(v -> setExpanded(!mExpanded));
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        // Last, so it covers the others while they are closed
        addView(mAddButton);
    }

    public boolean isExpanded() {
        return mExpanded;
    }

    public void expand() {
        setExpanded(true);
    }

    public void collapse() {
        setExpanded(false);
    }

    private void setExpanded(boolean expanded) {
        if (mExpanded == expanded) return;
        mExpanded = expanded;
        if (mAnimation != null) mAnimation.cancel();

        List<Animator> animations = new ArrayList<>();
        TimeInterpolator overshoot = new OvershootInterpolator();
        for (int i = 0; i < getChildCount() - 1; i++) {
            View button = getChildAt(i);
            button.setFocusable(expanded);
            animations.add(animate(ObjectAnimator.ofFloat(button, TRANSLATION_Y, translationOf(button)),
                    expanded ? overshoot : new DecelerateInterpolator(3)));
            animations.add(animate(ObjectAnimator.ofFloat(button, ALPHA, expanded ? 1 : 0),
                    new DecelerateInterpolator(expanded ? 1 : 3)));
        }
        animations.add(animate(ObjectAnimator.ofFloat(mAddButton, "iconRotation", rotation()), overshoot));

        AnimatorSet all = new AnimatorSet();
        all.playTogether(animations);
        all.start();
        mAnimation = all;
    }

    private static Animator animate(ObjectAnimator animator, TimeInterpolator interpolator) {
        animator.setInterpolator(interpolator);
        return animator.setDuration(DURATION);
    }

    private float rotation() {
        return mExpanded ? OPEN_ROTATION : 0;
    }

    /** Closed, every button waits behind the plus. */
    private float translationOf(View button) {
        return mExpanded ? 0 : mAddButton.getTop() - button.getTop();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        measureChildren(widthMeasureSpec, heightMeasureSpec);
        int height = mSpacing * (getChildCount() - 1);
        for (int i = 0; i < getChildCount(); i++) height += getChildAt(i).getMeasuredHeight();
        // Room to shoot past the end while opening
        setMeasuredDimension(mAddButton.getMeasuredWidth(), height * 12 / 10);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int bottom = b - t;
        for (int i = getChildCount() - 1; i >= 0; i--) {
            View button = getChildAt(i);
            int left = (r - l) / 2 - button.getMeasuredWidth() / 2;
            button.layout(left, bottom - button.getMeasuredHeight(), left + button.getMeasuredWidth(), bottom);
            bottom = button.getTop() - mSpacing;

            if (button != mAddButton) {
                button.setTranslationY(translationOf(button));
                button.setAlpha(mExpanded ? 1 : 0);
                button.setFocusable(mExpanded); // a keyboard can't reach a hidden button
            }
        }
    }

    @Override
    protected Parcelable onSaveInstanceState() {
        Bundle state = new Bundle();
        state.putParcelable("view", super.onSaveInstanceState());
        state.putBoolean("expanded", mExpanded);
        return state;
    }

    @Override
    protected void onRestoreInstanceState(Parcelable state) {
        super.onRestoreInstanceState(((Bundle) state).getParcelable("view"));
        mExpanded = ((Bundle) state).getBoolean("expanded");
        mAddButton.setIconRotation(rotation());
        requestLayout();
    }
}
