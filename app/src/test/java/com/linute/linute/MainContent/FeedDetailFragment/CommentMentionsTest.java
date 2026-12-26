package com.linute.linute.MainContent.FeedDetailFragment;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

import com.linkedin.android.spyglass.mentions.MentionSpan;
import com.linkedin.android.spyglass.tokenization.QueryToken;
import com.linkedin.android.spyglass.tokenization.impl.WordTokenizer;
import com.linkedin.android.spyglass.tokenization.impl.WordTokenizerConfig;
import com.linkedin.android.spyglass.tokenization.interfaces.QueryTokenReceiver;
import com.linkedin.android.spyglass.ui.MentionsEditText;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Collections;
import java.util.List;

/** Mentioning someone in a comment, set up like the comment box of FeedDetailPage. */
@RunWith(RobolectricTestRunner.class)
@Config(application = android.app.Application.class)
public class CommentMentionsTest {

    private MentionsEditText mBox;
    private InputConnection mKeyboard;
    private QueryToken mLastQuery;

    @Before
    public void setUp() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        mBox = new MentionsEditText(activity);
        activity.setContentView(mBox);
        mBox.setTokenizer(new WordTokenizer(new WordTokenizerConfig.Builder().setMaxNumKeywords(4).setThreshold(2).build()));
        mBox.setQueryTokenReceiver(new QueryTokenReceiver() {
            @Override
            public List<String> onQueryReceived(QueryToken token) {
                mLastQuery = token;
                return Collections.singletonList("MENTIONS");
            }
        });
        mBox.requestFocus();
        mKeyboard = mBox.onCreateInputConnection(new EditorInfo());
    }

    private void type(String text) {
        for (char c : text.toCharArray()) mKeyboard.commitText(String.valueOf(c), 1);
    }

    private static MentionedPerson person(String name, String id) {
        return new MentionedPerson(name, id, "");
    }

    private void assertMentions(String... ids) {
        List<MentionSpan> spans = mBox.getMentionsText().getMentionSpans();
        assertEquals(ids.length, spans.size());
        for (int i = 0; i < ids.length; i++) {
            assertEquals(ids[i], ((MentionedPerson) spans.get(i).getMention()).getUserId());
        }
    }

    @Test
    public void typingAfterAnAtSignSearches() {
        type("hey @jo");
        assertTrue(mLastQuery.isExplicit());
        assertEquals("jo", mLastQuery.getKeywords());
    }

    @Test
    public void plainWordsAreNotAMentionSearch() {
        type("hello");
        assertFalse(mLastQuery != null && mLastQuery.isExplicit());
    }

    @Test
    public void pickingAPersonReplacesWhatWasTyped() {
        type("hey @jo");
        mBox.insertMention(person("Jo Doe", "a"));
        type("and @sa");
        mBox.insertMention(person("Sam O'Neil", "b"));
        assertEquals("hey @JoDoe and @SamONeil", mBox.getText().toString().trim());
        assertMentions("a", "b");
    }

    @Test
    public void replyAddsThePersonAtTheEnd() {
        type("ok");
        mBox.append(" @");
        mBox.insertMention(person("Jo Doe", "a"));
        assertEquals("ok @JoDoe", mBox.getText().toString().trim());
        assertMentions("a");
    }

    @Test
    public void deletingAMentionTakesTheWholeName() {
        type("hey @jo");
        mBox.insertMention(person("Jo Doe", "a"));
        for (int i = 0; i < 3 && !mBox.getMentionsText().getMentionSpans().isEmpty(); i++) {
            mBox.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
            mBox.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL));
        }
        assertMentions();
        assertEquals("hey", mBox.getText().toString().trim());
    }

    @Test
    public void clearingAfterSendingDropsMentions() {
        type("@jo");
        mBox.insertMention(person("Jo Doe", "a"));
        mBox.setText("");
        type("next");
        assertMentions();
        assertEquals("next", mBox.getText().toString());
    }
}
