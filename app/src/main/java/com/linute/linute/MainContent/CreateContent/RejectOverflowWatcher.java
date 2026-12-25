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

        /** Whether the last line, trailing spaces included, is wider than the field */
        boolean isLastLineTooWide();

        /** Called after an edit was taken back */
        void onRejected();
    }

    private final Field mField;

    private String mRemoved;
    private int mSelectionStart;
    private int mSelectionEnd;
    private int mStart;
    private int mAdded;
    private boolean mSpaceAfterSpaceAtEnd;
    private boolean mUndoing;

    RejectOverflowWatcher(Field field) {
        mField = field;
    }

    /** Whole lines that fit between the padding of a box; more would be cut off when drawn */
    static int linesThatFit(int height, int verticalPadding, int lineHeight) {
        return (height - verticalPadding) / lineHeight;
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
        int length = s.length();
        mSpaceAfterSpaceAtEnd = count > 0 && start + count == length && length > 1
                && s.charAt(length - 1) == ' ' && s.charAt(length - 2) == ' ';
    }

    @Override
    public void afterTextChanged(Editable s) {
        if (mUndoing) return;
        // Spaces don't wrap, and Android counts them when centring the last line, so a run of them
        // pushes it out of the field. The first space after a word is always taken.
        if (!mField.hasTooManyLines() && !(mSpaceAfterSpaceAtEnd && mField.isLastLineTooWide())) return;

        mUndoing = true;
        mField.replace(mStart, mStart + mAdded, mRemoved);
        mField.setSelection(Math.max(0, mSelectionStart), Math.max(0, mSelectionEnd));
        mUndoing = false;
        mField.onRejected();
    }
}
