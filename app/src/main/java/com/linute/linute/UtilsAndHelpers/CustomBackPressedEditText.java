package com.linute.linute.UtilsAndHelpers;

import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Rect;
import android.os.Build;
import android.os.IBinder;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import androidx.activity.ComponentActivity;
import androidx.annotation.RequiresApi;

/**
 * Created by QiFeng on 2/28/16.
 */
public class CustomBackPressedEditText extends EditText {

    BackButtonAction mBackAction;
    EnterButtonAction mEnterAction;

    // OnBackInvokedCallback and its dispatcher, which don't exist before Android 13
    private Object mBackCallback;
    private Object mBackDispatcher;

    public CustomBackPressedEditText(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        setUpEditorAction();
    }

    public CustomBackPressedEditText(Context context, AttributeSet attrs) {
        super(context, attrs);
        setUpEditorAction();
    }

    public CustomBackPressedEditText(Context context) {
        super(context);
        setUpEditorAction();
    }

    @Override
    public boolean onKeyPreIme(int keyCode, KeyEvent event) {
        super.onKeyPreIme(keyCode, event);
        if (mBackAction != null) {
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                // user pressed back
                mBackAction.backPressed();
            }
        }
        return false;
    }


    // From Android 13 back no longer arrives as a key, and the keyboard takes it first. While this
    // has focus, overlay priority puts it ahead of the keyboard.
    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(focused, direction, previouslyFocusedRect);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) listenForBack(focused);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) listenForBack(isFocused());
    }

    @Override
    protected void onDetachedFromWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) listenForBack(false);
        super.onDetachedFromWindow();
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private void listenForBack(boolean listen) {
        if (listen && mBackAction != null && mBackCallback == null) {
            OnBackInvokedDispatcher dispatcher = findOnBackInvokedDispatcher();
            if (dispatcher == null) return;
            OnBackInvokedCallback callback = this::onBackInvoked;
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback);
            mBackCallback = callback;
            mBackDispatcher = dispatcher;
        } else if (!listen && mBackCallback != null) {
            ((OnBackInvokedDispatcher) mBackDispatcher)
                    .unregisterOnBackInvokedCallback((OnBackInvokedCallback) mBackCallback);
            mBackCallback = null;
            mBackDispatcher = null;
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private void onBackInvoked() {
        WindowInsets insets = getRootWindowInsets();
        boolean keyboardShown = insets != null && insets.isVisible(WindowInsets.Type.ime());
        IBinder window = getWindowToken();

        mBackAction.backPressed();

        // Back closes the keyboard, and leaves the screen only when there is none
        if (keyboardShown) {
            getContext().getSystemService(InputMethodManager.class).hideSoftInputFromWindow(window, 0);
        } else {
            Context context = getContext();
            while (context instanceof ContextWrapper && !(context instanceof ComponentActivity)) {
                context = ((ContextWrapper) context).getBaseContext();
            }
            if (context instanceof ComponentActivity) {
                ((ComponentActivity) context).getOnBackPressedDispatcher().onBackPressed();
            }
        }
    }

    private void setUpEditorAction() {
        setOnEditorActionListener(new OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE && mEnterAction != null) {
                    mEnterAction.enterPressed();
                    return true;
                }

                return false;
            }
        });
    }

    public void setBackAction(BackButtonAction action) {
        mBackAction = action;
    }

    public void setEnterAction(EnterButtonAction action) {
        mEnterAction = action;
    }



    @Override
    public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
        InputConnection conn = super.onCreateInputConnection(outAttrs);
        outAttrs.imeOptions &= ~EditorInfo.IME_FLAG_NO_ENTER_ACTION;
        return conn;
    }

    @Override
    public boolean isSuggestionsEnabled() {
        return false;
    }

    public interface BackButtonAction {
        void backPressed();
    }

    public interface EnterButtonAction {
        void enterPressed();
    }
}