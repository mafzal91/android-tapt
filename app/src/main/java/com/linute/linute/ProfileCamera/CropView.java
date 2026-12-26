package com.linute.linute.ProfileCamera;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.MotionEvent;

import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageView;

/**
 * Cuts a square out of an image. The square stays in the middle, as wide as the view allows, and
 * the image is dragged and pinched under it. Works like the CropView of Lyft's scissors
 * (Apache 2.0).
 */
public class CropView extends AppCompatImageView {

    private static final float MAX_SCALE = 10;

    private final Paint mImagePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint mShadePaint = new Paint();
    private final Matrix mMatrix = new Matrix();

    private Bitmap mBitmap;
    private int mSide;
    private float mMinScale;
    private float mScale;
    // Where the middle of the image is
    private float mX;
    private float mY;

    // The first two fingers at the last touch event
    private int mFingers;
    private final float[] mFingerX = new float[2];
    private final float[] mFingerY = new float[2];

    public CropView(Context context) {
        this(context, null);
    }

    public CropView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mShadePaint.setColor(0xC8000000);
    }

    /** The width and height of the square. */
    public int getSide() {
        return mSide;
    }

    @Nullable
    public Bitmap getImageBitmap() {
        return mBitmap;
    }

    @Override
    public void setImageDrawable(@Nullable Drawable drawable) {
        setImageBitmap(drawable instanceof BitmapDrawable ? ((BitmapDrawable) drawable).getBitmap() : null);
    }

    @Override
    public void setImageBitmap(@Nullable Bitmap bitmap) {
        mBitmap = bitmap;
        mScale = 0;
        center();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        mSide = Math.min(w, h);
        center();
    }

    private void center() {
        invalidate();
        if (mBitmap == null || mSide == 0) return;
        mMinScale = Math.max((float) mSide / mBitmap.getWidth(), (float) mSide / mBitmap.getHeight());
        mScale = Math.max(mScale, mMinScale);
        mX = getWidth() / 2;
        mY = getHeight() / 2;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (mBitmap == null) return true;

        int fingers = Math.min(event.getPointerCount(), 2);
        // Not when a finger just came, or the image would jump
        if (event.getActionMasked() == MotionEvent.ACTION_MOVE && fingers == mFingers) {
            if (fingers == 1) {
                mX += event.getX() - mFingerX[0];
                mY += event.getY() - mFingerY[0];
            } else {
                double before = Math.hypot(mFingerX[1] - mFingerX[0], mFingerY[1] - mFingerY[0]);
                double now = Math.hypot(event.getX(1) - event.getX(0), event.getY(1) - event.getY(0));
                if (before != 0) {
                    mScale = Math.max(mMinScale, Math.min(MAX_SCALE, (float) (mScale * now / before)));
                }
            }
        }

        mFingers = fingers;
        for (int i = 0; i < fingers; i++) {
            mFingerX[i] = event.getX(i);
            mFingerY[i] = event.getY(i);
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_POINTER_UP:
                // The finger that stays goes on dragging from where it is
                if (event.getPointerCount() == 2) {
                    int staying = 1 - event.getActionIndex();
                    mFingerX[0] = event.getX(staying);
                    mFingerY[0] = event.getY(staying);
                    mFingers = 1;
                }
                coverSquare();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                coverSquare();
                break;
        }
        invalidate();
        return true;
    }

    /** Moves the image back if a part of the square is left empty. */
    private void coverSquare() {
        float roomX = ((int) (mBitmap.getWidth() * mScale) - mSide) / 2;
        float roomY = ((int) (mBitmap.getHeight() * mScale) - mSide) / 2;
        float middleX = getWidth() / 2;
        float middleY = getHeight() / 2;
        mX = Math.max(middleX - roomX, Math.min(middleX + roomX, mX));
        mY = Math.max(middleY - roomY, Math.min(middleY + roomY, mY));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mBitmap == null) return;
        drawImage(canvas);

        int left = (getWidth() - mSide) / 2;
        int top = (getHeight() - mSide) / 2;
        canvas.drawRect(0, 0, getWidth(), top, mShadePaint);
        canvas.drawRect(0, getHeight() - top, getWidth(), getHeight(), mShadePaint);
        canvas.drawRect(0, top, left, getHeight() - top, mShadePaint);
        canvas.drawRect(getWidth() - left, top, getWidth(), getHeight() - top, mShadePaint);
    }

    private void drawImage(Canvas canvas) {
        mMatrix.setTranslate(-mBitmap.getWidth() / 2f, -mBitmap.getHeight() / 2f);
        mMatrix.postScale(mScale, mScale);
        mMatrix.postTranslate(mX, mY);
        canvas.drawBitmap(mBitmap, mMatrix, mImagePaint);
    }

    /** What is in the square, or null while there is no image. */
    @Nullable
    public Bitmap crop() {
        if (mBitmap == null || mSide == 0) return null;
        Bitmap cropped = Bitmap.createBitmap(mSide, mSide, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(cropped);
        canvas.translate(-((getWidth() - mSide) / 2), -((getHeight() - mSide) / 2));
        drawImage(canvas);
        return cropped;
    }
}
