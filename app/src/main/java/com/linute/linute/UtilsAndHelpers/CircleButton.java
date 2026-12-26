package com.linute.linute.UtilsAndHelpers;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;

import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.core.content.ContextCompat;

import com.linute.linute.R;

/**
 * The round button that floats over a list, a plus unless it is given an icon. It looks like the
 * one from getbase's android-floating-action-button (Apache 2.0), which the shadow images are from.
 */
public class CircleButton extends AppCompatImageButton {

    private final float mDensity = getResources().getDisplayMetrics().density;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mOval = new RectF();
    private final Drawable mShadow;
    private final Drawable mIcon;
    private final int mColor;
    private final int mPressedColor;
    private final float mCircleSize;
    private final int mSize; // with the shadow
    private float mIconRotation;

    public CircleButton(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setBackground(null);

        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.CircleButton);
        boolean mini = a.getBoolean(R.styleable.CircleButton_circle_mini, false);
        mColor = a.getColor(R.styleable.CircleButton_circle_color,
                ContextCompat.getColor(context, R.color.secondaryColor));
        mPressedColor = a.getColor(R.styleable.CircleButton_circle_pressedColor,
                ContextCompat.getColor(context, android.R.color.holo_blue_light));
        mIcon = AppCompatResources.getDrawable(context,
                a.getResourceId(R.styleable.CircleButton_circle_icon, R.drawable.ic_plus));
        a.recycle();

        mShadow = AppCompatResources.getDrawable(context, mini ? R.drawable.fab_bg_mini : R.drawable.fab_bg_normal);
        mCircleSize = (mini ? 40 : 56) * mDensity;
        mSize = (int) (mCircleSize + 2 * 9 * mDensity);
    }

    public float getIconRotation() {
        return mIconRotation;
    }

    public void setIconRotation(float degrees) {
        mIconRotation = degrees;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(mSize, mSize);
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        mShadow.setBounds(0, 0, mSize, mSize);
        mShadow.draw(canvas);

        // The shadow falls 3dp down, so the circle sits that much above the middle
        Rect circle = new Rect((int) (9 * mDensity), (int) (6 * mDensity),
                mSize - (int) (9 * mDensity), mSize - (int) (12 * mDensity));
        int color = isPressed() ? mPressedColor : mColor;
        mPaint.setStyle(Paint.Style.FILL);
        mPaint.setColor(color);
        mOval.set(circle);
        canvas.drawOval(mOval, mPaint);

        // A thin edge, a little lighter at the top and darker at the bottom
        int halfStroke = (int) (mDensity / 2);
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(mDensity);
        mOval.inset(halfStroke, halfStroke);
        int lighter = brightness(color, 1.1f);
        int darker = brightness(color, 0.9f);
        mPaint.setShader(new LinearGradient(0, mOval.top, 0, mOval.bottom,
                new int[]{lighter, halfTransparent(lighter), color, halfTransparent(darker), darker},
                new float[]{0f, 0.2f, 0.5f, 0.8f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawOval(mOval, mPaint);
        mPaint.setShader(null);

        // and a faint line around it
        mPaint.setColor(0x05000000);
        mOval.set((int) (circle.left - mDensity / 2), (int) (circle.top - mDensity / 2),
                mSize - (int) (9 * mDensity - mDensity / 2), mSize - (int) (12 * mDensity - mDensity / 2));
        canvas.drawOval(mOval, mPaint);

        int iconOffset = (int) (mCircleSize - 24 * mDensity) / 2;
        circle.inset(iconOffset, iconOffset);
        mIcon.setBounds(circle);
        canvas.save();
        canvas.rotate(mIconRotation, circle.centerX(), circle.centerY());
        mIcon.draw(canvas);
        canvas.restore();
    }

    private static int brightness(int color, float factor) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[2] = Math.min(hsv[2] * factor, 1f);
        return Color.HSVToColor(hsv);
    }

    private static int halfTransparent(int color) {
        return color & 0xFFFFFF | 0x7F000000;
    }
}
