package com.linute.linute.UtilsAndHelpers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;
import android.os.Parcelable;
import android.util.SparseArray;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.Duration;

/** The + on the feed, in its real layout. */
@RunWith(AndroidJUnit4.class)
public class CreateMenuTest {

    private CreateMenu mMenu;
    private View mTop;
    private View mPlus;

    @Before
    public void setUp() {
        mMenu = inflate();
        mTop = mMenu.findViewById(R.id.create_text);
        mPlus = mMenu.getChildAt(mMenu.getChildCount() - 1);
    }

    @Test
    public void plusOpensAndClosesIt() {
        assertClosed(mMenu);

        mPlus.performClick();
        finishAnimation();
        assertTrue(mMenu.isExpanded());
        assertTrue(mTop.isFocusable());
        assertEquals(1, mTop.getAlpha(), 0);
        assertEquals(0, mTop.getTranslationY(), 0);
        assertEquals(135, ((CircleButton) mPlus).getIconRotation(), 0);
        assertTrue(mTop.getTop() < mMenu.findViewById(R.id.create_upload).getTop());

        mPlus.performClick();
        finishAnimation();
        assertClosed(mMenu);
        assertEquals(0, ((CircleButton) mPlus).getIconRotation(), 0);
    }

    @Test
    public void closingHalfwayThroughOpeningEndsClosed() {
        mMenu.expand();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100));
        mMenu.collapse();
        finishAnimation();
        assertClosed(mMenu);
    }

    @Test
    public void staysOpenWhenTheScreenIsRecreated() {
        mMenu.expand();
        SparseArray<Parcelable> state = new SparseArray<>();
        mMenu.saveHierarchyState(state);

        CreateMenu recreated = inflate();
        recreated.restoreHierarchyState(state);
        layOut(recreated);

        assertTrue(recreated.isExpanded());
        assertEquals(1, recreated.findViewById(R.id.create_text).getAlpha(), 0);
    }

    private void assertClosed(CreateMenu menu) {
        assertFalse(menu.isExpanded());
        assertFalse(mTop.isFocusable());
        assertEquals(0, mTop.getAlpha(), 0);
        assertEquals(mPlus.getTop(), mTop.getY(), 0);
    }

    private static void finishAnimation() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1));
    }

    private static CreateMenu inflate() {
        Context context = ApplicationProvider.getApplicationContext();
        context.setTheme(R.style.AppTheme);
        View root = LayoutInflater.from(context).inflate(R.layout.layout_create_menu1, new FrameLayout(context));
        CreateMenu menu = root.findViewById(R.id.create_menu);
        layOut(menu);
        return menu;
    }

    private static void layOut(View view) {
        int any = View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.AT_MOST);
        view.measure(any, any);
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
    }
}
