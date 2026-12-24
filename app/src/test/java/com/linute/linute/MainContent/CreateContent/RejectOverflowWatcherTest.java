package com.linute.linute.MainContent.CreateContent;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class RejectOverflowWatcherTest {

    /**
     * Stands in for the status field. It fits 2 lines of 10 characters, breaking at any character,
     * and reports changes to the watcher in the order Android does.
     */
    private static class FakeField implements RejectOverflowWatcher.Field {
        final StringBuilder text = new StringBuilder();
        final RejectOverflowWatcher watcher = new RejectOverflowWatcher(this);
        int selectionStart;
        int selectionEnd;
        int rejected;
        /** The cursor's line has no room for another space */
        boolean lineFull;
        /** The next edit wraps onto a line too many, whatever its length */
        boolean wraps;

        /** An edit that leaves the cursor after what it put in */
        @Override
        public void replace(int start, int end, CharSequence with) {
            // `with` may be a view of this text
            String added = with.toString();
            watcher.beforeTextChanged(text, start, end - start, added.length());
            text.replace(start, end, added);
            selectionStart = selectionEnd = start + added.length();
            watcher.onTextChanged(text, start, end - start, added.length());
            watcher.afterTextChanged(null);
        }

        void type(String typed) {
            for (char c : typed.toCharArray()) {
                replace(selectionStart, selectionEnd, String.valueOf(c));
            }
        }

        void paste(String pasted) {
            replace(selectionStart, selectionEnd, pasted);
        }

        void backspace() {
            replace(selectionStart - 1, selectionStart, "");
        }

        void cursorAt(int position) {
            selectionStart = selectionEnd = position;
        }

        void assertField(String expected, int cursor) {
            assertEquals(expected, text.toString());
            assertEquals(cursor, selectionStart);
            assertEquals(cursor, selectionEnd);
        }

        @Override
        public int getSelectionStart() {
            return selectionStart;
        }

        @Override
        public int getSelectionEnd() {
            return selectionEnd;
        }

        @Override
        public void setSelection(int start, int end) {
            selectionStart = start;
            selectionEnd = end;
        }

        @Override
        public boolean hasTooManyLines() {
            return wraps || text.length() > 20;
        }

        @Override
        public boolean isCursorLineTooWide() {
            return lineFull;
        }

        @Override
        public void onRejected() {
            rejected++;
        }
    }

    private static final String FULL = "abcdefghijklmnopqrst";

    @Test
    public void typingPastTheLimitAtTheEndKeepsTheCursorAtTheEnd() {
        FakeField field = new FakeField();
        field.type(FULL);

        field.type("uv");

        field.assertField(FULL, 20);
        assertEquals(2, field.rejected);
    }

    @Test
    public void typingPastTheLimitInTheMiddleKeepsTheCursorThere() {
        FakeField field = new FakeField();
        field.type(FULL);
        field.cursorAt(5);

        field.type("X");

        field.assertField(FULL, 5);
    }

    @Test
    public void pastingTooMuchLeavesTheTextAsItWas() {
        FakeField field = new FakeField();
        field.type("hello world");
        field.cursorAt(5);

        field.paste(" there, all of you");

        field.assertField("hello world", 5);
    }

    @Test
    public void pastingTooMuchOverASelectionKeepsTheSelectedText() {
        FakeField field = new FakeField();
        field.type("hello world");
        // Android's paste moves the cursor to the end of the selection, then replaces it
        field.cursorAt(5);

        field.replace(0, 5, "a much longer greeting");

        field.assertField("hello world", 5);
    }

    @Test
    public void autocorrectToATooLongWordBringsTheTypedWordBack() {
        FakeField field = new FakeField();
        field.type("abcdefghijklmn teh");

        field.replace(15, 18, "therefore");

        field.assertField("abcdefghijklmn teh", 18);
    }

    @Test
    public void deletingWorksAtTheLimitAndMakesRoom() {
        FakeField field = new FakeField();
        field.type(FULL);
        field.cursorAt(5);

        field.backspace();
        field.assertField("abcdfghijklmnopqrst", 4);

        field.type("E");
        field.assertField("abcdEfghijklmnopqrst", 5);
        assertEquals(0, field.rejected);
    }

    @Test
    public void deletingASpaceThatWouldWrapOntoAnExtraLineIsTakenBack() {
        FakeField field = new FakeField();
        field.type("hello world");
        field.cursorAt(6);
        field.wraps = true;

        field.backspace();

        field.assertField("hello world", 6);
    }

    @Test
    public void aSpaceThatRunsOffTheLineIsRejectedWithoutTrimming() {
        FakeField field = new FakeField();
        field.type("  hello  ");
        field.lineFull = true;

        field.type(" ");

        field.assertField("  hello  ", 9);
        assertEquals(1, field.rejected);
    }

    @Test
    public void aLetterTypedInTheMiddleOfAFullLineStays() {
        FakeField field = new FakeField();
        field.type("hello world ");
        field.lineFull = true;
        field.cursorAt(5);

        field.type("s");

        field.assertField("hellos world ", 6);
        assertEquals(0, field.rejected);
    }
}
