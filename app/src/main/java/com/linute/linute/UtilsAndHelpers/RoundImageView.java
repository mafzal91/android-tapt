package com.linute.linute.UtilsAndHelpers;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.AttributeSet;

import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageView;

import com.linute.linute.R;

/**
 * Shows an image cropped to a circle, or to a rectangle with round corners when it has a
 * round_cornerRadius. A circle can have a border. The image always fills the shape, like centerCrop.
 */
public class RoundImageView extends AppCompatImageView {

    private static final int CIRCLE = -1;

    private final Paint mImagePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mBounds = new RectF();
    private int mCornerRadius = CIRCLE;

    // No initial values here: the image in the layout is set before this class's fields are
    private Bitmap mBitmap;
    private boolean mPlaced;

    public RoundImageView(Context context) {
        this(context, null);
    }

    public RoundImageView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public RoundImageView(Context context, @Nullable AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        mBorderPaint.setStyle(Paint.Style.STROKE);

        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.RoundImageView, defStyle, 0);
        mCornerRadius = a.getDimensionPixelSize(R.styleable.RoundImageView_round_cornerRadius, CIRCLE);
        setBorder(a.getDimensionPixelSize(R.styleable.RoundImageView_round_borderWidth, 0),
                a.getColor(R.styleable.RoundImageView_round_borderColor, Color.BLACK));
        a.recycle();
    }

    public void setCornerRadius(int cornerRadius) {
        mCornerRadius = cornerRadius;
        place();
    }

    public void setBorder(int width, int color) {
        mBorderPaint.setStrokeWidth(width);
        mBorderPaint.setColor(color);
        place();
    }

    @Override
    public void setImageDrawable(@Nullable Drawable drawable) {
        super.setImageDrawable(drawable);
        takeBitmap();
    }

    @Override
    public void setImageResource(int resId) {
        super.setImageResource(resId);
        takeBitmap();
    }

    @Override
    public void setImageURI(@Nullable Uri uri) {
        super.setImageURI(uri);
        takeBitmap();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        place();
    }

    @Override
    public void setPadding(int left, int top, int right, int bottom) {
        super.setPadding(left, top, right, bottom);
        place();
    }

    private void takeBitmap() {
        Drawable drawable = getDrawable();
        if (drawable == null) {
            mBitmap = null;
            mImagePaint.setShader(null); // it holds the last bitmap
        } else if (drawable instanceof BitmapDrawable) {
            mBitmap = ((BitmapDrawable) drawable).getBitmap();
        } else {
            // A plain color has no size
            mBitmap = Bitmap.createBitmap(Math.max(drawable.getIntrinsicWidth(), 2),
                    Math.max(drawable.getIntrinsicHeight(), 2), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(mBitmap);
            drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
            drawable.draw(canvas);
        }
        place();
    }

    /** Works out where the image goes again before the next draw. */
    private void place() {
        mPlaced = false;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mBitmap == null) return;

        float border = mBorderPaint.getStrokeWidth();
        if (!mPlaced) {
            placeImage(border);
            mPlaced = true;
        }

        if (mCornerRadius == CIRCLE) {
            float radius = mBounds.width() / 2f;
            canvas.drawCircle(mBounds.centerX(), mBounds.centerY(), radius, mImagePaint);
            if (border > 0) {
                // The image reaches one pixel under the border, so no gap shows between them
                canvas.drawCircle(mBounds.centerX(), mBounds.centerY(), radius + border / 2f - 1, mBorderPaint);
            }
        } else {
            canvas.drawRoundRect(mBounds, mCornerRadius, mCornerRadius, mImagePaint);
        }
    }

    private void placeImage(float border) {
        mBounds.set(getPaddingLeft(), getPaddingTop(), getWidth() - getPaddingRight(), getHeight() - getPaddingBottom());
        if (mCornerRadius == CIRCLE) {
            float side = Math.min(mBounds.width(), mBounds.height());
            mBounds.inset((mBounds.width() - side) / 2f, (mBounds.height() - side) / 2f);
            if (border > 0) mBounds.inset(border - 1, border - 1);
        }

        float scale = Math.max(mBounds.width() / mBitmap.getWidth(), mBounds.height() / mBitmap.getHeight());
        Matrix matrix = new Matrix();
        matrix.setScale(scale, scale);
        // Whole pixels, or the image blurs
        matrix.postTranslate(
                mBounds.left + (int) ((mBounds.width() - mBitmap.getWidth() * scale) / 2f + 0.5f),
                mBounds.top + (int) ((mBounds.height() - mBitmap.getHeight() * scale) / 2f + 0.5f));
        BitmapShader shader = new BitmapShader(mBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        shader.setLocalMatrix(matrix);
        mImagePaint.setShader(shader);
    }
}
