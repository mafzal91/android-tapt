package com.linute.linute.MainContent.FeedDetailFragment;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.net.Uri;
import android.os.Looper;
import android.view.View;

import androidx.fragment.app.FragmentActivity;
import androidx.test.core.app.ApplicationProvider;

import com.linute.linute.MainContent.DiscoverFragment.Post;
import com.linute.linute.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** The full screen viewer that opens after a long press on a picture. */
@RunWith(RobolectricTestRunner.class)
@Config(application = android.app.Application.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ViewFullScreenTest {

    private static final int ARTICLE = 4; // the type the server gives an article's post

    @Test
    public void showsAPicture() throws Exception {
        assertShowsThePicture(Post.POST_TYPE_IMAGE);
    }

    @Test
    public void showsTheCoverOfAnArticle() throws Exception {
        assertShowsThePicture(ARTICLE);
    }

    private void assertShowsThePicture(int type) throws Exception {
        ActivityController<FragmentActivity> controller = Robolectric.buildActivity(FragmentActivity.class);
        controller.get().setTheme(R.style.AppTheme);
        controller.setup();
        ViewFullScreenFragment fragment = ViewFullScreenFragment.newInstance(redPicture(), type, 0);
        controller.get().getSupportFragmentManager().beginTransaction()
                .add(android.R.id.content, fragment).commitNow();

        View viewer = fragment.getView();
        int middle = 0;
        for (int i = 0; i < 300 && middle != Color.RED; i++) {
            shadowOf(Looper.getMainLooper()).idle();
            Bitmap drawn = Bitmap.createBitmap(viewer.getWidth(), viewer.getHeight(), Bitmap.Config.ARGB_8888);
            viewer.draw(new Canvas(drawn));
            middle = drawn.getPixel(viewer.getWidth() / 2, viewer.getHeight() / 2);
            Thread.sleep(10);
        }
        assertEquals(Integer.toHexString(Color.RED), Integer.toHexString(middle));
        assertEquals(View.GONE, viewer.findViewById(R.id.loading).getVisibility());
    }

    private Uri redPicture() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        Bitmap bitmap = Bitmap.createBitmap(200, 300, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.RED);
        File file = new File(context.getCacheDir(), "red.png");
        try (FileOutputStream out = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        return Uri.fromFile(file);
    }
}
