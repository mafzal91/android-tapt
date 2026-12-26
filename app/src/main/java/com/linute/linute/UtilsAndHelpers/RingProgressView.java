package com.linute.linute.UtilsAndHelpers;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.linute.linute.R;

/** A ring that fills up from 0 to 100, with the percentage or a short text in the middle. */
public class RingProgressView extends View {

    private static final int EMPTY_COLOR = 0xFF969696;

    private final Paint mRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int mColor;
    private int mProgress;
    private String mText;

    public RingProgressView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mRingPaint.setStyle(Paint.Style.STROKE);
        mRingPaint.setStrokeWidth(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 4, getResources().getDisplayMetrics()));
        mTextPaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 6, getResources().getDisplayMetrics()));
        setColor(ContextCompat.getColor(context, R.color.blue_color));
    }

    public void setColor(int color) {
        mColor = color;
        mTextPaint.setColor(color);
        invalidate();
    }

    public void setProgress(int progress) {
        mProgress = progress;
        invalidate();
    }

    /** Shown instead of the percentage. Null brings the percentage back. */
    public void setText(@Nullable String text) {
        mText = text;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float edge = mRingPaint.getStrokeWidth();
        float filled = mProgress / 100f * 360f;
        mRingPaint.setColor(mColor);
        canvas.drawArc(edge, edge, getWidth() - edge, getHeight() - edge, 0, filled, false, mRingPaint);
        mRingPaint.setColor(EMPTY_COLOR);
        canvas.drawArc(edge, edge, getWidth() - edge, getHeight() - edge, filled, 360 - filled, false, mRingPaint);

        String text = mText != null ? mText : mProgress + "%";
        canvas.drawText(text, (getWidth() - mTextPaint.measureText(text)) / 2f,
                (getHeight() - mTextPaint.descent() - mTextPaint.ascent()) / 2f, mTextPaint);
    }
}
