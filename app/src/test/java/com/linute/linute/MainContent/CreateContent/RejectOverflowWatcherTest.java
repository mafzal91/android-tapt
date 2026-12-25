package com.linute.linute.MainContent.CreateContent;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RejectOverflowWatcherTest {

    private static final int LINE = 10;
    private static final int MAX_LINES = 3;

    /**
     * Stands in for the status field. It fits 3 lines of 10 characters, wraps by word the way
     * Android does, and reports changes to the watcher in the order Android does.
     */
    private static class FakeField implements RejectOverflowWatcher.Field {
        final StringBuilder text = new StringBuilder();
        final RejectOverflowWatcher watcher = new RejectOverflowWatcher(this);
        private final int maxLines;
        int selectionStart;
        int selectionEnd;
        int rejected;

        FakeField() {
            this(MAX_LINES);
        }

        FakeField(int maxLines) {
            this.maxLines = maxLines;
        }

        /** Spaces never wrap. A word that doesn't fit moves down, and is split if still too long. */
        static int lines(CharSequence text) {
            return layout(text)[0];
        }

        /** The number of lines, and the length of the last one with its trailing spaces */
        private static int[] layout(CharSequence text) {
            int lines = 1;
            int used = 0;
            Matcher run = Pattern.compile(" +|[^ ]+").matcher(text);
            while (run.find()) {
                int length = run.group().length();
                if (run.group().charAt(0) == ' ') {
                    used += length;
                    continue;
                }
                if (used > 0 && used + length > LINE) {
                    lines++;
                    used = 0;
                }
                while (used + length > LINE) {
                    lines++;
                    length -= LINE;
                }
                used += length;
            }
            return new int[]{lines, used};
        }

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
            return lines(text) > maxLines;
        }

        @Override
        public boolean isLastLineTooWide() {
            return layout(text)[1] > LINE;
        }

        @Override
        public void onRejected() {
            rejected++;
        }
    }

    /** Three lines, each filled to the last character */
    private static final String FULL = "abcde fghi jklmn opqr stuvw xyza";

    private static FakeField typed(String text) {
        FakeField field = new FakeField();
        field.type(text);
        field.assertField(text, text.length());
        return field;
    }

    @Test
    public void typingPastTheLimitAtTheEndKeepsTheCursorAtTheEnd() {
        FakeField field = typed(FULL);

        field.type("bc");

        field.assertField(FULL, FULL.length());
        assertEquals(2, field.rejected);
    }

    @Test
    public void typingPastTheLimitInTheMiddleKeepsTheCursorThere() {
        FakeField field = typed(FULL);
        field.cursorAt(5);

        field.type("X");

        field.assertField(FULL, 5);
    }

    @Test
    public void pastingTooMuchLeavesTheTextAsItWas() {
        FakeField field = typed("hello world");
        field.cursorAt(5);

        field.paste(" there, all of you lovely people");

        field.assertField("hello world", 5);
    }

    @Test
    public void pastingTooMuchOverASelectionKeepsTheSelectedText() {
        FakeField field = typed("hello world");
        // Android's paste moves the cursor to the end of the selection, then replaces it
        field.cursorAt(5);

        field.replace(0, 5, "a much much longer greeting");

        field.assertField("hello world", 5);
    }

    @Test
    public void autocorrectToATooLongWordBringsTheTypedWordBack() {
        FakeField field = typed("abcde fghi jklmn opqr stuvw teh");

        field.replace(28, 31, "therefore");

        field.assertField("abcde fghi jklmn opqr stuvw teh", 31);
    }

    @Test
    public void deletingWorksAtTheLimitAndMakesRoom() {
        FakeField field = typed(FULL);
        field.cursorAt(5);

        field.backspace();
        field.assertField("abcd fghi jklmn opqr stuvw xyza", 4);

        field.type("E");
        field.assertField("abcdE fghi jklmn opqr stuvw xyza", 5);
        assertEquals(0, field.rejected);
    }

    @Test
    public void deletingASpaceThatWouldWrapOntoAnExtraLineIsTakenBack() {
        FakeField field = typed("abcd efgh ijkl mnop qrst uvwx");
        field.cursorAt(10);

        field.backspace();

        field.assertField("abcd efgh ijkl mnop qrst uvwx", 10);
        assertEquals(1, field.rejected);
    }

    @Test
    public void aSpaceFitsOnAnAlmostFullFirstLine() {
        FakeField field = typed("abcd efgh ijkl mnop");
        field.cursorAt(9);

        field.type(" ");

        field.assertField("abcd efgh  ijkl mnop", 10);
    }

    @Test
    public void aSpaceFitsOnAnAlmostFullMiddleLine() {
        FakeField field = typed("abcd efgh ijkl mnop qrst");
        field.cursorAt(19);

        field.type(" ");

        field.assertField("abcd efgh ijkl mnop  qrst", 20);
    }

    @Test
    public void aSpaceFitsOnAnAlmostFullLastLineAndTheNextWordMustStillFit() {
        FakeField field = typed("abcd efgh ijkl mnop qrst uvwx");

        field.type(" ");
        field.type("y");

        field.assertField("abcd efgh ijkl mnop qrst uvwx ", 30);
        assertEquals(1, field.rejected);
    }

    @Test
    public void theWordAfterASpaceOnAnAlmostFullLineWraps() {
        FakeField field = typed("abcd efgh");

        field.type(" ij");

        field.assertField("abcd efgh ij", 12);
        assertEquals(2, FakeField.lines(field.text));
    }

    @Test
    public void doubleSpacesStayWhileTheyFit() {
        FakeField field = typed("abcd efg");

        field.type("  ij");

        field.assertField("abcd efg  ij", 12);
        assertEquals(0, field.rejected);
    }

    @Test
    public void doubleSpacesStayInTheMiddleOfAnAlmostFullLine() {
        FakeField field = typed("abcd efgh ijkl");
        field.cursorAt(4);

        field.type(" ");

        field.assertField("abcd  efgh ijkl", 5);
    }

    @Test
    public void spacesDoNotPileUpPastTheEndOfTheLine() {
        FakeField field = typed("abcd efgh");

        field.type("    ij");

        // The first fits and is always taken, the rest would not fit
        field.assertField("abcd efgh ij", 12);
        assertEquals(3, field.rejected);
    }

    @Test
    public void oneSpaceAtTheEndOfFullTextIsAccepted() {
        FakeField field = typed(FULL);

        field.type("  ");

        field.assertField(FULL + " ", FULL.length() + 1);
        assertEquals(1, field.rejected);
    }

    @Test
    public void aSpaceThatSplitsAWordOntoAnExtraLineIsRejected() {
        FakeField field = typed("abcdefghij klmnopqrst uvwxyzabcd");
        field.cursorAt(5);

        field.type(" ");

        field.assertField("abcdefghij klmnopqrst uvwxyzabcd", 5);
        assertEquals(1, field.rejected);
    }

    @Test
    public void aPasteWithSpacesThatFitsIsAccepted() {
        FakeField field = typed("abcd efgh");

        field.paste(" ij  kl mnop qr ");

        field.assertField("abcd efgh ij  kl mnop qr ", 25);
        assertEquals(0, field.rejected);
    }

    // A Pixel 5: a 1080px square box with 44px padding above and below, and 106px lines
    private static final int PIXEL_LINES = RejectOverflowWatcher.linesThatFit(1080, 88, 106);

    private static String lines(int count) {
        StringBuilder text = new StringBuilder("line words");
        for (int i = 1; i < count; i++) text.append(" line words");
        return text.toString();
    }

    @Test
    public void onlyLinesThatFitInsideThePaddingCount() {
        assertEquals(9, PIXEL_LINES);
        // Without the padding the count was 10, and the tenth line was cut off
        assertEquals(10, RejectOverflowWatcher.linesThatFit(1080, 0, 106));
        // A narrower phone: 360dp at 3x, with lines of 38dp
        assertEquals(8, RejectOverflowWatcher.linesThatFit(1080, 96, 115));
        // Exactly nine lines of room, and one pixel short of it
        assertEquals(9, RejectOverflowWatcher.linesThatFit(1042, 88, 106));
        assertEquals(8, RejectOverflowWatcher.linesThatFit(1041, 88, 106));
    }

    @Test
    public void aNinthLineIsAccepted() {
        FakeField field = new FakeField(PIXEL_LINES);

        field.type(lines(9));

        field.assertField(lines(9), lines(9).length());
        assertEquals(9, FakeField.lines(field.text));
        assertEquals(0, field.rejected);
    }

    @Test
    public void aTenthLineIsRefused() {
        FakeField field = new FakeField(PIXEL_LINES);
        field.type(lines(9));

        field.type(" x");

        field.assertField(lines(9) + " ", lines(9).length() + 1);
        assertEquals(1, field.rejected);
    }

    /** With the keyboard open, a word still being typed is replaced by a longer one each tap */
    @Test
    public void aWordGrowingFromTheKeyboardStopsBeforeATenthLine() {
        FakeField field = new FakeField(PIXEL_LINES);
        field.type(lines(8) + " line ");
        int word = field.text.length();

        for (String typed : new String[]{"w", "wo", "wor", "word", "words", "wordsx"}) {
            field.replace(word, field.selectionStart, typed);
        }

        field.assertField(lines(8) + " line words", word + 5);
        assertEquals(1, field.rejected);
    }
}
