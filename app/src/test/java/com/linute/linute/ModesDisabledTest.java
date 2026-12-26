package com.linute.linute;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;

import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Constructor;

public class ModesDisabledTest {

    private ModesDisabled mModes;

    /** A fresh one each time, so that the tests don't share switches. */
    @Before
    public void setUp() throws Exception {
        Constructor<ModesDisabled> constructor = ModesDisabled.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        mModes = constructor.newInstance();
    }

    private void assertModes(boolean realPosts, boolean realComments, boolean anonPosts, boolean anonComments) {
        assertEquals("realPosts", realPosts, mModes.realPosts());
        assertEquals("realComments", realComments, mModes.realComments());
        assertEquals("anonPosts", anonPosts, mModes.anonPosts());
        assertEquals("anonComments", anonComments, mModes.anonComments());
    }

    @Test
    public void nothingIsDisabledAtFirst() {
        assertModes(false, false, false, false);
    }

    @Test
    public void eachSwitchChangesOnlyItself() {
        mModes.setRealPosts(true);
        assertModes(true, false, false, false);
        mModes.setRealPosts(false);

        mModes.setRealComments(true);
        assertModes(false, true, false, false);
        mModes.setRealComments(false);

        mModes.setAnonPosts(true);
        assertModes(false, false, true, false);
        mModes.setAnonPosts(false);

        mModes.setAnonComments(true);
        assertModes(false, false, false, true);
    }

    @Test
    public void theAppSharesOne() {
        assertNotNull(ModesDisabled.getInstance());
        assertSame(ModesDisabled.getInstance(), ModesDisabled.getInstance());
    }
}
