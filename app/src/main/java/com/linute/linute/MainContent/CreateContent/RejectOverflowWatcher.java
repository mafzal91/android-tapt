package com.linute.linute.MainContent.CreateContent;

import android.text.Editable;
import android.text.TextWatcher;

/**
 * Takes back an edit that doesn't fit, by putting back only what it replaced: the rest of the text
 * is left alone and the cursor stays where the user was typing.
 */
class RejectOverflowWatcher implements TextWatcher {

    interface Field {
        int getSelectionStart();

        int getSelectionEnd();

        void setSelection(int start, int end);

        void replace(int start, int end, CharSequence text);

        boolean hasTooManyLines();

        boolean isCursorLineTooWide();

        /** Called after an edit was taken back */
        void onRejected();
    }

    private final Field mField;

    private String mRemoved;
    private int mSelectionStart;
    private int mSelectionEnd;
    private int mStart;
    private int mAdded;
    private boolean mSpaceAddedAtEnd;
    private boolean mUndoing;

    RejectOverflowWatcher(Field field) {
        mField = field;
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        // Undoing is an edit too, and must not overwrite what is being undone
        if (mUndoing) return;
        mRemoved = s.subSequence(start, start + count).toString();
        mSelectionStart = mField.getSelectionStart();
        mSelectionEnd = mField.getSelectionEnd();
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
        if (mUndoing) return;
        mStart = start;
        mAdded = count;
        // Trailing spaces don't wrap, so they can run off a line without adding one
        mSpaceAddedAtEnd = count > 0 && before <= count && start + count == s.length()
                && s.charAt(s.length() - 1) == ' ';
    }

    @Override
    public void afterTextChanged(Editable s) {
        if (mUndoing) return;
        if (!mField.hasTooManyLines() && !(mSpaceAddedAtEnd && mField.isCursorLineTooWide())) return;

        mUndoing = true;
        mField.replace(mStart, mStart + mAdded, mRemoved);
        mField.setSelection(Math.max(0, mSelectionStart), Math.max(0, mSelectionEnd));
        mUndoing = false;
        mField.onRejected();
    }
}
