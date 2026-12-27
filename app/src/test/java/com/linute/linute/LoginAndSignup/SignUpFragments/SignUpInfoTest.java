package com.linute.linute.LoginAndSignup.SignUpFragments;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.linute.linute.LoginAndSignup.College;

import org.junit.Test;

public class SignUpInfoTest {

    private static final College PICKED = new College("Picked College", "picked", "");
    private static final College ASSIGNED = new College("Invite College", "assigned", "");

    @Test
    public void pickedCollegeIsSentWhenTheInviteHasNone() {
        SignUpInfo info = new SignUpInfo();
        info.setCollege(PICKED);

        assertEquals("picked", info.collegeIdToSend());
    }

    // The server uses the invite's college, so the app sends none, even if one was picked
    // before the invite got its college.
    @Test
    public void noCollegeIsSentWithTheInvitesCollege() {
        SignUpInfo info = new SignUpInfo();
        info.setAssignedCollege(ASSIGNED);
        assertNull(info.collegeIdToSend());

        info.setCollege(PICKED);
        assertNull(info.collegeIdToSend());
    }

    @Test
    public void noCollegeIsSentWhenNoneIsKnown() {
        assertNull(new SignUpInfo().collegeIdToSend());
    }

    @Test
    public void clearForgetsBothCollegesAndTheProof() {
        SignUpInfo info = new SignUpInfo();
        info.setCollege(PICKED);
        info.setAssignedCollege(ASSIGNED);
        info.setProof("proof");

        info.clearPinAnswer();

        assertNull(info.getProof());
        assertNull(info.getCollege());
        assertNull(info.getAssignedCollege());
        assertNull(info.collegeIdToSend());
    }
}
