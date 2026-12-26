package com.linute.linute.ProfileCamera;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.OneShotPreDrawListener;

import android.util.Log;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.load.resource.bitmap.DownsampleStrategy;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.BaseFragment;
import com.linute.linute.UtilsAndHelpers.ImageUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Date;

import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.disposables.Disposable;

import static io.reactivex.rxjava3.android.schedulers.AndroidSchedulers.mainThread;
import static io.reactivex.rxjava3.schedulers.Schedulers.io;

/**
 * Created by QiFeng on 7/5/16.
 */
public class ProfilePictureGalleryFragment extends BaseFragment{

    public static final String TAG = ProfilePictureGalleryFragment.class.getSimpleName();

    private static final int REQUEST_PICK = 123;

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
                showPicked(vCropView, data.getData(), this::pickAgain);
            } else {
                if (getActivity() != null) getActivity().finish();
            }
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    private void pickAgain() {
        if (!isAdded() || isStateSaved()) return;
        Glide.with(vCropView).clear(vCropView); // or it tries the bad one again when the picker closes
        Toast.makeText(getActivity(), R.string.crop_open_failed, Toast.LENGTH_SHORT).show();
        ImageUtils.pickUsing(this, REQUEST_PICK);
    }

    /** Loads the picked image at about the size of the square it is cropped to. */
    @VisibleForTesting
    static void showPicked(CropView cropView, Uri uri, Runnable onFailed) {
        if (cropView.getSide() == 0) {
            OneShotPreDrawListener.add(cropView, () -> showPicked(cropView, uri, onFailed));
            return;
        }
        Glide.with(cropView)
                .asBitmap()
                .load(uri)
                .skipMemoryCache(true)
                .diskCacheStrategy(DiskCacheStrategy.NONE)
                .downsample(DownsampleStrategy.CENTER_OUTSIDE)
                .override(cropView.getSide())
                .dontTransform()
                .disallowHardwareConfig() // crop() reads the pixels
                .listener(new RequestListener<Bitmap>() {
                    @Override
                    public boolean onLoadFailed(@Nullable GlideException e, Object model,
                                                @NonNull Target<Bitmap> target, boolean isFirstResource) {
                        cropView.post(onFailed); // Glide allows no other load from in here
                        return false;
                    }

                    @Override
                    public boolean onResourceReady(@NonNull Bitmap resource, @NonNull Object model,
                                                   Target<Bitmap> target, @NonNull DataSource dataSource,
                                                   boolean isFirstResource) {
                        return false;
                    }
                })
                .into(cropView);
    }

    private void cropView() {
        if (getActivity() == null) return;

        final Bitmap cropped = vCropView.crop();
        if (cropped == null) return; // still loading
        final File croppedFile = new File(getActivity().getCacheDir(), new Date().getTime() + "");

        mSubscription = Completable
                .fromAction(() -> {
                    try (FileOutputStream out = new FileOutputStream(croppedFile)) {
                        writeJpeg(cropped, out);
                    } catch (IOException e) {
                        croppedFile.delete();
                        throw e;
                    }
                })
                .subscribeOn(io())
                .observeOn(mainThread())
                .subscribe(() -> {
                    ProfileCameraActivity activity = (ProfileCameraActivity) getActivity();
                    if (activity != null) {
                        activity.replaceFragment(
                                ConfirmProfilePicture.newInstance(Uri.fromFile(croppedFile))
                        );
                    }
                }, e -> {
                    Log.e(TAG, "Can't save the cropped picture", e);
                    if (getActivity() != null) {
                        Toast.makeText(getActivity(), R.string.crop_save_failed, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    @VisibleForTesting
    static void writeJpeg(Bitmap bitmap, OutputStream out) throws IOException {
        // It doesn't throw when the storage is full, for one
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out)) throw new IOException("compress failed");
    }

    @Override
    public void onPause() {
        super.onPause();
        if (mSubscription != null) mSubscription.dispose();
    }
}
