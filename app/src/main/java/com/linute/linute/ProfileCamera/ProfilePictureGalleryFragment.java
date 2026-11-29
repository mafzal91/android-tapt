package com.linute.linute.ProfileCamera;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.appcompat.widget.Toolbar;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.resource.bitmap.DownsampleStrategy;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.BaseFragment;
import com.linute.linute.UtilsAndHelpers.ImageUtils;
import com.lyft.android.scissors.BitmapLoader;
import com.lyft.android.scissors.CropView;

import java.io.File;
import java.util.Date;

import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.disposables.Disposable;
import io.reactivex.rxjava3.functions.Action;

import static android.graphics.Bitmap.CompressFormat.JPEG;
import static io.reactivex.rxjava3.android.schedulers.AndroidSchedulers.mainThread;
import static io.reactivex.rxjava3.schedulers.Schedulers.io;

/**
 * Created by QiFeng on 7/5/16.
 */
public class ProfilePictureGalleryFragment extends BaseFragment{

    public static final String TAG = ProfilePictureGalleryFragment.class.getSimpleName();

    private static final int REQUEST_PICK = 123;

    // Loads the picked image at about the crop viewport's size, like scissors' own loader.
    private static final BitmapLoader GLIDE_LOADER = new BitmapLoader() {
        @Override
        public void load(@Nullable Object model, ImageView view) {
            CropView cropView = (CropView) view;
            Glide.with(cropView)
                    .asBitmap()
                    .load(model)
                    .skipMemoryCache(true)
                    .diskCacheStrategy(DiskCacheStrategy.NONE)
                    .downsample(DownsampleStrategy.CENTER_OUTSIDE)
                    .override(cropView.getViewportWidth(), cropView.getViewportHeight())
                    .dontTransform()
                    .into(cropView);
        }
    };

    private CropView vCropView;
    private Disposable mSubscription;


    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_crop, container, false);
        vCropView = (CropView) root.findViewById(R.id.crop_image);
        Toolbar t = (Toolbar) root.findViewById(R.id.toolbar);

        if (t != null) {
            t.inflateMenu(R.menu.crop_menu);
            t.setNavigationOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (getActivity() == null) return;
                    getActivity().setResult(Activity.RESULT_CANCELED);
                    getActivity().finish();
                }
            });

            t.setOnMenuItemClickListener(new Toolbar.OnMenuItemClickListener() {
                @Override
                public boolean onMenuItemClick(MenuItem item) {
                    if (item.getItemId() == R.id.check) {
                        cropView();
                        return true;
                    }
                    return false;
                }
            });
        }

        if (getFragmentState() == FragmentState.NEEDS_UPDATING) {
            ImageUtils.pickUsing(this, REQUEST_PICK);
            setFragmentState(FragmentState.FINISHED_UPDATING);
        }

        return root;
    }


    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_PICK) {
            if (resultCode == Activity.RESULT_OK) {
                showPicked(vCropView, data.getData());
            } else {
                if (getActivity() != null) getActivity().finish();
            }
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    @VisibleForTesting
    static void showPicked(CropView cropView, Uri uri) {
        // Not setImageURI: scissors then picks its own Glide loader, which is built
        // for Glide 3 and crashes (NoSuchMethodError) on the Glide version we use.
        cropView.extensions().using(GLIDE_LOADER).load(uri);
    }

    private void cropView() {
        if (getActivity() == null) return;

        final File croppedFile = new File(getActivity().getCacheDir(), new Date().getTime() + "");

        mSubscription = Completable
                .fromFuture(vCropView.extensions()
                        .crop()
                        .quality(100)
                        .format(JPEG)
                        .into(croppedFile))
                .subscribeOn(io())
                .observeOn(mainThread())
                .subscribe(new Action() {
                    @Override
                    public void run() {
                        ProfileCameraActivity activity = (ProfileCameraActivity) getActivity();
                        if (activity != null) {
                            activity.replaceFragment(
                                    ConfirmProfilePicture.newInstance(Uri.fromFile(croppedFile))
                            );
                        }
                    }
                });
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mSubscription != null) mSubscription.dispose();
    }
}
